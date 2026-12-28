package org.finnexplorer.saasreview.business;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import org.finnexplorer.saasreview.user.User;
import org.hibernate.envers.Audited;
import org.hibernate.envers.RelationTargetAuditMode;

@Entity
@Audited
@Table(name = "businesses")
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Business {

    @Id @GeneratedValue @EqualsAndHashCode.Include private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private User owner;

    // Set for subscription plans. Empty for a local business.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "service_id")
    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    private Brand brand;

    @Column(nullable = false)
    private String name;

    private String description;

    @ManyToOne
    @JoinColumn(name = "business_type_id")
    @Audited(targetAuditMode = RelationTargetAuditMode.NOT_AUDITED)
    private BusinessType businessType;

    private String city;
    private String location;

    @Column(nullable = false)
    private int version = 1;

    @Column(nullable = false)
    private LocalDateTime currentVersionSince;

    private LocalDateTime lastResetAt;

    @Column(nullable = false)
    private int resetCount;

    @Column(nullable = false)
    private LocalDateTime createdAt;
}
