package org.finnexplorer.saasreview.summary;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Notes that a plan's reviews changed, in the same transaction as the change. */
@Component
@RequiredArgsConstructor
public class SummaryOutbox {

    static final String EVENT = "PLAN_REVIEWED";

    private final JdbcTemplate jdbc;

    @Transactional(propagation = Propagation.MANDATORY)
    public void planChanged(UUID planId) {
        jdbc.update(
                "INSERT INTO outbox (business_id, event_type, payload) VALUES (?, ?, '{}')",
                planId,
                EVENT);
    }
}
