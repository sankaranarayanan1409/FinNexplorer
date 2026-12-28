package org.finnexplorer.saasreview.transaction;

import com.razorpay.RazorpayException;
import com.razorpay.Utils;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/** Public route (see SecurityConfig). The signature is the only proof the caller is Razorpay. */
@RestController
public class RazorpayWebhookController {

    private final String webhookSecret;

    public RazorpayWebhookController(@Value("${app.razorpay.webhook-secret}") String secret) {
        this.webhookSecret = secret;
    }

    // The body is taken as raw bytes: parsing and re-writing the JSON would change the signature.
    @PostMapping("/transactions/webhook")
    public ResponseEntity<Void> receive(
            @RequestBody byte[] body, @RequestHeader("X-Razorpay-Signature") String signature)
            throws RazorpayException {
        String payload = new String(body, StandardCharsets.UTF_8);
        if (!Utils.verifyWebhookSignature(payload, signature, webhookSecret)) {
            return ResponseEntity.badRequest().build();
        }
        // Updating the transaction comes in a later PR.
        return ResponseEntity.ok().build();
    }
}
