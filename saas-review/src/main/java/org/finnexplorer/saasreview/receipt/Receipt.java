package org.finnexplorer.saasreview.receipt;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import org.finnexplorer.saasreview.business.Business;
import org.finnexplorer.saasreview.user.User;

/** What was read from an accepted receipt. The file itself is not stored. */
@Entity
@Table(name = "receipts")
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Receipt {

    @Id @GeneratedValue @EqualsAndHashCode.Include private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "business_id", nullable = false)
    private Business plan;

    @Column(nullable = false)
    private LocalDate paidFrom;

    @Column(nullable = false)
    private LocalDate paidUntil;

    @Column(nullable = false, unique = true)
    private String fileHash;

    @Column(nullable = false, unique = true)
    private String referenceHash;

    @Column(nullable = false)
    private LocalDateTime createdAt;
}
