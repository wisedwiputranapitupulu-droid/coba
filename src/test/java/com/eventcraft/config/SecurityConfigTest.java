package com.eventcraft.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SecurityConfigTest {

    @Test
    void productionRejectsMissingOrWeakRememberMeKey() {
        assertThrows(IllegalStateException.class, () -> SecurityConfig.validateRememberMeKey("", true));
        assertThrows(IllegalStateException.class,
                () -> SecurityConfig.validateRememberMeKey("development-only-change-this-key", true));
        assertThrows(IllegalStateException.class,
                () -> SecurityConfig.validateRememberMeKey("short", true));
    }

    @Test
    void developmentMayUseLocalKeyAndProductionAcceptsStrongKey() {
        assertDoesNotThrow(() -> SecurityConfig.validateRememberMeKey(
                "development-only-change-this-key", false));
        assertDoesNotThrow(() -> SecurityConfig.validateRememberMeKey(
                "a-generated-secret-with-more-than-thirty-two-characters", true));
    }
}
