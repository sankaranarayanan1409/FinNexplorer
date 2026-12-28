package org.finnexplorer.saasreview.receipt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class AmazonPrimeReceiptParserTest {

    // Made up.
    private static final String RECEIPT =
            """
            Tax Invoice/Bill of Supply/Cash Memo
            Amazon.in - Amazon Seller Services Private Limited
            Order Number: 111-2222222-3333333 Invoice Number : IN-1000
            Order Date: 05.03.2026 Invoice Details : KA-1-2526
            1 Amazon Prime (Yearly Membership) | X000000000 (
            prime-annual ) 1,270.34 1 1,270.34 18% IGST 228.66 1,499.00
            """;

    private final AmazonPrimeReceiptParser parser = new AmazonPrimeReceiptParser();

    @Test
    void readsPlanOrderNumberAndWorksOutThePaidPeriod() {
        ParsedReceipt expected =
                new ParsedReceipt(
                        "Amazon Prime",
                        "Yearly",
                        LocalDate.of(2026, 3, 5),
                        LocalDate.of(2027, 3, 4),
                        "111-2222222-3333333");

        assertEquals(expected, parser.parse(RECEIPT).orElseThrow());
    }

    @Test
    void monthlyMembershipEndsAMonthLater() {
        ParsedReceipt receipt = parser.parse(RECEIPT.replace("Yearly", "Monthly")).orElseThrow();

        assertEquals(LocalDate.of(2026, 4, 4), receipt.paidUntil());
    }

    @Test
    void ignoresOtherAmazonOrdersAndImpossibleDates() {
        assertTrue(parser.parse(RECEIPT.replace("Amazon Prime (", "Phone cover (")).isEmpty());
        assertTrue(parser.parse(RECEIPT.replace("05.03.2026", "31.02.2026")).isEmpty());
    }
}
