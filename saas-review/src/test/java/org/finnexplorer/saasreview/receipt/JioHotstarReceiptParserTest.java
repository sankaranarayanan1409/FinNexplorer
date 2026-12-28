package org.finnexplorer.saasreview.receipt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class JioHotstarReceiptParserTest {

    // Made up.
    private static final String RECEIPT =
            """
            JioHotstar
            Jiostar India Private Limited
            Tax Invoice
            Invoice No: 10000000000001 Date: 2026-03-05 09:00:00
            Name of Package: Premium 1 Year (1499)
            Period of subscription: 2026-03-05 to 2027-03-04
            Total - 1499.00 INR
            """;

    private final JioHotstarReceiptParser parser = new JioHotstarReceiptParser();

    @Test
    void readsPlanPeriodAndInvoiceNumber() {
        ParsedReceipt expected =
                new ParsedReceipt(
                        "JioHotstar",
                        "Premium 1 Year",
                        LocalDate.of(2026, 3, 5),
                        LocalDate.of(2027, 3, 4),
                        "10000000000001");

        assertEquals(expected, parser.parse(RECEIPT).orElseThrow());
    }

    @Test
    void ignoresReceiptWithAPartMissingOrImpossible() {
        assertTrue(parser.parse(RECEIPT.replace("Name of Package", "Pack")).isEmpty());
        assertTrue(parser.parse(RECEIPT.replace("2027-03-04", "2027-02-30")).isEmpty());
        assertTrue(parser.parse("Some other shop").isEmpty());
    }
}
