package org.finnexplorer.saasreview.receipt;

import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.finnexplorer.saasreview.business.Business;
import org.finnexplorer.saasreview.business.BusinessRepository;
import org.finnexplorer.saasreview.user.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
class ReceiptService {

    // A receipt can still be used this many days after its paid period ends.
    private static final int DAYS_AFTER_PERIOD = 5;

    private static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");

    private final ReceiptTextReader textReader;
    private final List<ReceiptParser> parsers;
    private final BusinessRepository businesses;
    private final UserRepository users;
    private final ReceiptRepository receipts;

    Receipt accept(UUID userId, byte[] file) {
        ParsedReceipt parsed = parse(read(file));
        checkPeriod(parsed);

        Business plan =
                businesses
                        .findByBrandNameAndName(parsed.service(), parsed.plan())
                        .orElseThrow(() -> refused("This plan is not supported yet"));

        String fileHash = sha256(file);
        String referenceHash = referenceHash(parsed);
        if (receipts.existsByFileHashOrReferenceHash(fileHash, referenceHash)) {
            throw alreadyUsed();
        }

        Receipt receipt = new Receipt();
        receipt.setUser(users.getReferenceById(userId));
        receipt.setPlan(plan);
        receipt.setPaidFrom(parsed.paidFrom());
        receipt.setPaidUntil(parsed.paidUntil());
        receipt.setFileHash(fileHash);
        receipt.setReferenceHash(referenceHash);
        receipt.setCreatedAt(LocalDateTime.now());
        try {
            return receipts.saveAndFlush(receipt);
        } catch (DataIntegrityViolationException e) {
            // The same receipt was uploaded twice at the same moment.
            throw alreadyUsed();
        }
    }

    private String read(byte[] file) {
        try {
            return textReader.read(file);
        } catch (UncheckedIOException | IllegalStateException e) {
            // The exception is not logged, because it could carry receipt text.
            throw refused("The file could not be read");
        }
    }

    private ParsedReceipt parse(String text) {
        return parsers.stream()
                .map(parser -> parser.parse(text))
                .flatMap(Optional::stream)
                .findFirst()
                .orElseThrow(() -> refused("This is not a receipt we can read yet"));
    }

    private void checkPeriod(ParsedReceipt parsed) {
        LocalDate today = LocalDate.now(INDIA);
        if (parsed.paidFrom().isAfter(today)) {
            throw refused("The paid period has not started yet");
        }
        if (parsed.paidUntil().isBefore(today.minusDays(DAYS_AFTER_PERIOD))) {
            throw refused("The paid period ended on " + parsed.paidUntil());
        }
    }

    // Screenshot reading can turn a zero into the letter O, so both count as the same.
    static String referenceHash(ParsedReceipt parsed) {
        String reference = parsed.reference().toUpperCase().replace('O', '0');
        return sha256((parsed.service() + ":" + reference).getBytes(StandardCharsets.UTF_8));
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static ReceiptRefusedException refused(String reason) {
        return new ReceiptRefusedException(HttpStatus.UNPROCESSABLE_ENTITY, reason);
    }

    private static ReceiptRefusedException alreadyUsed() {
        return new ReceiptRefusedException(HttpStatus.CONFLICT, "This receipt was already used");
    }
}
