package com.splitter.jobs;

import com.splitter.common.NotFoundException;
import com.splitter.common.UnauthorizedException;
import com.splitter.jobs.DailyJobService.JobResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * The endpoint the daily scheduler calls. It is not behind a user login; instead it needs a shared secret in
 * the X-Job-Token header. With no token configured (or a short, guessable one) it behaves as if it does not
 * exist, so an unconfigured server never exposes it.
 */
@RestController
@RequestMapping("/api/v1/internal/jobs")
public class JobController {

    static final int MIN_TOKEN_LENGTH = 24;

    private final DailyJobService jobs;
    private final String token;

    public JobController(DailyJobService jobs, @Value("${app.jobs.token:}") String token) {
        this.jobs = jobs;
        this.token = token == null ? "" : token.trim();
    }

    @PostMapping("/daily")
    public JobResult daily(@RequestHeader(value = "X-Job-Token", required = false) String supplied) {
        if (token.length() < MIN_TOKEN_LENGTH) {
            throw new NotFoundException("Not found");
        }
        // Constant-time comparison, so response timing can't be used to guess the token a character at a time.
        boolean ok = supplied != null && MessageDigest.isEqual(
                token.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8));
        if (!ok) {
            throw new UnauthorizedException("Invalid job token");
        }
        return jobs.run();
    }
}
