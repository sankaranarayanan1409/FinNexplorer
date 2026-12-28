package org.finnexplorer.saasreview.receipt;

import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Amazon.in invoices for Prime membership. They print no end date, so it is worked out from the
 * order date and the length of the membership.
 */
@Component
public class AmazonPrimeReceiptParser implements ReceiptParser {

    // The order number identifies the purchase. The invoice number is only the seller's series.
    private static final Pattern ORDER_NUMBER =
            Pattern.compile("Order Number\\s*:\\s*(\\d{3}-\\d{7}-\\d{7})");

    private static final Pattern ORDER_DATE =
            Pattern.compile("Order Date\\s*:\\s*(\\d{2}\\.\\d{2}\\.\\d{4})");

    // The line can wrap inside the description, hence \s+ between the words.
    private static final Pattern MEMBERSHIP =
            Pattern.compile("Amazon\\s+Prime\\s+\\((Monthly|Quarterly|Yearly)\\s+Membership\\)");

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd.MM.uuuu", Locale.ROOT)
                    .withResolverStyle(ResolverStyle.STRICT);

    @Override
    public Optional<ParsedReceipt> parse(String text) {
        Matcher orderNumber = ORDER_NUMBER.matcher(text);
        Matcher orderDate = ORDER_DATE.matcher(text);
        Matcher membership = MEMBERSHIP.matcher(text);
        if (!text.contains("Amazon Seller Services")
                || !orderNumber.find()
                || !orderDate.find()
                || !membership.find()) {
            return Optional.empty();
        }
        try {
            LocalDate paidFrom = LocalDate.parse(orderDate.group(1), DATE);
            String length = membership.group(1);
            return Optional.of(
                    new ParsedReceipt(
                            "Amazon Prime",
                            length,
                            paidFrom,
                            paidFrom.plus(periodOf(length)).minusDays(1),
                            orderNumber.group(1)));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    private Period periodOf(String length) {
        return switch (length) {
            case "Monthly" -> Period.ofMonths(1);
            case "Quarterly" -> Period.ofMonths(3);
            default -> Period.ofYears(1);
        };
    }
}
