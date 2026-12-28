package org.finnexplorer.saasreview.receipt;

import java.time.LocalDate;

/**
 * The only details kept from a receipt. {@code reference} is the invoice or order number, used to
 * spot a receipt that was already uploaded.
 */
public record ParsedReceipt(
        String service, String plan, LocalDate paidFrom, LocalDate paidUntil, String reference) {}
