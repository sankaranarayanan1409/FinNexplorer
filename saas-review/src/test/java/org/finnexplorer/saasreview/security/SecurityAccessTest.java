package org.finnexplorer.saasreview.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityAccessTest {

    // Has no handler, so a request that gets past security answers 404.
    private static final String PROTECTED_PATH = "/no-such-route";

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtUtil jwtUtil;

    @Test
    void healthNeedsNoToken() throws Exception {
        mockMvc.perform(get("/health")).andExpect(status().isOk());
    }

    @Test
    void requestWithoutTokenIsRefused() throws Exception {
        mockMvc.perform(get(PROTECTED_PATH)).andExpect(status().isForbidden());
    }

    @Test
    void requestWithBadTokenIsRefused() throws Exception {
        mockMvc.perform(get(PROTECTED_PATH).header("Authorization", "Bearer not-a-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void requestWithValidTokenGetsThrough() throws Exception {
        String token =
                jwtUtil.generateToken(
                        UserPrincipal.fromToken(UUID.randomUUID(), "user@example.com"));

        mockMvc.perform(get(PROTECTED_PATH).header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }
}
