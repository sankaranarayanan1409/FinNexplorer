package org.finnexplorer.saasreview.summary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class SummaryWorkerTest {

    @Autowired private SummaryWorker worker;
    @Autowired private JdbcTemplate jdbc;
    @MockitoBean private SummaryModel model;

    private UUID planId;

    @BeforeEach
    void pickPlan() {
        planId =
                jdbc.queryForObject(
                        "SELECT id FROM businesses WHERE name = 'Standard'", UUID.class);
        jdbc.update(
                "INSERT INTO outbox (business_id, event_type, payload)"
                        + " VALUES (?, 'PLAN_REVIEWED', '{}')",
                planId);
    }

    @Test
    void planWithFewReviewsNeverReachesTheModel() {
        worker.run(1);

        verify(model, never()).summarize(any(), any());
        assertEquals("SENT", status());
    }

    @Test
    void failedCallIsKeptForAnotherTry() {
        addReviews(10);
        when(model.summarize(any(), any())).thenThrow(new IllegalStateException("down"));

        worker.run(1);

        assertEquals("PENDING", status());
    }

    @Test
    void summaryIsSavedOnceThereAreTenReviews() {
        addReviews(10);
        DraftSummary draft = new DraftSummary();
        draft.themes = List.of();
        when(model.summarize(any(), any())).thenReturn(new SummaryModel.Result(draft, 0, 0));
        when(model.name()).thenReturn("test-model");

        worker.run(1);

        assertEquals(
                10,
                jdbc.queryForObject(
                        "SELECT review_count FROM plan_summaries WHERE business_id = ?",
                        Integer.class,
                        planId));
    }

    private String status() {
        return jdbc.queryForObject(
                "SELECT status::text FROM outbox WHERE business_id = ?", String.class, planId);
    }

    private void addReviews(int count) {
        for (int i = 0; i < count; i++) {
            String unique = UUID.randomUUID().toString();
            UUID user =
                    jdbc.queryForObject(
                            "INSERT INTO users (email, phone, password_hash, created_at)"
                                    + " VALUES (?, ?, 'x', now()) RETURNING id",
                            UUID.class,
                            unique + "@example.com",
                            unique.substring(0, 18));
            UUID receipt =
                    jdbc.queryForObject(
                            "INSERT INTO receipts (user_id, business_id, paid_from, paid_until,"
                                    + " file_hash, reference_hash)"
                                    + " VALUES (?, ?, now(), now(), ?, ?) RETURNING id",
                            UUID.class,
                            user,
                            planId,
                            unique,
                            unique);
            jdbc.update(
                    "INSERT INTO reviews (receipt_id, user_id, business_id, business_version,"
                            + " rating) VALUES (?, ?, ?, 1, 5)",
                    receipt,
                    user,
                    planId);
        }
    }
}
