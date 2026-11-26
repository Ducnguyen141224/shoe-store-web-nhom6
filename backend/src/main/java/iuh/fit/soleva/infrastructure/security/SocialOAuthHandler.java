package iuh.fit.soleva.infrastructure.security;

import iuh.fit.soleva.core.entity.UserAccount;
import iuh.fit.soleva.core.service.SocialAccountService;
import iuh.fit.soleva.presentation.exception.ApiException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.*;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.io.IOException;
import java.io.Serializable;

@Component
public class SocialOAuthHandler implements AuthenticationSuccessHandler, AuthenticationFailureHandler {
    private static final Logger LOG = LoggerFactory.getLogger(SocialOAuthHandler.class);
    public static final String LINK_INTENT = "SOLEVA_SOCIAL_LINK_INTENT";
    public record LinkIntent(Long userId, long securityVersion, String provider) implements Serializable { }

    private final SocialAccountService accounts;
    private final iuh.fit.soleva.core.service.AccountCartService carts;
    private final HttpSessionSecurityContextRepository contexts;
    private final HttpSessionCsrfTokenRepository csrf;
    private final String frontendUrl;

    public SocialOAuthHandler(SocialAccountService accounts,
                              HttpSessionSecurityContextRepository contexts,
                              HttpSessionCsrfTokenRepository csrf,
                              @Value("${app.frontend-url:}") String frontendUrl,
                              iuh.fit.soleva.core.service.AccountCartService carts) {
        this.accounts = accounts;
        this.carts = carts;
        this.contexts = contexts;
        this.csrf = csrf;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException, ServletException {
        LinkIntent intent = takeIntent(request);
        try {
            OAuth2AuthenticationToken oauth = (OAuth2AuthenticationToken) authentication;
            String provider = oauth.getAuthorizedClientRegistrationId();
            OAuth2User identity = oauth.getPrincipal();
            String subject = identity.getName();
            String email = identity.getAttribute("email");
            String displayName = identity.getAttribute("name");
            if (!"google".equals(provider)) {
                fail("provider");
            }
            if (subject == null || subject.isBlank() || subject.length() > 255) fail("provider");
            if (email == null || email.isBlank() || email.length() > 254 || !email.contains("@")) {
                fail("email");
            }
            if ("google".equals(provider) && !Boolean.TRUE.equals(identity.getAttribute("email_verified"))) {
                fail("email");
            }
            if (intent != null && !provider.equals(intent.provider())) fail("link");
            UserAccount user = intent == null
                    ? accounts.loginOrRegister(provider, subject, email, displayName)
                    : accounts.link(intent.userId(), intent.securityVersion(), provider, subject);
            carts.login(request.getSession(true), user.getId(), intent == null ? null : intent.userId());
            savePrincipal(request, response, user);
            csrf.saveToken(null, request, response);
            response.sendRedirect(frontendUrl + (intent == null ? "/" : "/tai-khoan?social=linked"));
        } catch (ApiException error) {
            String code = switch (error.getCode()) {
                case "SOCIAL_LINK_REQUIRED" -> "link-required";
                case "SOCIAL_ALREADY_LINKED", "SOCIAL_PROVIDER_ALREADY_LINKED" -> "link-conflict";
                case "ACCOUNT_UNAVAILABLE" -> "account-unavailable";
                default -> "failed";
            };
            redirectFailure(request, response, intent, code);
        } catch (InvalidSocialIdentity error) {
            redirectFailure(request, response, intent, error.code);
        } catch (RuntimeException error) {
            LOG.error("Social login could not be completed", error);
            redirectFailure(request, response, intent, "failed");
        }
    }

    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        org.springframework.security.core.AuthenticationException error)
            throws IOException, ServletException {
        redirectFailure(request, response, takeIntent(request), "cancelled");
    }

    private void redirectFailure(HttpServletRequest request, HttpServletResponse response,
                                 LinkIntent intent, String code) throws IOException {
        boolean restored = false;
        if (intent != null) {
            try {
                savePrincipal(request, response, accounts.activeUser(intent.userId(), intent.securityVersion()));
                restored = true;
            } catch (ApiException ignored) {
                // A locked or revoked account must not retain a session.
            }
        }
        if (!restored) {
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            SecurityContextHolder.setContext(context);
            contexts.saveContext(context, request, response);
        }
        response.sendRedirect(frontendUrl + (restored ? "/tai-khoan" : "/dang-nhap")
                + "?socialError=" + code);
    }

    private void savePrincipal(HttpServletRequest request, HttpServletResponse response, UserAccount user) {
        AccountPrincipal principal = AccountPrincipal.from(user);
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities()));
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
    }

    private static LinkIntent takeIntent(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) return null;
        Object value = session.getAttribute(LINK_INTENT);
        session.removeAttribute(LINK_INTENT);
        return value instanceof LinkIntent intent ? intent : null;
    }

    private static void fail(String code) { throw new InvalidSocialIdentity(code); }

    private static class InvalidSocialIdentity extends RuntimeException {
        private final String code;
        private InvalidSocialIdentity(String code) { this.code = code; }
    }
}
