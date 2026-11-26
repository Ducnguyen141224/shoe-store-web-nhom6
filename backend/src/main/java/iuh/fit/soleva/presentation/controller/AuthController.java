package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.AuthDtos.*;
import iuh.fit.soleva.core.service.AccountService;
import iuh.fit.soleva.core.service.RegistrationOtpService;
import iuh.fit.soleva.core.service.WishlistService;
import iuh.fit.soleva.core.service.CartSessionService;
import iuh.fit.soleva.infrastructure.security.AccountPrincipal;
import iuh.fit.soleva.infrastructure.security.AuthenticationRateLimiter;
import iuh.fit.soleva.presentation.exception.ApiException;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.authentication.*;
import org.springframework.security.core.*;
import org.springframework.security.core.context.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AccountService accounts;
    private final RegistrationOtpService registrations;
    private final AuthenticationManager authenticationManager;
    private final HttpSessionSecurityContextRepository contextRepository;
    private final HttpSessionCsrfTokenRepository csrfRepository;
    private final AuthenticationRateLimiter rateLimiter;
    private final WishlistService wishlist;
    private final CartSessionService carts;
    private final iuh.fit.soleva.core.service.AccountCartService accountCarts;

    public AuthController(AccountService accounts, RegistrationOtpService registrations,
                          AuthenticationManager authenticationManager,
                          HttpSessionSecurityContextRepository contextRepository,
                          HttpSessionCsrfTokenRepository csrfRepository,
                          AuthenticationRateLimiter rateLimiter, WishlistService wishlist, CartSessionService carts,
                          iuh.fit.soleva.core.service.AccountCartService accountCarts) {
        this.accounts = accounts;
        this.registrations = registrations;
        this.authenticationManager = authenticationManager;
        this.contextRepository = contextRepository;
        this.csrfRepository = csrfRepository;
        this.rateLimiter = rateLimiter;
        this.wishlist = wishlist;
        this.carts = carts;
        this.accountCarts = accountCarts;
    }

    public record CsrfView(String headerName, String token) { }

    @GetMapping("/csrf")
    public CsrfView csrf(CsrfToken csrfToken) {
        return new CsrfView(csrfToken.getHeaderName(), csrfToken.getToken());
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public MessageResponse register(@Valid @RequestBody RegisterRequest request) {
        registrations.begin(request);
        return new MessageResponse("Mã xác thực đã được gửi đến email của bạn.");
    }

    @PostMapping("/register/verify")
    public ResponseEntity<UserView> verifyRegistration(@Valid @RequestBody RegistrationCodeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                registrations.verify(request.email(), request.code()));
    }

    @PostMapping("/register/resend")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public MessageResponse resendRegistration(@Valid @RequestBody RegistrationResendRequest request) {
        registrations.resend(request.email());
        return new MessageResponse("Mã xác thực mới đã được gửi đến email của bạn.");
    }

    @PostMapping("/login")
    public UserView login(@Valid @RequestBody LoginRequest request,
                          HttpServletRequest httpRequest, HttpServletResponse httpResponse) {
        rateLimiter.checkLogin(request.email());
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.email(), request.password()));
            HttpSession session = httpRequest.getSession(true);
            httpRequest.changeSessionId();
            var previous = SecurityContextHolder.getContext().getAuthentication();
            Long previousUserId = previous != null && previous.getPrincipal() instanceof AccountPrincipal p ? p.id() : null;
            accountCarts.login(session, ((AccountPrincipal) authentication.getPrincipal()).id(), previousUserId);
            wishlist.merge(((AccountPrincipal) authentication.getPrincipal()).id(), carts.guestWishlist(session));
            carts.clearGuestWishlist(session);
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
            contextRepository.saveContext(context, httpRequest, httpResponse);
            csrfRepository.saveToken(null, httpRequest, httpResponse);
            rateLimiter.successfulLogin(request.email());
            return accounts.me(((AccountPrincipal) authentication.getPrincipal()).id());
        } catch (AuthenticationException error) {
            rateLimiter.failedLogin(request.email());
            throw new ApiException(HttpStatus.UNAUTHORIZED, "BAD_CREDENTIALS",
                    "Email hoặc mật khẩu không đúng, hoặc tài khoản đã bị khóa.");
        }
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request) {
        SecurityContextHolder.clearContext();
        HttpSession session = request.getSession(false);
        if (session != null) session.invalidate();
    }

    @GetMapping("/me")
    public UserView me(@AuthenticationPrincipal AccountPrincipal principal) {
        return accounts.me(principal.id());
    }

    @PostMapping("/forgot-password")
    public MessageResponse forgot(@Valid @RequestBody ForgotPasswordRequest request) {
        rateLimiter.checkReset(request.email());
        accounts.forgotPassword(request.email());
        rateLimiter.requestedReset(request.email());
        return new MessageResponse("Nếu email tồn tại, hướng dẫn khôi phục sẽ được gửi.");
    }

    @PostMapping("/reset-password")
    public MessageResponse reset(@Valid @RequestBody ResetPasswordRequest request) {
        accounts.resetPassword(request);
        return new MessageResponse("Mật khẩu đã được đặt lại.");
    }

    @PostMapping("/accept-invitation")
    public MessageResponse accept(@Valid @RequestBody ResetPasswordRequest request) {
        accounts.acceptInvitation(request);
        return new MessageResponse("Tài khoản đã được kích hoạt.");
    }
}
