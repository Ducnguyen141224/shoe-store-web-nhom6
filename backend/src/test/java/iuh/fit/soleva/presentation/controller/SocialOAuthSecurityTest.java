package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.repository.UserRepository;
import iuh.fit.soleva.core.service.SocialAccountService;
import iuh.fit.soleva.infrastructure.security.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SocialOAuthController.class)
@Import({SecurityConfig.class, SocialOAuthConfig.class,
        AccountSessionFilter.class, SecurityErrorWriter.class})
@TestPropertySource(properties = {
        "app.oauth.enabled=true",
        "app.oauth.public-url=http://localhost:8080",
        "app.frontend-url=http://localhost:5173",
        "app.oauth.google.client-id=test-google-id",
        "app.oauth.google.client-secret=test-google-secret" })
class SocialOAuthSecurityTest {
    @Autowired MockMvc mvc;
    @MockitoBean UserRepository users;
    @MockitoBean UserDetailsService userDetails;
    @MockitoBean SocialAccountService accounts;
    @MockitoBean SocialOAuthHandler handler;

    @Test
    void advertisesOnlyGoogleAndStartsItsAuthorization() throws Exception {
        mvc.perform(get("/api/v1/auth/social-providers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.providers[0].id").value("google"))
                .andExpect(jsonPath("$.providers[1]").doesNotExist());
        mvc.perform(get("/oauth2/authorization/google"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", containsString("accounts.google.com")));
    }
}
