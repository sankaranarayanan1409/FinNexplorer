package org.finnexplorer.saasreview.receipt;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** JioHotstar tax invoices. */
@Component
public class JioHotstarReceiptParser implements ReceiptParser {

    private static final Pattern INVOICE = Pattern.compile("Invoice No\\s*:\\s*(\\d+)");

    // "Name of Package: Premium 1 Year (1499)". The price in brackets is left out.
    private static final Pattern PLAN =
            Pattern.compile("Name of Package\\s*:\\s*([^(\\r\\n]+?)\\s*(?:\\(|\\r|\\n)");

    private static final Pattern PERIOD =
            Pattern.compile(
                    "Period of subscription\\s*:\\s*(\\d{4}-\\d{2}-\\d{2}) to (\\d{4}-\\d{2}-\\d{2})");

    @Override
    public Optional<ParsedReceipt> parse(String text) {
        Matcher invoice = INVOICE.matcher(text);
        Matcher plan = PLAN.matcher(text);
        Matcher period = PERIOD.matcher(text);
        if (!text.contains("Jiostar India Private Limited")
                || !invoice.find()
                || !plan.find()
                || !period.find()) {
            return Optional.empty();
        }
        try {
            return Optional.of(
                    new ParsedReceipt(
                            "JioHotstar",
                            plan.group(1),
                            LocalDate.parse(period.group(1)),
                            LocalDate.parse(period.group(2)),
                            invoice.group(1)));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }
}
