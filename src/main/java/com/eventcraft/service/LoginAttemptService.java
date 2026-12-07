package com.eventcraft.service;

import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class LoginAttemptService {

    private static final int MAX_FAILURES = 5;
    private static final Duration LOCK_DURATION = Duration.ofMinutes(15);
    private final ConcurrentMap<String, Attempt> attempts = new ConcurrentHashMap<>();

    public boolean isBlocked(String username) {
        String key = normalize(username);
        Attempt attempt = attempts.get(key);
        if (attempt == null || attempt.lockedUntil() == null) return false;
        if (Instant.now().isBefore(attempt.lockedUntil())) return true;
        attempts.remove(key, attempt);
        return false;
    }

    public void recordFailure(String username) {
        String key = normalize(username);
        Instant now = Instant.now();
        attempts.compute(key, (ignored, current) -> {
            int failures = current == null || (current.lockedUntil() != null
                    && !now.isBefore(current.lockedUntil())) ? 1 : current.failures() + 1;
            Instant lockedUntil = failures >= MAX_FAILURES ? now.plus(LOCK_DURATION) : null;
            return new Attempt(failures, lockedUntil);
        });
    }

    public void recordSuccess(String username) {
        attempts.remove(normalize(username));
    }

    private String normalize(String username) {
        return username == null ? "" : username.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private record Attempt(int failures, Instant lockedUntil) {}
}
