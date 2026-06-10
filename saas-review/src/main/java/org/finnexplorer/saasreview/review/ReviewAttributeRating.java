package org.finnexplorer.saasreview.review;

import jakarta.persistence.*;
import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import org.finnexplorer.saasreview.business.BusinessAttribute;

@Entity
@Table(
        name = "review_attribute_ratings",
        uniqueConstraints = @UniqueConstraint(columnNames = {"review_id", "attribute_id"}))
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class ReviewAttributeRating {

    @Id @GeneratedValue @EqualsAndHashCode.Include private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "review_id", nullable = false)
    private Review review;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "attribute_id", nullable = false)
    private BusinessAttribute attribute;

    @Column(nullable = false)
    private short rating;
}
