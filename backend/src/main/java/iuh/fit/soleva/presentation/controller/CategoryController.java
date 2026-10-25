package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.CategoryResponse;
import iuh.fit.soleva.core.dto.PageResponse;
import iuh.fit.soleva.core.service.CategoryService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
@Validated
public class CategoryController {

    private final CategoryService service;

    @GetMapping
    public PageResponse<CategoryResponse> list(
            @RequestParam(required = false) @Size(max = 200) String q,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return service.search(q, true, page, size);
    }

    @GetMapping("/{id}")
    public CategoryResponse get(@PathVariable @Positive Long id) {
        return service.getById(id, false);
    }
}
