package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.ProductVariantDtos.*;
import iuh.fit.soleva.core.service.ProductVariantService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@Validated
public class AdminProductVariantController {
    private final ProductVariantService service;

    @GetMapping("/products/{id}/variants")
    public List<VariantView> list(@PathVariable @Positive Long id) { return service.list(id, true); }

    @GetMapping("/variants/{id}")
    public VariantView get(@PathVariable @Positive Long id) { return service.get(id, true); }

    @PostMapping({"/products/{id}/variants/batch", "/products/{id}/variants"})
    @ResponseStatus(HttpStatus.CREATED)
    public BatchResult create(@PathVariable @Positive Long id, @Valid @RequestBody VariantBatch input) {
        return service.createBatch(id, input);
    }

    @PatchMapping("/variants/{id}")
    public MutationResult update(@PathVariable @Positive Long id, @Valid @RequestBody VariantPatch input) { return service.update(id, input); }

    @DeleteMapping("/variants/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable @Positive Long id, @RequestParam @PositiveOrZero long version) { service.delete(id, version); }
}
