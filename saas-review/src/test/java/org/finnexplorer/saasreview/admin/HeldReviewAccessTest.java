package org.finnexplorer.saasreview.admin;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import org.finnexplorer.saasreview.security.UserPrincipal;
import org.finnexplorer.saasreview.user.User;
import org.finnexplorer.saasreview.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class HeldReviewAccessTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository users;

    @Test
    void onlyAnAdminSeesHeldReviews() throws Exception {
        User account = new User();
        account.setEmail("admin-test@example.com");
        account.setPhone("9000000002");
        account.setPasswordHash("not-used");
        account.setCreatedAt(LocalDateTime.now());
        UserPrincipal principal = UserPrincipal.from(users.save(account));

        mockMvc.perform(get("/admin/held-reviews").with(user(principal)))
                .andExpect(status().isForbidden());

        account.setAdmin(true);

        mockMvc.perform(get("/admin/held-reviews").with(user(principal)))
                .andExpect(status().isOk());
    }
}
