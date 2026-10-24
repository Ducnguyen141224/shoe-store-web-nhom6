package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.dto.ReviewDtos.*;
import iuh.fit.soleva.core.service.ProductReviewService;
import iuh.fit.soleva.infrastructure.security.CustomerIdentityResolver;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/products/{productId}/reviews") @RequiredArgsConstructor
public class ProductReviewController {
    private final ProductReviewService service;
    private final CustomerIdentityResolver identity;
    @GetMapping
    public PageResponse<ReviewView> list(@PathVariable Long productId, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) { return service.list(productId, page, size); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public ReviewView create(@PathVariable Long productId, @Valid @RequestBody ReviewInput input, Authentication authentication) {
        return service.create(productId, identity.requireCustomerId(authentication), input);
    }
}
