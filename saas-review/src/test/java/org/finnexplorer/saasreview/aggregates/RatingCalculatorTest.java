package org.finnexplorer.saasreview.aggregates;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class RatingCalculatorTest {

    @Test
    void reviewSeventyDaysLaterWeighsAboutTwiceAsMuch() {
        LocalDateTime day = LocalDateTime.of(2026, 3, 1, 10, 0);

        double ratio =
                RatingCalculator.weight(day.plusDays(70)).doubleValue()
                        / RatingCalculator.weight(day).doubleValue();

        assertEquals(2.0, ratio, 0.02);
    }

    @Test
    void scoreIsRoundedToTwoPlaces() {
        assertEquals(
                new BigDecimal("3.67"),
                RatingCalculator.score(new BigDecimal("11"), new BigDecimal("3")));
    }

    @Test
    void noReviewsHaveNoScore() {
        assertNull(RatingCalculator.score(BigDecimal.ZERO, BigDecimal.ZERO));
    }
}
