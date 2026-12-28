package org.finnexplorer.saasreview.business;

import jakarta.persistence.*;
import java.util.UUID;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

/** A subscription brand such as Netflix. Each of its plans is a {@link Business}. */
@Entity
@Table(name = "services")
@Getter
@Setter
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
public class Brand {

    @Id @GeneratedValue @EqualsAndHashCode.Include private UUID id;

    @Column(nullable = false, unique = true)
    private String name;
}
