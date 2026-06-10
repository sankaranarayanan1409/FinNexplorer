package org.finnexplorer.saasreview.business;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(
        name = "business_attributes",
        uniqueConstraints = @UniqueConstraint(columnNames = {"business_type_id", "attribute_name"}))
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class BusinessAttribute {

    @Id @GeneratedValue @EqualsAndHashCode.Include private UUID id;

    @Column(name = "attribute_name", nullable = false)
    private String attributeName;

    @ManyToOne
    @JoinColumn(name = "business_type_id", nullable = false)
    private BusinessType businessType;

    @Column(nullable = false)
    private LocalDateTime createdAt;
}
