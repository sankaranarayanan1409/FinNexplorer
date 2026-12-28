package org.finnexplorer.saasreview.review;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import org.finnexplorer.saasreview.business.Business;
import org.finnexplorer.saasreview.receipt.Receipt;
import org.finnexplorer.saasreview.transaction.Transaction;
import org.finnexplorer.saasreview.user.User;
import org.hibernate.envers.Audited;
import org.hibernate.envers.RelationTargetAuditMode;

@Entity
@Audited
@Table(name = "reviews")
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Review {

    @Id @GeneratedValue @EqualsAndHashCode.Include private UUID id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transaction_id")
    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    private Transaction transaction;

    // A review has a transaction (local business) or a receipt (subscription plan).
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "receipt_id", unique = true)
    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    private Receipt receipt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "business_id", nullable = false)
    private Business business;

    @Column(nullable = false)
    private int businessVersion;

    @Column(nullable = false)
    private short rating;

    private String comment;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
