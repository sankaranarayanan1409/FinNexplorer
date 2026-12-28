package org.finnexplorer.saasreview;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import org.finnexplorer.saasreview.aggregates.BusinessRatingAggregate;
import org.finnexplorer.saasreview.business.Business;
import org.finnexplorer.saasreview.business.BusinessType;
import org.finnexplorer.saasreview.outbox.Outbox;
import org.finnexplorer.saasreview.outbox.OutboxStatus;
import org.finnexplorer.saasreview.transaction.Transaction;
import org.finnexplorer.saasreview.transaction.TransactionStatus;
import org.finnexplorer.saasreview.user.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/** Saves entities to a real Postgres, so a mismatch with the Flyway schema fails here. */
@SpringBootTest
@Transactional
class EntityMappingTests {

    @Autowired private EntityManager entityManager;

    @Test
    void savesTransactionAndOutboxRows() {
        Transaction transaction = saveTransaction();

        Outbox outbox = new Outbox();
        outbox.setTransaction(transaction);
        outbox.setEventType("PAYMENT_COMPLETED");
        outbox.setPayload("{\"transactionId\": \"" + transaction.getId() + "\"}");
        outbox.setStatus(OutboxStatus.PENDING);
        outbox.setCreatedAt(LocalDateTime.now());
        entityManager.persist(outbox);

        entityManager.flush();
    }

    @Test
    void queriesCanNameAStatusDirectly() {
        saveTransaction();

        entityManager.createQuery("from Transaction where status = REQUESTED").getResultList();
        entityManager.createQuery("from Outbox where status = PENDING").getResultList();
    }

    @Test
    void savesRatingWeightsFiveYearsFromTheStartDate() {
        BigDecimal weight = BigDecimal.valueOf(Math.exp(0.01 * 5 * 365));

        BusinessRatingAggregate aggregate = new BusinessRatingAggregate();
        aggregate.setBusinessId(saveTransaction().getBusiness().getId());
        aggregate.setBusinessVersion(1);
        aggregate.setWeightedSum(weight.multiply(BigDecimal.valueOf(5)));
        aggregate.setWeightTotal(weight);
        aggregate.setReviewCount(1);
        aggregate.setLastUpdatedAt(LocalDateTime.now());
        entityManager.persist(aggregate);

        entityManager.flush();
    }

    @Test
    void seededPlansBelongToAServiceAndHaveNoOwner() {
        Business plan =
                entityManager
                        .createQuery(
                                "from Business where brand.name = 'Netflix' and name = 'Premium'",
                                Business.class)
                        .getSingleResult();

        assertNull(plan.getOwner());
        assertEquals(5, plan.getBusinessType().getAttributes().size());
    }

    private Transaction saveTransaction() {
        String unique = UUID.randomUUID().toString().substring(0, 12);

        User owner = new User();
        owner.setEmail(unique + "@example.com");
        owner.setPhone(unique);
        owner.setPasswordHash("hash");
        owner.setCreatedAt(LocalDateTime.now());
        entityManager.persist(owner);

        Business business = new Business();
        business.setOwner(owner);
        business.setName("Test Cafe");
        business.setCity("Chennai");
        business.setBusinessType(
                entityManager
                        .createQuery("from BusinessType where name = 'cafe'", BusinessType.class)
                        .getSingleResult());
        business.setCurrentVersionSince(LocalDateTime.now());
        business.setCreatedAt(LocalDateTime.now());
        entityManager.persist(business);

        Transaction transaction = new Transaction();
        transaction.setBusiness(business);
        transaction.setBusinessVersion(1);
        transaction.setAmount(new BigDecimal("250.00"));
        transaction.setStatus(TransactionStatus.REQUESTED);
        transaction.setExpiresAt(LocalDateTime.now().plusMinutes(15));
        transaction.setCreatedAt(LocalDateTime.now());
        entityManager.persist(transaction);
        entityManager.flush();
        return transaction;
    }
}
