package org.finnexplorer.saasreview.summary;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Rewrites the summaries of plans whose reviews changed. No database transaction is open while the
 * model is called.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SummaryWorker {

    private static final int MIN_REVIEWS = 10;

    private final SummaryStore store;
    private final SummaryModel model;

    /** {@code minChanges} is how many new or changed reviews a plan needs to be worth a call. */
    public void run(int minChanges) {
        store.plansWithAtLeast(minChanges).forEach(this::refresh);
    }

    private void refresh(UUID planId) {
        List<UUID> claimed = store.claim(planId);
        if (claimed.isEmpty()) {
            return;
        }
        try {
            summarize(planId);
            store.markDone(claimed);
        } catch (RuntimeException e) {
            // The old summary stays. One failing plan does not stop the others.
            log.warn("Summary failed for plan {}: {}", planId, e.toString());
            store.markFailed(claimed);
        }
    }

    private void summarize(UUID planId) {
        SummaryStore.Plan plan = store.plan(planId);
        List<ReviewInput> reviews = store.reviews(planId, plan.version());
        if (reviews.size() < MIN_REVIEWS) {
            store.delete(planId);
            return;
        }
        Set<String> ids = reviews.stream().map(ReviewInput::id).collect(Collectors.toSet());
        List<Theme> themes =
                ThemeChecker.check(model.summarize(plan.name(), reviews).summary(), ids);
        store.save(planId, plan.version(), themes, reviews.size(), model.name());
    }
}
