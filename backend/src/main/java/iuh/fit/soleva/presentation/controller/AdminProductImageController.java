package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.ProductImageDtos.*;
import iuh.fit.soleva.core.service.ProductImageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController @RequestMapping("/api/v1/admin") @RequiredArgsConstructor
public class AdminProductImageController {
    private final ProductImageService service;
    @GetMapping("/products/{productId}/images")
    public ImageResult list(@PathVariable Long productId) { return service.list(productId); }
    @PostMapping(value = "/products/{productId}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ImageResult upload(@PathVariable Long productId, @RequestParam long productVersion,
            @RequestParam(required = false) Long colorId, @RequestParam(defaultValue = "") String altText,
            @RequestPart MultipartFile file) { return service.upload(productId, productVersion, colorId, altText, file); }
    @PatchMapping("/product-images/{id}")
    public ImageResult update(@PathVariable Long id, @Valid @RequestBody ImagePatch input) { return service.update(id, input); }
    @DeleteMapping("/product-images/{id}")
    public ImageResult delete(@PathVariable Long id, @RequestParam long version) { return service.delete(id, version); }
}
