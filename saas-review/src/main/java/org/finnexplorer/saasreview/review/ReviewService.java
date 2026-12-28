package org.finnexplorer.saasreview.review;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.finnexplorer.saasreview.aggregates.RatingUpdater;
import org.finnexplorer.saasreview.business.BusinessAttribute;
import org.finnexplorer.saasreview.fraud.FraudRules;
import org.finnexplorer.saasreview.receipt.Receipt;
import org.finnexplorer.saasreview.receipt.ReceiptRepository;
import org.finnexplorer.saasreview.summary.SummaryOutbox;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
class ReviewService {

    private static final int MAX_COMMENT_LENGTH = 2000;

    private final ReviewRepository reviews;
    private final ReceiptRepository receipts;
    private final ReviewAttributeRatingRepository attributeRatings;
    private final RatingUpdater ratings;
    private final FraudRules fraudRules;
    private final SummaryOutbox summaries;

    @Value("${app.review.unlock-window-days}")
    private int unlockWindowDays;

    @Value("${app.review.edit-window-hours}")
    private int editWindowHours;

    @Transactional
    Review submit(UUID userId, ReviewRequest request) {
        validate(request.rating(), request.comment());

        // Someone else's receipt looks the same as a missing one.
        Receipt receipt =
                receipts.findById(request.receiptId())
                        .filter(found -> found.getUser().getId().equals(userId))
                        .orElseThrow(() -> refused(HttpStatus.NOT_FOUND, "No such receipt"));
        if (receipt.getCreatedAt().plusDays(unlockWindowDays).isBefore(LocalDateTime.now())) {
            throw refused(HttpStatus.UNPROCESSABLE_ENTITY, "The time to review has passed");
        }
        if (reviews.existsByReceiptId(receipt.getId())) {
            throw alreadyReviewed();
        }

        Review review = new Review();
        review.setReceipt(receipt);
        review.setUser(receipt.getUser());
        review.setBusiness(receipt.getPlan());
        review.setBusinessVersion(receipt.getPlan().getVersion());
        review.setRating((short) request.rating());
        review.setComment(request.comment());
        review.setCreatedAt(LocalDateTime.now());
        try {
            reviews.saveAndFlush(review);
        } catch (DataIntegrityViolationException e) {
            // The same receipt was reviewed twice at the same moment.
            throw alreadyReviewed();
        }
        saveAttributeRatings(review, request.attributes());
        applyFraudRules(review);
        summaries.planChanged(review.getBusiness().getId());
        return review;
    }

    @Transactional
    void edit(UUID userId, UUID reviewId, ReviewEdit edit) {
        validate(edit.rating(), edit.comment());

        Review review =
                reviews.findById(reviewId)
                        .filter(found -> found.getUser().getId().equals(userId))
                        .orElseThrow(() -> refused(HttpStatus.NOT_FOUND, "No such review"));
        if (review.getCreatedAt().plusHours(editWindowHours).isBefore(LocalDateTime.now())) {
            throw refused(HttpStatus.UNPROCESSABLE_ENTITY, "The time to edit has passed");
        }

        // createdAt stays, so an edit does not make the review count as newer.
        review.setRating((short) edit.rating());
        review.setComment(edit.comment());
        review.setUpdatedAt(LocalDateTime.now());
        applyFraudRules(review);
        summaries.planChanged(review.getBusiness().getId());
    }

    // Also recalculates the ratings, for the author and for anyone whose review was just held.
    private void applyFraudRules(Review review) {
        UUID planId = review.getBusiness().getId();
        // Copied comments can be on other plans than this one.
        Map<UUID, List<Review>> heldByPlan =
                fraudRules.check(review).stream()
                        .collect(Collectors.groupingBy(held -> held.getBusiness().getId()));
        heldByPlan.putIfAbsent(planId, List.of());

        // Plans in a fixed order, so that two transactions cannot wait on each other.
        heldByPlan.keySet().stream()
                .sorted()
                .forEach(
                        id -> {
                            List<UUID> customers = new ArrayList<>();
                            heldByPlan.get(id).forEach(h -> customers.add(h.getUser().getId()));
                            if (id.equals(planId)) {
                                customers.add(review.getUser().getId());
                            }
                            int version =
                                    id.equals(planId)
                                            ? review.getBusinessVersion()
                                            : heldByPlan.get(id).get(0).getBusinessVersion();
                            ratings.recalculate(customers, id, version);
                        });
    }

    private void saveAttributeRatings(Review review, Map<String, Integer> given) {
        if (given == null) {
            return;
        }
        Map<String, BusinessAttribute> allowed =
                review.getBusiness().getBusinessType().getAttributes().stream()
                        .collect(
                                Collectors.toMap(
                                        BusinessAttribute::getAttributeName, Function.identity()));
        given.forEach(
                (name, value) -> {
                    BusinessAttribute attribute = allowed.get(name);
                    if (attribute == null) {
                        throw refused(HttpStatus.BAD_REQUEST, "Unknown attribute: " + name);
                    }
                    if (value == null || value < 1 || value > 5) {
                        throw refused(HttpStatus.BAD_REQUEST, "Rating must be from 1 to 5");
                    }
                    ReviewAttributeRating rating = new ReviewAttributeRating();
                    rating.setReview(review);
                    rating.setAttribute(attribute);
                    rating.setRating(value.shortValue());
                    attributeRatings.save(rating);
                });
    }

    private void validate(int rating, String comment) {
        if (rating < 1 || rating > 5) {
            throw refused(HttpStatus.BAD_REQUEST, "Rating must be from 1 to 5");
        }
        if (comment != null && comment.length() > MAX_COMMENT_LENGTH) {
            throw refused(HttpStatus.BAD_REQUEST, "Comment is too long");
        }
    }

    private static ReviewRefusedException alreadyReviewed() {
        return refused(HttpStatus.CONFLICT, "This receipt already has a review");
    }

    private static ReviewRefusedException refused(HttpStatus status, String reason) {
        return new ReviewRefusedException(status, reason);
    }
}
