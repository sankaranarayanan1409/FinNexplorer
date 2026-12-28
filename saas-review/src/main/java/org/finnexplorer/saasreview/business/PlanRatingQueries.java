package org.finnexplorer.saasreview.business;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.finnexplorer.saasreview.aggregates.RatingCalculator;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Read-only queries behind the plan pages. */
@Repository
@RequiredArgsConstructor
class PlanRatingQueries {

    record Rating(BigDecimal score, int reviewCount) {}

    record AttributeAverage(String name, BigDecimal average) {}

    record PublicReview(UUID id, int rating, String comment, String postedOn, String proof) {}

    private final JdbcTemplate jdbc;

    Rating rating(UUID planId, int version) {
        return jdbc
                .query(
                        "SELECT weighted_sum, weight_total, review_count"
                                + " FROM business_rating_aggregates"
                                + " WHERE business_id = ? AND business_version = ?",
                        (row, number) ->
                                new Rating(
                                        RatingCalculator.score(
                                                row.getBigDecimal(1), row.getBigDecimal(2)),
                                        row.getInt(3)),
                        planId,
                        version)
                .stream()
                .findFirst()
                .orElse(new Rating(null, 0));
    }

    // Averaged per customer first, so that each customer has one voice here too.
    List<AttributeAverage> attributeAverages(UUID planId, int version) {
        return jdbc.query(
                "SELECT name, ROUND(AVG(customer_average), 2) FROM ("
                        + "  SELECT a.attribute_name AS name, AVG(x.rating) AS customer_average"
                        + "  FROM review_attribute_ratings x"
                        + "  JOIN reviews r ON r.id = x.review_id"
                        + "  JOIN business_attributes a ON a.id = x.attribute_id"
                        + "  WHERE r.business_id = ? AND r.business_version = ?"
                        + "  AND r.status = 'PUBLISHED'"
                        + "  GROUP BY a.attribute_name, r.user_id"
                        + ") per_customer GROUP BY name ORDER BY name",
                (row, number) -> new AttributeAverage(row.getString(1), row.getBigDecimal(2)),
                planId,
                version);
    }

    List<PublicReview> latestReviews(UUID planId, int version) {
        return jdbc.query(
                "SELECT id, rating, comment, created_at FROM reviews"
                        + " WHERE business_id = ? AND business_version = ?"
                        + " AND status = 'PUBLISHED'"
                        + " ORDER BY created_at DESC LIMIT 50",
                (row, number) ->
                        new PublicReview(
                                row.getObject(1, UUID.class),
                                row.getInt(2),
                                row.getString(3),
                                row.getDate(4).toString(),
                                "Receipt uploaded"),
                planId,
                version);
    }
}
