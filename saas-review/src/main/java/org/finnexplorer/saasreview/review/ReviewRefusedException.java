package org.finnexplorer.saasreview.review;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
class ReviewRefusedException extends RuntimeException {

    private final HttpStatus status;

    ReviewRefusedException(HttpStatus status, String reason) {
        super(reason);
        this.status = status;
    }
}
