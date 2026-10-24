package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.*;
import iuh.fit.soleva.core.service.CategoryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/categories")
@RequiredArgsConstructor
@Validated
public class AdminCategoryController {

    private final CategoryService service;

    @GetMapping
    public PageResponse<CategoryResponse> list(
            @RequestParam(required = false) @Size(max = 200) String q,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return service.search(q, active, page, size);
    }

    @GetMapping("/{id}")
    public CategoryResponse get(@PathVariable @Positive Long id) {
        return service.getById(id, true);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryResponse create(@Valid @RequestBody CategoryRequest request) {
        return service.create(request);
    }

    @PutMapping("/{id}")
    public CategoryResponse update(@PathVariable @Positive Long id,
                                   @Valid @RequestBody CategoryRequest request) {
        return service.update(id, request);
    }

    @PatchMapping("/{id}/status")
    public CategoryResponse changeStatus(@PathVariable @Positive Long id,
                                         @Valid @RequestBody CategoryStatusRequest request) {
        return service.changeStatus(id, request.active());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable @Positive Long id) {
        service.delete(id);
    }
}
