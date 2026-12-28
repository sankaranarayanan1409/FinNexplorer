package org.finnexplorer.saasreview.fraud;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.finnexplorer.saasreview.receipt.ReceiptRepository;
import org.finnexplorer.saasreview.review.Review;
import org.finnexplorer.saasreview.review.ReviewRepository;
import org.finnexplorer.saasreview.review.ReviewStatus;
import org.springframework.stereotype.Component;

/** Holds suspicious reviews for an admin. One method per rule. */
@Component
@RequiredArgsConstructor
public class FraudRules {

    private static final int MAX_RECEIPTS_PER_DAY = 5;
    private static final int BURST_SIZE = 5;
    private static final int NEW_ACCOUNT_DAYS = 7;
    // Short comments such as "good service" repeat by chance.
    private static final int MIN_COPIED_COMMENT_LENGTH = 20;

    private final ReviewRepository reviews;
    private final ReceiptRepository receipts;

    /** Returns every review that was just held. It can include older reviews by other people. */
    public List<Review> check(Review review) {
        List<Review> held = new ArrayList<>();
        holdIfTooManyReceipts(review, held);
        holdBurstFromNewAccounts(review, held);
        holdCopiedComments(review, held);
        return held;
    }

    private void holdIfTooManyReceipts(Review review, List<Review> held) {
        long today =
                receipts.countByUserIdAndCreatedAtAfter(
                        review.getUser().getId(), LocalDateTime.now().minusDays(1));
        if (today > MAX_RECEIPTS_PER_DAY) {
            hold(review, "Too many receipts in a day", held);
        }
    }

    private void holdBurstFromNewAccounts(Review review, List<Review> held) {
        LocalDateTime now = LocalDateTime.now();
        List<Review> burst =
                reviews.findFirstReviewsByNewAccounts(
                        review.getBusiness().getId(),
                        now.minusDays(1),
                        now.minusDays(NEW_ACCOUNT_DAYS));
        long authors = burst.stream().map(found -> found.getUser().getId()).distinct().count();
        if (authors >= BURST_SIZE) {
            burst.forEach(found -> hold(found, "Burst of reviews from new accounts", held));
        }
    }

    private void holdCopiedComments(Review review, List<Review> held) {
        if (review.getComment() == null) {
            return;
        }
        String comment = review.getComment().trim().toLowerCase();
        if (comment.length() < MIN_COPIED_COMMENT_LENGTH) {
            return;
        }
        List<Review> copies =
                reviews.findByCommentFromOtherUsers(comment, review.getUser().getId());
        if (copies.isEmpty()) {
            return;
        }
        hold(review, "Same comment as another account", held);
        copies.forEach(copy -> hold(copy, "Same comment as another account", held));
    }

    private void hold(Review review, String reason, List<Review> held) {
        if (review.getHeldReason() != null) {
            return;
        }
        review.setStatus(ReviewStatus.HELD);
        review.setHeldReason(reason);
        held.add(review);
    }
}
