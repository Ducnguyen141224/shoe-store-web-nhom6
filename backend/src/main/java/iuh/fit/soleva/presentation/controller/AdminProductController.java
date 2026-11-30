package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.entity.Product.LifecycleStatus;
import iuh.fit.soleva.core.service.ProductService;
import iuh.fit.soleva.core.service.ProductCodeService;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/products")
@RequiredArgsConstructor
@Validated
public class AdminProductController {

    private final ProductService service;
    private final ProductCodeService codes;

    @PostMapping("/code-reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductCodeResponse reserveCode() {
        return codes.reserve();
    }

    @GetMapping
    public PageResponse<ProductResponse> list(@Valid @ModelAttribute @ParameterObject ProductSearchRequest filter) {
        return service.search(filter, true);
    }

    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable @Positive Long id) {
        return service.getById(id, true);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse create(@Valid @RequestBody ProductRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    public ProductResponse update(@PathVariable @Positive Long id, @Valid @RequestBody ProductRequest request) {
        return service.update(id, request);
    }

    @PostMapping("/{id}/publish")
    public ProductResponse publish(@PathVariable @Positive Long id, @Valid @RequestBody ProductVersionRequest request) {
        return service.publish(id, request.version());
    }

    @PatchMapping("/{id}/status")
    public ProductResponse changeStatus(@PathVariable @Positive Long id, @Valid @RequestBody ProductStatusRequest request) {
        return service.changeStatus(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable @Positive Long id, @RequestParam @PositiveOrZero long version) {
        service.delete(id, version);
    }
}
