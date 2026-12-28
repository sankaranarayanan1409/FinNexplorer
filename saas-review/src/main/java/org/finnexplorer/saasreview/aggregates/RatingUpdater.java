package org.finnexplorer.saasreview.aggregates;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.finnexplorer.saasreview.review.Review;
import org.finnexplorer.saasreview.review.ReviewRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Recalculates one customer's score for a plan, then the plan's rating from all customer scores.
 *
 * <p>Everything is recalculated from rows, never adjusted by a difference, so the same call is
 * right after a new review, an edit or an admin decision.
 *
 * <p>Locks are always taken customer row first, then plan row.
 */
@Component
@RequiredArgsConstructor
public class RatingUpdater {

    private final JdbcTemplate jdbc;
    private final ReviewRepository reviews;

    private record Totals(BigDecimal weightedSum, BigDecimal weightTotal, int reviewCount) {}

    @Transactional(propagation = Propagation.MANDATORY)
    public void recalculate(UUID userId, UUID planId, int version) {
        recalculate(List.of(userId), planId, version);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recalculate(Collection<UUID> userIds, UUID planId, int version) {
        // Sorted, so that two transactions lock customer rows in the same order.
        List<UUID> customers = userIds.stream().distinct().sorted().toList();
        customers.forEach(userId -> lockCustomerRow(userId, planId, version));
        customers.forEach(userId -> updateCustomerRow(userId, planId, version));
        lockPlanRow(planId, version);
        updatePlanRow(planId, version);
    }

    private void lockCustomerRow(UUID userId, UUID planId, int version) {
        jdbc.update(
                "INSERT INTO user_business_rating_aggregates"
                        + " (user_id, business_id, business_version) VALUES (?, ?, ?)"
                        + " ON CONFLICT DO NOTHING",
                userId,
                planId,
                version);
        jdbc.queryForList(
                "SELECT id FROM user_business_rating_aggregates"
                        + " WHERE user_id = ? AND business_id = ? AND business_version = ?"
                        + " FOR UPDATE",
                userId,
                planId,
                version);
    }

    private void updateCustomerRow(UUID userId, UUID planId, int version) {
        List<Review> own = reviews.findByCustomer(userId, planId, version);
        BigDecimal weightedSum = BigDecimal.ZERO;
        BigDecimal weightTotal = BigDecimal.ZERO;
        BigDecimal latestWeight = BigDecimal.ZERO;
        for (Review review : own) {
            BigDecimal weight = RatingCalculator.weight(review.getCreatedAt());
            weightedSum = weightedSum.add(weight.multiply(BigDecimal.valueOf(review.getRating())));
            weightTotal = weightTotal.add(weight);
            latestWeight = latestWeight.max(weight);
        }
        // Store the customer's score already scaled by their latest review, so the plan rating
        // is a plain sum over these rows.
        if (weightTotal.signum() > 0) {
            weightedSum =
                    weightedSum.multiply(latestWeight).divide(weightTotal, 6, RoundingMode.HALF_UP);
        }
        jdbc.update(
                "UPDATE user_business_rating_aggregates SET weighted_sum = ?, weight_total = ?,"
                        + " review_count = ?, last_updated_at = now()"
                        + " WHERE user_id = ? AND business_id = ? AND business_version = ?",
                weightedSum,
                latestWeight,
                own.size(),
                userId,
                planId,
                version);
    }

    private void lockPlanRow(UUID planId, int version) {
        jdbc.update(
                "INSERT INTO business_rating_aggregates (business_id, business_version)"
                        + " VALUES (?, ?) ON CONFLICT DO NOTHING",
                planId,
                version);
        jdbc.queryForList(
                "SELECT id FROM business_rating_aggregates"
                        + " WHERE business_id = ? AND business_version = ? FOR UPDATE",
                planId,
                version);
    }

    private void updatePlanRow(UUID planId, int version) {
        // A new statement after the lock sees what the previous holder committed.
        Totals totals =
                jdbc.queryForObject(
                        "SELECT COALESCE(SUM(weighted_sum), 0), COALESCE(SUM(weight_total), 0),"
                                + " COALESCE(SUM(review_count), 0)"
                                + " FROM user_business_rating_aggregates"
                                + " WHERE business_id = ? AND business_version = ?",
                        (row, number) ->
                                new Totals(
                                        row.getBigDecimal(1), row.getBigDecimal(2), row.getInt(3)),
                        planId,
                        version);
        jdbc.update(
                "UPDATE business_rating_aggregates SET weighted_sum = ?, weight_total = ?,"
                        + " review_count = ?, last_updated_at = now()"
                        + " WHERE business_id = ? AND business_version = ?",
                totals.weightedSum(),
                totals.weightTotal(),
                totals.reviewCount(),
                planId,
                version);
    }
}
