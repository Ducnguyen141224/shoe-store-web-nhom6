package iuh.fit.soleva.infrastructure.security;

import iuh.fit.soleva.core.service.AccountService;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AuthenticationRateLimiter {
    private static final Duration LOGIN_WINDOW = Duration.ofMinutes(15);
    private static final Duration RESET_WINDOW = Duration.ofHours(1);
    private final ConcurrentHashMap<String, Attempt> loginFailures = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Attempt> resetRequests = new ConcurrentHashMap<>();

    private record Attempt(int count, Instant expiresAt) { }

    public void checkLogin(String email) {
        check(loginFailures, email, 5);
    }

    public void failedLogin(String email) {
        increment(loginFailures, email, LOGIN_WINDOW);
    }

    public void successfulLogin(String email) {
        loginFailures.remove(AccountService.normalizeEmail(email));
    }

    public void checkReset(String email) {
        check(resetRequests, email, 3);
    }

    public void requestedReset(String email) {
        increment(resetRequests, email, RESET_WINDOW);
    }

    private static void check(ConcurrentHashMap<String, Attempt> attempts, String email, int limit) {
        Attempt current = attempts.get(AccountService.normalizeEmail(email));
        if (current != null && current.expiresAt().isAfter(Instant.now()) && current.count() >= limit) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED",
                    "Bạn đã thử quá nhiều lần. Vui lòng thử lại sau.");
        }
    }

    private static void increment(ConcurrentHashMap<String, Attempt> attempts, String email,
                                  Duration window) {
        attempts.compute(AccountService.normalizeEmail(email), (key, current) -> {
            Instant now = Instant.now();
            return current == null || !current.expiresAt().isAfter(now)
                    ? new Attempt(1, now.plus(window))
                    : new Attempt(current.count() + 1, current.expiresAt());
        });
    }

    @Scheduled(fixedDelay = 3_600_000)
    public void discardExpired() {
        Instant now = Instant.now();
        loginFailures.values().removeIf(attempt -> !attempt.expiresAt().isAfter(now));
        resetRequests.values().removeIf(attempt -> !attempt.expiresAt().isAfter(now));
    }
}
