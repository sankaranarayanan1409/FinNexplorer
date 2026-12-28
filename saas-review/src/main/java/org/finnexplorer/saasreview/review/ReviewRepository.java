package org.finnexplorer.saasreview.review;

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
}
