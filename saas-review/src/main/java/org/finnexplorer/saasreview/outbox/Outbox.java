package org.finnexplorer.saasreview.outbox;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import org.finnexplorer.saasreview.transaction.Transaction;

@Entity
@Table(name = "outbox")
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Outbox {

    @Id @GeneratedValue @EqualsAndHashCode.Include private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transaction_id", nullable = false)
    private Transaction transaction;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(columnDefinition = "jsonb")
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OutboxStatus status;

    @Column(nullable = false)
    private int retryCount;

    private LocalDateTime lastAttemptedAt;

    @Column(nullable = false)
    private LocalDateTime createdAt;
}
