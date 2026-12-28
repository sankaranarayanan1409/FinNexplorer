package org.finnexplorer.saasreview.admin;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.finnexplorer.saasreview.aggregates.RatingUpdater;
import org.finnexplorer.saasreview.review.Review;
import org.finnexplorer.saasreview.review.ReviewRepository;
import org.finnexplorer.saasreview.review.ReviewStatus;
import org.finnexplorer.saasreview.summary.SummaryOutbox;
import org.finnexplorer.saasreview.user.User;
import org.finnexplorer.saasreview.user.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
class HeldReviewService {

    private final ReviewRepository reviews;
    private final UserRepository users;
    private final RatingUpdater ratings;
    private final SummaryOutbox summaries;

    @Transactional(readOnly = true)
    List<HeldReviewController.HeldReview> list(UUID userId) {
        requireAdmin(userId);
        return reviews.findByStatusOrderByCreatedAt(ReviewStatus.HELD).stream()
                .map(
                        review ->
                                new HeldReviewController.HeldReview(
                                        review.getId(),
                                        review.getBusiness().getName(),
                                        review.getRating(),
                                        review.getComment(),
                                        review.getHeldReason()))
                .toList();
    }

    @Transactional
    void decide(UUID userId, UUID reviewId, boolean publish) {
        requireAdmin(userId);
        Review review =
                reviews.findById(reviewId)
                        .filter(found -> found.getStatus() == ReviewStatus.HELD)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        review.setStatus(publish ? ReviewStatus.PUBLISHED : ReviewStatus.REJECTED);
        ratings.recalculate(
                review.getUser().getId(),
                review.getBusiness().getId(),
                review.getBusinessVersion());
        summaries.planChanged(review.getBusiness().getId());
    }

    // Read from the database on each call, so removing the flag takes effect at once.
    private void requireAdmin(UUID userId) {
        if (!users.findById(userId).map(User::isAdmin).orElse(false)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
    }
}
