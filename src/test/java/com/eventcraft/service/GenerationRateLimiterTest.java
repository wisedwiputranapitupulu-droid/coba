package com.eventcraft.service;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertThrows;

class GenerationRateLimiterTest {

    @Test
    void blocksDuplicateOperationsAndLimitsRequestsPerUser() {
        GenerationRateLimiter limiter = new GenerationRateLimiter();
        limiter.check(7, GenerationRateLimiter.Operation.RUNDOWN);

        assertThrows(GenerationRateLimitException.class,
                () -> limiter.check(7, GenerationRateLimiter.Operation.RUNDOWN));

        GenerationRateLimiter secondLimiter =
                new GenerationRateLimiter(5, Duration.ofMinutes(1), Duration.ZERO);
        secondLimiter.check(7, GenerationRateLimiter.Operation.RUNDOWN);
        secondLimiter.check(7, GenerationRateLimiter.Operation.CHECKLIST);
        secondLimiter.check(7, GenerationRateLimiter.Operation.PROMO);
        secondLimiter.check(7, GenerationRateLimiter.Operation.RUNDOWN);
        secondLimiter.check(7, GenerationRateLimiter.Operation.CHECKLIST);
        assertThrows(GenerationRateLimitException.class,
                () -> secondLimiter.check(7, GenerationRateLimiter.Operation.PROMO));
    }
}
