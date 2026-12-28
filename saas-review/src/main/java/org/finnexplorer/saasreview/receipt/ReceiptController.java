package org.finnexplorer.saasreview.receipt;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.finnexplorer.saasreview.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
public class ReceiptController {

    private final ReceiptService receiptService;

    @Value("${app.review.unlock-window-days}")
    private int unlockWindowDays;

    record ReceiptResponse(
            UUID id,
            UUID planId,
            LocalDate paidFrom,
            LocalDate paidUntil,
            LocalDateTime reviewUntil) {}

    @PostMapping("/receipts")
    @ResponseStatus(HttpStatus.CREATED)
    ReceiptResponse upload(
            @AuthenticationPrincipal UserPrincipal user, @RequestParam("file") MultipartFile file)
            throws IOException {
        Receipt receipt = receiptService.accept(user.getId(), file.getBytes());
        return new ReceiptResponse(
                receipt.getId(),
                receipt.getPlan().getId(),
                receipt.getPaidFrom(),
                receipt.getPaidUntil(),
                receipt.getCreatedAt().plusDays(unlockWindowDays));
    }

    @ExceptionHandler
    ProblemDetail refused(ReceiptRefusedException e) {
        return ProblemDetail.forStatusAndDetail(e.getStatus(), e.getMessage());
    }
}
