package iuh.fit.soleva.infrastructure.security;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SocialOAuthConfigTest {
    @Test
    void configuresOnlyGoogleRedirect() {
        var repository = new SocialOAuthConfig().clientRegistrationRepository(
                "http://localhost:8080", "http://localhost:5173",
                "google-id", "google-secret");
        var google = repository.findByRegistrationId("google");
        assertNotNull(google);
        assertEquals("http://localhost:8080/login/oauth2/code/{registrationId}", google.getRedirectUri());
        assertTrue(google.getScopes().contains("email"));
        assertNull(repository.findByRegistrationId("facebook"));
    }
}
