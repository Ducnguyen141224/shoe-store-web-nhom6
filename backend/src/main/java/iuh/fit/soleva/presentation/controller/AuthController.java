package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.StoreDtos.*;
import iuh.fit.soleva.core.service.AccountService;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController @RequestMapping("/api/v1")
public class AuthController {
    private final AccountService accounts;
    public AuthController(AccountService accounts) { this.accounts=accounts; }
    @GetMapping("/health") public Map<String,String> health() { return Map.of("status","UP"); }
    @GetMapping("/auth/csrf") public Map<String,String> csrf(CsrfToken token) {
        return Map.of("token",token.getToken(),"headerName",token.getHeaderName(),"parameterName",token.getParameterName());
    }
    @PostMapping("/auth/register") @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) { return accounts.register(request); }
    @GetMapping("/auth/me") public UserResponse me(@AuthenticationPrincipal AccountPrincipal user) { return accounts.me(user.id()); }
}
