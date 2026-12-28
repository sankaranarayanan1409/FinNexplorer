package org.finnexplorer.saasreview;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class WebhookAccessTests {

    @Autowired private MockMvc mockMvc;

    @Test
    void webhookNeedsNoToken() throws Exception {
        // 404 until the handler exists. Security would have answered 403.
        mockMvc.perform(post("/transactions/webhook")).andExpect(status().isNotFound());
    }

    @Test
    void otherTransactionRoutesStillNeedAToken() throws Exception {
        mockMvc.perform(post("/transactions")).andExpect(status().isForbidden());
    }
}
