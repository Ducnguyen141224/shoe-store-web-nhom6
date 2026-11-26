package iuh.fit.soleva.infrastructure.security;

import iuh.fit.soleva.core.service.SocialAccountService;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import java.util.Map;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SocialOAuthHandlerTest {
    @Test
    void duplicateEmailClearsTemporaryOAuthAuthenticationFromSession() throws Exception {
        SocialAccountService accounts = mock(SocialAccountService.class);
        when(accounts.loginOrRegister("google", "google-sub", "nam@example.com", "Nam"))
                .thenThrow(new ApiException(HttpStatus.CONFLICT, "SOCIAL_LINK_REQUIRED", "link first"));
        var contexts = new HttpSessionSecurityContextRepository();
        var handler = new SocialOAuthHandler(accounts, contexts,
                new HttpSessionCsrfTokenRepository(), "http://localhost:5173",mock(iuh.fit.soleva.core.service.AccountCartService.class));
        var user = new DefaultOAuth2User(List.of(), Map.of(
                "sub", "google-sub", "name", "Nam", "email", "nam@example.com",
                "email_verified", true), "sub");
        var token = new OAuth2AuthenticationToken(user, List.of(), "google");
        var request = new MockHttpServletRequest();
        request.getSession(true);
        var response = new MockHttpServletResponse();
        try {
            handler.onAuthenticationSuccess(request, response, token);
            assertEquals("http://localhost:5173/dang-nhap?socialError=link-required",
                    response.getRedirectedUrl());
            SecurityContext stored = (SecurityContext) request.getSession().getAttribute(
                    HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY);
            assertTrue(stored == null || stored.getAuthentication() == null);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
