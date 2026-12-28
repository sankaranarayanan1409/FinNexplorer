package org.finnexplorer.saasreview.admin;

import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.finnexplorer.saasreview.security.UserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class HeldReviewController {

    private final HeldReviewService heldReviews;

    record HeldReview(UUID id, String plan, int rating, String comment, String reason) {}

    record Decision(boolean publish) {}

    @GetMapping("/admin/held-reviews")
    List<HeldReview> list(@AuthenticationPrincipal UserPrincipal user) {
        return heldReviews.list(user.getId());
    }

    @PostMapping("/admin/held-reviews/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void decide(
            @AuthenticationPrincipal UserPrincipal user,
            @PathVariable UUID id,
            @RequestBody Decision decision) {
        heldReviews.decide(user.getId(), id, decision.publish());
    }
}
