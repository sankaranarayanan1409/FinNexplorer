package org.finnexplorer.saasreview.receipt;

import java.time.LocalDateTime;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReceiptRepository extends JpaRepository<Receipt, UUID> {

    long countByUserIdAndCreatedAtAfter(UUID userId, LocalDateTime since);

    boolean existsByFileHashOrReferenceHash(String fileHash, String referenceHash);
}
