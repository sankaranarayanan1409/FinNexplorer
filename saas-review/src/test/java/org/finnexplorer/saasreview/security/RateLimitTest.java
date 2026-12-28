package org.finnexplorer.saasreview.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class RateLimitTest {

    @Autowired private MockMvc mockMvc;

    @Test
    void requestOverTheLimitGets429() throws Exception {
        for (int i = 0; i < 20; i++) {
            login("203.0.113.7").andExpect(status().isBadRequest());
        }

        login("203.0.113.7").andExpect(status().isTooManyRequests());
        login("203.0.113.8").andExpect(status().isBadRequest());
    }

    private org.springframework.test.web.servlet.ResultActions login(String address)
            throws Exception {
        return mockMvc.perform(
                post("/auth/login")
                        .header("X-Forwarded-For", address)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("not json"));
    }
}
