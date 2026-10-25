package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.ProductDetailDtos.*;
import iuh.fit.soleva.core.service.ProductDetailService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1") @RequiredArgsConstructor
public class ProductDetailController {
    private final ProductDetailService service;
    @GetMapping("/products/{id}/detail")
    public Detail get(@PathVariable Long id, @RequestParam(required = false) Long colorId,
            @RequestParam(required = false) Long sizeId) { return service.detail(id, colorId, sizeId); }
    @GetMapping("/products/slug/{slug}/detail")
    public Detail bySlug(@PathVariable String slug, @RequestParam(required = false) Long colorId,
            @RequestParam(required = false) Long sizeId) { return service.detailBySlug(slug, colorId, sizeId); }
    @GetMapping("/variants/{id}/quote")
    public VariantQuote quote(@PathVariable Long id, @RequestParam(defaultValue = "1") int quantity) { return service.quote(id, quantity); }
}
