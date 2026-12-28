package org.finnexplorer.saasreview.review;

import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.finnexplorer.saasreview.security.UserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    record ReviewCreated(UUID id) {}

    @PostMapping("/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    ReviewCreated submit(
            @AuthenticationPrincipal UserPrincipal user, @RequestBody ReviewRequest request) {
        return new ReviewCreated(reviewService.submit(user.getId(), request).getId());
    }

    @PatchMapping("/reviews/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void edit(
            @AuthenticationPrincipal UserPrincipal user,
            @PathVariable UUID id,
            @RequestBody ReviewEdit edit) {
        reviewService.edit(user.getId(), id, edit);
    }

    @ExceptionHandler
    ProblemDetail refused(ReviewRefusedException e) {
        return ProblemDetail.forStatusAndDetail(e.getStatus(), e.getMessage());
    }
}
