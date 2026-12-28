package org.finnexplorer.saasreview.receipt;

import java.util.Optional;

/** Reads one service's receipt from its text. */
public interface ReceiptParser {

    /** Empty if this is not this service's receipt, or a detail is missing. */
    Optional<ParsedReceipt> parse(String text);
}
