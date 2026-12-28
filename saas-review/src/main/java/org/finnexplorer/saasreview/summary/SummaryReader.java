package org.finnexplorer.saasreview.summary;

import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** The stored summary of a plan, for its page. */
@Component
@RequiredArgsConstructor
public class SummaryReader {

    private final SummaryStore store;

    public List<Theme> themes(UUID planId, int version) {
        List<Theme> themes = store.find(planId, version).orElse(List.of());
        if (themes.isEmpty()) {
            return themes;
        }
        // A review can be held after the summary was written. Its theme goes until the rewrite.
        HashSet<String> published = new HashSet<>(store.publishedIds(planId, version));
        return themes.stream().filter(theme -> published.containsAll(theme.reviewIds())).toList();
    }
}
