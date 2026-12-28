package org.finnexplorer.saasreview.receipt;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** The reason is shown to the person who uploaded, so it must not repeat receipt text. */
@Getter
class ReceiptRefusedException extends RuntimeException {

    private final HttpStatus status;

    ReceiptRefusedException(HttpStatus status, String reason) {
        super(reason);
        this.status = status;
    }
}
