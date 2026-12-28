package org.finnexplorer.saasreview.business;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class CatalogTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private BusinessRepository businesses;

    @Test
    void anyoneCanListServicesWithTheirPlans() throws Exception {
        mockMvc.perform(get("/services"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Amazon Prime"))
                .andExpect(jsonPath("$[0].plans.length()").value(3));
    }

    @Test
    void planShowsItsServiceAndAttributes() throws Exception {
        UUID id = businesses.findAllPlans().get(0).getId();

        mockMvc.perform(get("/plans/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("Amazon Prime"))
                .andExpect(jsonPath("$.attributes.length()").value(5));
    }

    @Test
    void planWithoutReviewsHasNoScore() throws Exception {
        UUID id = businesses.findByBrandNameAndName("Netflix", "Mobile").orElseThrow().getId();

        mockMvc.perform(get("/plans/" + id))
                .andExpect(jsonPath("$.reviewCount").value(0))
                .andExpect(jsonPath("$.score").isEmpty());
        mockMvc.perform(get("/plans/" + id + "/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void pagesAreOpenToAnyone() throws Exception {
        mockMvc.perform(get("/index.html")).andExpect(status().isOk());
        mockMvc.perform(get("/app.js")).andExpect(status().isOk());
    }

    @Test
    void unknownPlanIsNotFound() throws Exception {
        // MockMvc does not forward to /error, so this sees the status the controller chose.
        mockMvc.perform(get("/plans/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }
}
