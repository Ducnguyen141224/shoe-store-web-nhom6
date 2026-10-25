package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.service.SocialAccountService;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import iuh.fit.soleva.infrastructure.security.SocialOAuthHandler;
import iuh.fit.soleva.presentation.exception.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class SocialOAuthController {
    public record ProviderView(String id, String name, String authorizationUrl) { }
    public record ProvidersView(List<ProviderView> providers) { }
    public record LinksView(List<String> providers) { }
    public record AuthorizationView(String authorizationUrl) { }

    private final ObjectProvider<ClientRegistrationRepository> registrations;
    private final SocialAccountService accounts;
    private final String publicUrl;

    public SocialOAuthController(ObjectProvider<ClientRegistrationRepository> registrations,
                                 SocialAccountService accounts,
                                 @Value("${app.oauth.public-url:}") String publicUrl) {
        this.registrations = registrations;
        this.accounts = accounts;
        this.publicUrl = publicUrl.replaceAll("/+$", "");
    }

    @GetMapping("/auth/social-providers")
    public ProvidersView providers() {
        return new ProvidersView(List.of("google").stream()
                .filter(this::available)
                .map(provider -> new ProviderView(provider, "Google", authorizationUrl(provider)))
                .toList());
    }

    @GetMapping("/me/social-links")
    public LinksView links(@AuthenticationPrincipal AccountPrincipal principal) {
        return new LinksView(accounts.linkedProviders(principal.id()));
    }

    @PostMapping("/me/social-links/{provider}")
    public AuthorizationView link(@PathVariable String provider,
                                  @AuthenticationPrincipal AccountPrincipal principal,
                                  HttpServletRequest request) {
        if (!available(provider)) throw providerUnavailable();
        if (accounts.linkedProviders(principal.id()).contains(provider)) {
            throw new ApiException(HttpStatus.CONFLICT, "SOCIAL_PROVIDER_ALREADY_LINKED",
                    "Tài khoản đã liên kết với nhà cung cấp này.");
        }
        request.getSession(true).setAttribute(SocialOAuthHandler.LINK_INTENT,
                new SocialOAuthHandler.LinkIntent(principal.id(), principal.securityVersion(), provider));
        return new AuthorizationView(authorizationUrl(provider));
    }

    private boolean available(String provider) {
        ClientRegistrationRepository repository = registrations.getIfAvailable();
        return "google".equals(provider) &&
                repository != null && repository.findByRegistrationId(provider) != null;
    }

    private String authorizationUrl(String provider) {
        return publicUrl + "/oauth2/authorization/" + provider;
    }

    private static ApiException providerUnavailable() {
        return new ApiException(HttpStatus.NOT_FOUND, "SOCIAL_PROVIDER_UNAVAILABLE",
                "Nhà cung cấp đăng nhập này chưa được cấu hình.");
    }
}
