package org.finnexplorer.saasreview.summary;

import java.util.List;

public interface SummaryModel {

    record Result(DraftSummary summary, long inputTokens, long outputTokens) {}

    Result summarize(String planName, List<ReviewInput> reviews);

    String name();
}
