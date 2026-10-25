package iuh.fit.soleva.infrastructure.security;

import iuh.fit.soleva.presentation.exception.ApiException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuthenticationRateLimiterTest {
    @Test
    void failedLoginLimitUsesNormalizedEmailAndSuccessClearsIt() {
        AuthenticationRateLimiter limiter = new AuthenticationRateLimiter();
        for (int i = 0; i < 5; i++) limiter.failedLogin("Nam@Example.com");
        assertEquals("RATE_LIMITED", assertThrows(ApiException.class,
                () -> limiter.checkLogin("nam@example.COM")).getCode());
        limiter.successfulLogin("nam@example.com");
        assertDoesNotThrow(() -> limiter.checkLogin("NAM@example.com"));
    }

    @Test
    void resetLimitIsThreeRequestsPerEmail() {
        AuthenticationRateLimiter limiter = new AuthenticationRateLimiter();
        for (int i = 0; i < 3; i++) limiter.requestedReset("nam@example.com");
        assertEquals("RATE_LIMITED", assertThrows(ApiException.class,
                () -> limiter.checkReset("NAM@example.com")).getCode());
    }
}
