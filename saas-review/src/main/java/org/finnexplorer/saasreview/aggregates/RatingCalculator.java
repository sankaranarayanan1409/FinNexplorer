package org.finnexplorer.saasreview.aggregates;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** The arithmetic of the recency weighted rating. See section 5 of design.md. */
public final class RatingCalculator {

    // About half weight after 70 days.
    private static final double LAMBDA = 0.01;

    // Days are counted from here. Moving it later means recalculating every aggregate.
    private static final LocalDate FIRST_DAY = LocalDate.of(2026, 1, 1);

    private RatingCalculator() {}

    public static BigDecimal weight(LocalDateTime reviewedAt) {
        long day = ChronoUnit.DAYS.between(FIRST_DAY, reviewedAt.toLocalDate());
        return BigDecimal.valueOf(Math.exp(LAMBDA * day)).setScale(6, RoundingMode.HALF_UP);
    }

    /** Null when there is nothing to average. */
    public static BigDecimal score(BigDecimal weightedSum, BigDecimal weightTotal) {
        if (weightTotal.signum() == 0) {
            return null;
        }
        return weightedSum.divide(weightTotal, 2, RoundingMode.HALF_UP);
    }
}
