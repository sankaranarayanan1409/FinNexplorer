package org.finnexplorer.saasreview.aggregates;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(
        name = "business_rating_aggregates",
        uniqueConstraints = @UniqueConstraint(columnNames = {"business_id", "business_version"}))
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class BusinessRatingAggregate {

    @Id @GeneratedValue @EqualsAndHashCode.Include private UUID id;

    @Column(name = "business_id", nullable = false)
    private UUID businessId;

    @Column(name = "business_version", nullable = false)
    private int businessVersion;

    @Column(name = "weighted_sum", nullable = false)
    private BigDecimal weightedSum;

    @Column(name = "weight_total", nullable = false)
    private BigDecimal weightTotal;

    @Column(name = "review_count", nullable = false)
    private int reviewCount;

    @Column(name = "last_updated_at", nullable = false)
    private LocalDateTime lastUpdatedAt;
}
