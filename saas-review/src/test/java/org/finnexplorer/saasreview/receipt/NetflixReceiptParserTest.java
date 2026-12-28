package org.finnexplorer.saasreview.receipt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class NetflixReceiptParserTest {

    // Made up. Laid out like the text read from a screenshot, with an O where a zero belongs.
    private static final String RECEIPT =
            """
            NETFLIX
            Netflix Entertainment Services India LLP.
            Invoice No. OA1B2-3C4D5-E6F7A-8B9C0
            Description Service Period Amount IGST % IGST Total
            Premium plan 05/03/26—04/04/26 550 18% 99 649
            Paid on 05/03/26, 9:00 am
            """;

    private final NetflixReceiptParser parser = new NetflixReceiptParser();

    @Test
    void readsPlanPeriodAndInvoiceNumber() {
        ParsedReceipt expected =
                new ParsedReceipt(
                        "Netflix",
                        "Premium",
                        LocalDate.of(2026, 3, 5),
                        LocalDate.of(2026, 4, 4),
                        "0A1B2-3C4D5-E6F7A-8B9C0");

        assertEquals(expected, parser.parse(RECEIPT).orElseThrow());
    }

    @Test
    void ignoresReceiptWithAPartMissingOrImpossible() {
        assertTrue(parser.parse(RECEIPT.replace("Invoice No.", "Ref")).isEmpty());
        assertTrue(parser.parse(RECEIPT.replace("04/04/26", "31/02/26")).isEmpty());
        assertTrue(parser.parse("Some other shop").isEmpty());
    }
}
