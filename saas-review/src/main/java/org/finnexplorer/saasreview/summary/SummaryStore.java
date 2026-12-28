package org.finnexplorer.saasreview.summary;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/** The queries behind summaries. Each call commits on its own. */
@Repository
@RequiredArgsConstructor
class SummaryStore {

    private static final int MAX_REVIEWS = 200;
    private static final int MAX_ATTEMPTS = 5;

    private final JdbcTemplate jdbc;
    private final ObjectMapper json = new ObjectMapper();

    record Plan(String name, int version) {}

    // A row left in PROCESSING for 10 minutes belongs to a run that died.
    private static final String WAITING =
            "(status = 'PENDING' OR (status = 'PROCESSING'"
                    + " AND last_attempted_at < now() - interval '10 minutes'))";

    List<UUID> plansWithAtLeast(int changes) {
        return jdbc.queryForList(
                "SELECT business_id FROM outbox WHERE event_type = ? AND "
                        + WAITING
                        + " GROUP BY business_id HAVING count(*) >= ?",
                UUID.class,
                SummaryOutbox.EVENT,
                changes);
    }

    // SKIP LOCKED, so that two runs never take the same row.
    List<UUID> claim(UUID planId) {
        return jdbc.queryForList(
                "UPDATE outbox SET status = 'PROCESSING', last_attempted_at = now()"
                        + " WHERE id IN (SELECT id FROM outbox WHERE business_id = ?"
                        + " AND event_type = ? AND "
                        + WAITING
                        + " FOR UPDATE SKIP LOCKED) RETURNING id",
                UUID.class,
                planId,
                SummaryOutbox.EVENT);
    }

    void markDone(List<UUID> rows) {
        rows.forEach(id -> jdbc.update("UPDATE outbox SET status = 'SENT' WHERE id = ?", id));
    }

    void markFailed(List<UUID> rows) {
        rows.forEach(
                id ->
                        jdbc.update(
                                "UPDATE outbox SET retry_count = retry_count + 1, status ="
                                        + " (CASE WHEN retry_count + 1 >= ? THEN 'FAILED'"
                                        + " ELSE 'PENDING' END)::outboxstatus WHERE id = ?",
                                MAX_ATTEMPTS,
                                id));
    }

    Plan plan(UUID planId) {
        return jdbc.queryForObject(
                "SELECT s.name || ' ' || b.name, b.version FROM businesses b"
                        + " JOIN services s ON s.id = b.service_id WHERE b.id = ?",
                (row, number) -> new Plan(row.getString(1), row.getInt(2)),
                planId);
    }

    List<ReviewInput> reviews(UUID planId, int version) {
        return jdbc.query(
                "SELECT id, rating, comment FROM reviews WHERE business_id = ?"
                        + " AND business_version = ? AND status = 'PUBLISHED'"
                        + " ORDER BY created_at DESC LIMIT ?",
                (row, number) -> new ReviewInput(row.getString(1), row.getInt(2), row.getString(3)),
                planId,
                version,
                MAX_REVIEWS);
    }

    List<String> publishedIds(UUID planId, int version) {
        return jdbc.queryForList(
                "SELECT id::text FROM reviews WHERE business_id = ? AND business_version = ?"
                        + " AND status = 'PUBLISHED'",
                String.class,
                planId,
                version);
    }

    void save(UUID planId, int version, List<Theme> themes, int reviewCount, String model) {
        jdbc.update(
                "INSERT INTO plan_summaries"
                        + " (business_id, business_version, themes, review_count, model)"
                        + " VALUES (?, ?, ?::jsonb, ?, ?)"
                        + " ON CONFLICT (business_id) DO UPDATE SET"
                        + " business_version = EXCLUDED.business_version,"
                        + " themes = EXCLUDED.themes, review_count = EXCLUDED.review_count,"
                        + " model = EXCLUDED.model, generated_at = now()",
                planId,
                version,
                json.writeValueAsString(themes),
                reviewCount,
                model);
    }

    void delete(UUID planId) {
        jdbc.update("DELETE FROM plan_summaries WHERE business_id = ?", planId);
    }

    Optional<List<Theme>> find(UUID planId, int version) {
        return jdbc
                .queryForList(
                        "SELECT themes::text FROM plan_summaries"
                                + " WHERE business_id = ? AND business_version = ?",
                        String.class,
                        planId,
                        version)
                .stream()
                .findFirst()
                .map(themes -> json.readValue(themes, new TypeReference<List<Theme>>() {}));
    }
}
