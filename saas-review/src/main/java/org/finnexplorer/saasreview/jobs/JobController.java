package org.finnexplorer.saasreview.jobs;

import lombok.RequiredArgsConstructor;
import org.finnexplorer.saasreview.summary.SummaryWorker;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequiredArgsConstructor
public class JobController {

    private static final int CHANGES_FOR_AN_EARLY_REWRITE = 5;

    private final JobAuth auth;
    private final SummaryWorker summaries;

    /** Every 2 minutes. */
    @PostMapping("/jobs/outbox")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void outbox(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String token) {
        run(token, CHANGES_FOR_AN_EARLY_REWRITE);
    }

    /** Once a day: any plan with a change. */
    @PostMapping("/jobs/daily-summaries")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void daily(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String token) {
        run(token, 1);
    }

    private void run(String token, int minChanges) {
        if (!auth.allows(token)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        summaries.run(minChanges);
    }
}
