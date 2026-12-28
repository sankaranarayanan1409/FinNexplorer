package org.finnexplorer.saasreview.business;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface BusinessRepository extends JpaRepository<Business, UUID> {

    @Query("select b from Business b join fetch b.brand" + " order by b.brand.name, b.name")
    List<Business> findAllPlans();

    @Query(
            "select b from Business b join fetch b.brand join fetch b.businessType t"
                    + " left join fetch t.attributes where b.id = :id")
    Optional<Business> findPlan(UUID id);

    Optional<Business> findByBrandNameAndName(String brandName, String name);
}
