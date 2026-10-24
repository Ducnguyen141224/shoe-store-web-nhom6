package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.ProductVariantDtos.VariantView;
import iuh.fit.soleva.core.service.ProductVariantService;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@Validated
public class ProductVariantController {
    private final ProductVariantService service;

    @GetMapping("/api/v1/products/{id}/variants")
    public List<VariantView> list(@PathVariable @Positive Long id) { return service.list(id, false); }

    @GetMapping("/api/v1/variants/{id}")
    public VariantView get(@PathVariable @Positive Long id) { return service.get(id, false); }
}
