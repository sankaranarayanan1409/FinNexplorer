package org.finnexplorer.saasreview;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
class WebhookAccessTests {

    @Autowired private MockMvc mockMvc;

    private static final String BODY = "{\"event\": \"payment.captured\"}";

    @Value("${app.razorpay.webhook-secret}")
    private String webhookSecret;

    @Test
    void acceptsCorrectlySignedCallWithoutToken() throws Exception {
        mockMvc.perform(webhook(BODY).header("X-Razorpay-Signature", sign(BODY)))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsBodyChangedAfterSigning() throws Exception {
        mockMvc.perform(webhook(BODY + " ").header("X-Razorpay-Signature", sign(BODY)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsCallWithoutSignature() throws Exception {
        mockMvc.perform(webhook(BODY)).andExpect(status().isBadRequest());
    }

    @Test
    void otherTransactionRoutesStillNeedAToken() throws Exception {
        mockMvc.perform(post("/transactions")).andExpect(status().isForbidden());
    }

    private MockHttpServletRequestBuilder webhook(String body) {
        return post("/transactions/webhook").contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private String sign(String body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
    }
}
