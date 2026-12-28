package org.finnexplorer.saasreview.summary;

import java.util.List;

/** What the model returns, before the code has checked it. Public fields give it its schema. */
public class DraftSummary {

    public List<Theme> themes;

    public static class Theme {
        public String label;
        public boolean praise;
        public String sentence;
        public List<String> reviewIds;
    }
}
