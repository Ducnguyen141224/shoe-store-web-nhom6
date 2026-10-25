package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.StoreDtos.*;
import iuh.fit.soleva.core.service.CatalogService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequestMapping("/api/v1")
public class CatalogController {
    private final CatalogService catalog;
    public CatalogController(CatalogService catalog) { this.catalog=catalog; }
    @GetMapping("/products") public List<ProductResponse> list(@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) { return catalog.list(page,size); }
    @GetMapping("/products/{id}") public ProductResponse get(@PathVariable long id) { return catalog.get(id); }
    @GetMapping("/products/slug/{slug}") public ProductResponse slug(@PathVariable String slug) { return catalog.bySlug(slug); }
    @PostMapping("/admin/products") public ProductResponse create(@Valid @RequestBody ProductRequest request) { return catalog.saveProduct(null,request); }
    @PutMapping("/admin/products/{id}") public ProductResponse update(@PathVariable long id,@Valid @RequestBody ProductRequest request) { return catalog.saveProduct(id,request); }
    @PostMapping("/admin/variants") public VariantResponse createVariant(@Valid @RequestBody VariantRequest request) { return catalog.saveVariant(null,request); }
    @PutMapping("/admin/variants/{id}") public VariantResponse updateVariant(@PathVariable long id,@Valid @RequestBody VariantRequest request) { return catalog.saveVariant(id,request); }
}
