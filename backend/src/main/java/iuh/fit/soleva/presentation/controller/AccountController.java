package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.AuthDtos.*;
import iuh.fit.soleva.core.service.AccountService;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/me")
public class AccountController {
    private final AccountService accounts;

    public AccountController(AccountService accounts) { this.accounts = accounts; }

    @GetMapping
    public UserView me(@AuthenticationPrincipal AccountPrincipal principal) {
        return accounts.me(principal.id());
    }

    @PatchMapping
    public UserView update(@AuthenticationPrincipal AccountPrincipal principal,
                           @Valid @RequestBody ProfileUpdateRequest request) {
        return accounts.updateProfile(principal.id(), request);
    }

    @PostMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void password(@AuthenticationPrincipal AccountPrincipal principal,
                         @Valid @RequestBody PasswordChangeRequest request,
                         HttpServletRequest httpRequest) {
        accounts.changePassword(principal.id(), request);
        HttpSession session = httpRequest.getSession(false);
        if (session != null) session.invalidate();
    }

    @PostMapping("/email-change")
    public MessageResponse emailChange(@AuthenticationPrincipal AccountPrincipal principal,
                                       @Valid @RequestBody EmailChangeRequest request) {
        accounts.beginEmailChange(principal.id(), request.newEmail());
        return new MessageResponse("Hãy kiểm tra email mới để xác nhận.");
    }

    @PostMapping("/email-change/confirm")
    public MessageResponse confirmEmail(@AuthenticationPrincipal AccountPrincipal principal,
                                        @Valid @RequestBody TokenRequest request,
                                        HttpServletRequest httpRequest) {
        accounts.confirmEmailChange(principal.id(), request.token());
        HttpSession session = httpRequest.getSession(false);
        if (session != null) session.invalidate();
        return new MessageResponse("Email đã được cập nhật.");
    }
}
