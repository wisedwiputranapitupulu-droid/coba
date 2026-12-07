package com.eventcraft.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoginAttemptServiceTest {

    @Test
    void locksAfterFiveFailuresAndClearsAfterSuccessfulAuthentication() {
        LoginAttemptService attempts = new LoginAttemptService();
        for (int i = 0; i < 4; i++) {
            attempts.recordFailure("person@example.com");
        }
        assertFalse(attempts.isBlocked("PERSON@example.com"));

        attempts.recordFailure("person@example.com");
        assertTrue(attempts.isBlocked("person@example.com"));

        attempts.recordSuccess("person@example.com");
        assertFalse(attempts.isBlocked("person@example.com"));
    }
}
