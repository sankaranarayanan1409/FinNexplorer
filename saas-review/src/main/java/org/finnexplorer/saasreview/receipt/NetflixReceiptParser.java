package org.finnexplorer.saasreview.receipt;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Netflix India invoices. The text usually comes from a screenshot, so expect reading mistakes. */
@Component
public class NetflixReceiptParser implements ReceiptParser {

    private static final Pattern INVOICE =
            Pattern.compile("Invoice No\\.?\\s+([0-9A-FO]{5}(?:-[0-9A-FO]{5}){3})\\b");

    // "Premium plan 19/12/26—18/01/27". The dash is read in different ways, so accept any.
    private static final Pattern PLAN_AND_PERIOD =
            Pattern.compile(
                    "(Mobile|Basic|Standard|Premium) plan\\s+(\\d{2}/\\d{2}/\\d{2})"
                            + "\\D{1,5}(\\d{2}/\\d{2}/\\d{2})");

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("dd/MM/uu", Locale.ROOT)
                    .withResolverStyle(ResolverStyle.STRICT);

    @Override
    public Optional<ParsedReceipt> parse(String text) {
        Matcher invoice = INVOICE.matcher(text);
        Matcher plan = PLAN_AND_PERIOD.matcher(text);
        if (!text.contains("Netflix Entertainment Services") || !invoice.find() || !plan.find()) {
            return Optional.empty();
        }
        try {
            return Optional.of(
                    new ParsedReceipt(
                            "Netflix",
                            plan.group(1),
                            LocalDate.parse(plan.group(2), DATE),
                            LocalDate.parse(plan.group(3), DATE),
                            // Screenshot reading confuses the letter O with zero.
                            invoice.group(1).replace('O', '0')));
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }
}
