package org.finnexplorer.saasreview.business;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.List;
import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "business_types")
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class BusinessType {

    @Id @EqualsAndHashCode.Include private UUID id;

    private String name;

    @OneToMany(mappedBy = "businessType")
    private List<BusinessAttribute> attributes;
}
