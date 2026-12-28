package org.finnexplorer.saasreview.receipt;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReceiptRepository extends JpaRepository<Receipt, UUID> {

    boolean existsByFileHashOrReferenceHash(String fileHash, String referenceHash);
}
