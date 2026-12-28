package org.finnexplorer.saasreview.summary;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class MadeUpReviewsTest {

    @Test
    void sameSeedGivesTheSameData() {
        assertEquals(MadeUpReviews.plans(30, 42), MadeUpReviews.plans(30, 42));
    }

    @Test
    void rareThemeAppearsInExactlyTwoReviews() {
        for (MadeUpReviews.Plan plan : MadeUpReviews.plans(30, 42)) {
            assertTrue(plan.reviews().size() >= 15);
            assertEquals(
                    2,
                    plan.reviews().stream()
                            .filter(review -> review.themes().contains(plan.rareTheme()))
                            .count());
        }
    }
}
