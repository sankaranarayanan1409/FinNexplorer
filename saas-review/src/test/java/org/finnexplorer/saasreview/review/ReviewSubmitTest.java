package org.finnexplorer.saasreview.review;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.finnexplorer.saasreview.aggregates.RatingCalculator;
import org.finnexplorer.saasreview.business.Business;
import org.finnexplorer.saasreview.business.BusinessRepository;
import org.finnexplorer.saasreview.receipt.Receipt;
import org.finnexplorer.saasreview.receipt.ReceiptRepository;
import org.finnexplorer.saasreview.user.User;
import org.finnexplorer.saasreview.user.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

// Not @Transactional: reviews must really commit, or parallel threads cannot see them.
@SpringBootTest
class ReviewSubmitTest {

    @Autowired private ReviewService reviewService;
    @Autowired private UserRepository users;
    @Autowired private ReceiptRepository receipts;
    @Autowired private BusinessRepository businesses;
    @Autowired private JdbcTemplate jdbc;

    private final List<UUID> createdUsers = new ArrayList<>();
    private Business plan;

    @BeforeEach
    void pickPlan() {
        plan = businesses.findByBrandNameAndName("Netflix", "Basic").orElseThrow();
    }

    @AfterEach
    void cleanUp() {
        jdbc.update(
                "DELETE FROM user_business_rating_aggregates WHERE business_id = ?", plan.getId());
        jdbc.update("DELETE FROM business_rating_aggregates WHERE business_id = ?", plan.getId());
        jdbc.update("DELETE FROM outbox WHERE business_id = ?", plan.getId());
        for (UUID user : createdUsers) {
            jdbc.update("DELETE FROM reviews WHERE user_id = ?", user);
            jdbc.update("DELETE FROM receipts WHERE user_id = ?", user);
            jdbc.update("DELETE FROM users WHERE id = ?", user);
        }
    }

    @Test
    void customerWhoReviewsTwiceCountsOnce() {
        User a = createUser();
        User b = createUser();

        review(a, 5);
        review(a, 5);
        review(b, 1);

        assertEquals(new BigDecimal("3.00"), planScore());
    }

    @Test
    void twentyParallelReviewsAreAllCounted() throws Exception {
        List<ReviewRequest> requests = new ArrayList<>();
        List<UUID> authors = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            User user = createUser();
            authors.add(user.getId());
            requests.add(new ReviewRequest(createReceipt(user), i < 10 ? 5 : 1, null, null));
        }

        ExecutorService pool = Executors.newFixedThreadPool(8);
        List<Future<?>> results = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            UUID author = authors.get(i);
            ReviewRequest request = requests.get(i);
            results.add(pool.submit(() -> reviewService.submit(author, request)));
        }
        for (Future<?> result : results) {
            result.get();
        }
        pool.shutdown();

        assertEquals(new BigDecimal("3.00"), planScore());
        assertEquals(
                20,
                jdbc.queryForObject(
                        "SELECT review_count FROM business_rating_aggregates WHERE business_id = ?",
                        Integer.class,
                        plan.getId()));
    }

    @Test
    void receiptUnlocksOnlyOneReviewAndOnlyForItsOwner() {
        User owner = createUser();
        ReviewRequest request = new ReviewRequest(createReceipt(owner), 4, "Good", null);

        UUID stranger = createUser().getId();
        assertThrows(ReviewRefusedException.class, () -> reviewService.submit(stranger, request));
        reviewService.submit(owner.getId(), request);
        assertThrows(
                ReviewRefusedException.class, () -> reviewService.submit(owner.getId(), request));
    }

    @Test
    void attributeFromAnotherCategoryIsRefused() {
        User user = createUser();
        ReviewRequest request =
                new ReviewRequest(createReceipt(user), 4, null, Map.of("delivery", 5));

        assertThrows(
                ReviewRefusedException.class, () -> reviewService.submit(user.getId(), request));
    }

    @Test
    void editChangesTheScoreUntilTheWindowCloses() {
        User user = createUser();
        UUID review =
                reviewService
                        .submit(user.getId(), new ReviewRequest(createReceipt(user), 2, null, null))
                        .getId();

        reviewService.edit(user.getId(), review, new ReviewEdit(4, "Better now"));
        assertEquals(
                2,
                jdbc.queryForObject(
                        "SELECT count(*) FROM outbox WHERE business_id = ?",
                        Integer.class,
                        plan.getId()));
        assertEquals(new BigDecimal("4.00"), planScore());

        jdbc.update(
                "UPDATE reviews SET created_at = now() - interval '2 days' WHERE id = ?", review);
        assertThrows(
                ReviewRefusedException.class,
                () -> reviewService.edit(user.getId(), review, new ReviewEdit(1, null)));
    }

    @Test
    void heldReviewDoesNotCount() {
        User a = createUser();
        User b = createUser();
        review(a, 5);
        review(b, 1);

        jdbc.update("UPDATE reviews SET status = 'HELD' WHERE user_id = ?", b.getId());
        review(a, 5);
        // b's row is recalculated the next time b's reviews change.
        review(b, 3);

        assertEquals(new BigDecimal("4.00"), planScore());
    }

    @Test
    void burstFromNewAccountsIsHeld() {
        for (int i = 0; i < 5; i++) {
            User user = createUser();
            jdbc.update("UPDATE users SET created_at = now() WHERE id = ?", user.getId());
            review(users.findById(user.getId()).orElseThrow(), 5);
        }

        assertEquals(5, heldReviews());
        assertEquals(null, planScore());
    }

    @Test
    void sameCommentFromTwoAccountsHoldsBoth() {
        String comment = "Exactly the same long comment";
        for (int i = 0; i < 2; i++) {
            User user = createUser();
            reviewService.submit(
                    user.getId(), new ReviewRequest(createReceipt(user), 5, comment, null));
        }

        assertEquals(2, heldReviews());
    }

    private int heldReviews() {
        return jdbc.queryForObject(
                "SELECT count(*) FROM reviews WHERE business_id = ? AND status = 'HELD'",
                Integer.class,
                plan.getId());
    }

    private void review(User user, int rating) {
        reviewService.submit(
                user.getId(), new ReviewRequest(createReceipt(user), rating, null, null));
    }

    private BigDecimal planScore() {
        return jdbc.queryForObject(
                "SELECT weighted_sum, weight_total FROM business_rating_aggregates"
                        + " WHERE business_id = ?",
                (row, number) -> RatingCalculator.score(row.getBigDecimal(1), row.getBigDecimal(2)),
                plan.getId());
    }

    private User createUser() {
        String unique = UUID.randomUUID().toString();
        User user = new User();
        user.setEmail(unique + "@example.com");
        user.setPhone(unique.substring(0, 18));
        user.setPasswordHash("not-used");
        user.setCreatedAt(LocalDateTime.now().minusDays(30));
        user = users.save(user);
        createdUsers.add(user.getId());
        return user;
    }

    private UUID createReceipt(User user) {
        Receipt receipt = new Receipt();
        receipt.setUser(user);
        receipt.setPlan(plan);
        receipt.setPaidFrom(LocalDate.now());
        receipt.setPaidUntil(LocalDate.now().plusMonths(1));
        receipt.setFileHash(UUID.randomUUID().toString());
        receipt.setReferenceHash(UUID.randomUUID().toString());
        receipt.setCreatedAt(LocalDateTime.now());
        return receipts.save(receipt).getId();
    }
}
