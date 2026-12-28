package org.finnexplorer.saasreview.summary;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Code, not the model, decides what reaches the page. */
final class ThemeChecker {

    private static final int MAX_THEMES = 5;
    private static final int LINKS_PER_THEME = 2;
    private static final Pattern DIGIT = Pattern.compile("\\d");

    private ThemeChecker() {}

    static List<Theme> check(DraftSummary draft, Set<String> knownIds) {
        if (draft.themes == null) {
            return List.of();
        }
        return draft.themes.stream()
                .filter(theme -> isSound(theme, knownIds))
                .map(
                        theme -> {
                            List<String> ids = theme.reviewIds.stream().distinct().toList();
                            return new Theme(
                                    theme.label,
                                    theme.praise,
                                    theme.sentence,
                                    ids.size(),
                                    ids.stream().limit(LINKS_PER_THEME).toList());
                        })
                .sorted(Comparator.comparingInt(Theme::count).reversed())
                .limit(MAX_THEMES)
                .toList();
    }

    private static boolean isSound(DraftSummary.Theme theme, Set<String> knownIds) {
        return theme.label != null
                && theme.sentence != null
                && theme.reviewIds != null
                && !theme.reviewIds.isEmpty()
                && knownIds.containsAll(theme.reviewIds)
                && !DIGIT.matcher(theme.label + theme.sentence).find();
    }
}
