package org.finnexplorer.saasreview.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthTest {

    private static final String EMAIL = "new.user@example.com";
    private static final String PHONE = "+910000000001";
    private static final String PASSWORD = "correct-horse";

    @Autowired private MockMvc mockMvc;

    @Test
    void registeredUserCanLogIn() throws Exception {
        register(EMAIL, PHONE, PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty());

        login("New.User@Example.com", PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void sameEmailCannotRegisterTwice() throws Exception {
        register(EMAIL, PHONE, PASSWORD).andExpect(status().isCreated());

        register(EMAIL, "+910000000002", PASSWORD).andExpect(status().isConflict());
    }

    @Test
    void wrongPasswordAndUnknownEmailAreRefused() throws Exception {
        register(EMAIL, PHONE, PASSWORD).andExpect(status().isCreated());

        login(EMAIL, "wrong-password").andExpect(status().isUnauthorized());
        login("nobody@example.com", PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void shortOrOverlongPasswordIsRefused() throws Exception {
        register(EMAIL, PHONE, "short").andExpect(status().isBadRequest());
        register(EMAIL, PHONE, "a".repeat(73)).andExpect(status().isBadRequest());
    }

    private ResultActions register(String email, String phone, String password) throws Exception {
        String body =
                """
                {"email": "%s", "phone": "%s", "password": "%s"}
                """
                        .formatted(email, phone, password);
        return mockMvc.perform(
                post("/auth/register").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions login(String email, String password) throws Exception {
        String body =
                """
                {"email": "%s", "password": "%s"}
                """
                        .formatted(email, password);
        return mockMvc.perform(
                post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
