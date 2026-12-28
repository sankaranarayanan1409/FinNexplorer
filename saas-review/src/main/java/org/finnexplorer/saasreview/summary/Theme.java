package org.finnexplorer.saasreview.summary;

import java.util.List;

/** A theme that passed the checks. {@code count} is worked out by the code. */
public record Theme(
        String label, boolean praise, String sentence, int count, List<String> reviewIds) {}
