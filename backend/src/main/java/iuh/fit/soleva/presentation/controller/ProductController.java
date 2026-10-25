package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.PageResponse;
import iuh.fit.soleva.core.dto.ProductResponse;
import iuh.fit.soleva.core.dto.ProductSearchRequest;
import iuh.fit.soleva.core.service.ProductService;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
@Validated
public class ProductController {

    private final ProductService service;

    @GetMapping
    public PageResponse<ProductResponse> list(@Valid @ModelAttribute @ParameterObject ProductSearchRequest filter) {
        return service.search(filter, false);
    }

    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable @Positive Long id) {
        return service.getById(id, false);
    }

    @GetMapping("/slug/{slug}")
    public ProductResponse getBySlug(@PathVariable String slug) {
        return service.getBySlug(slug);
    }
}
