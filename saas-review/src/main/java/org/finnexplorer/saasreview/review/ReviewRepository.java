package org.finnexplorer.saasreview.review;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ReviewRepository extends JpaRepository<Review, UUID> {

    @Query(
            "select r from Review r where r.user.id = :userId and r.business.id = :planId"
                    + " and r.businessVersion = :version"
                    + " and r.status = org.finnexplorer.saasreview.review.ReviewStatus.PUBLISHED")
    List<Review> findByCustomer(UUID userId, UUID planId, int version);

    boolean existsByReceiptId(UUID receiptId);

    List<Review> findByStatusOrderByCreatedAt(ReviewStatus status);

    /** Recent reviews of a plan, by new accounts, that were their author's first for it. */
    @Query(
            "select r from Review r where r.business.id = :planId and r.createdAt > :since"
                    + " and r.user.createdAt > :accountsSince and r.heldReason is null"
                    + " and not exists (select o from Review o where o.user = r.user"
                    + " and o.business = r.business and o.createdAt <= :since)")
    List<Review> findFirstReviewsByNewAccounts(
            UUID planId, LocalDateTime since, LocalDateTime accountsSince);

    @Query(
            "select r from Review r where lower(trim(r.comment)) = :comment and r.user.id <> :userId")
    List<Review> findByCommentFromOtherUsers(String comment, UUID userId);
}
