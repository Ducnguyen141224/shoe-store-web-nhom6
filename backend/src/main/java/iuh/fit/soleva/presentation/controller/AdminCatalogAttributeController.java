package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.CatalogAttributeDtos.*;
import iuh.fit.soleva.core.service.CatalogAttributeService;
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
public class AdminCatalogAttributeController {
    private final CatalogAttributeService service;

    @GetMapping("/catalog/attributes") public Attributes attributes() { return service.attributes(true); }
    @GetMapping("/colors") public List<ColorView> colors() { return service.attributes(true).colors(); }
    @GetMapping("/sizes") public List<SizeView> sizes() { return service.attributes(true).sizes(); }

    @PostMapping("/colors") @ResponseStatus(HttpStatus.CREATED)
    public ColorView createColor(@Valid @RequestBody ColorInput input) { return service.saveColor(null, input); }

    @PutMapping("/colors/{id}")
    public ColorView updateColor(@PathVariable @Positive Long id, @Valid @RequestBody ColorInput input) { return service.saveColor(id, input); }

    @DeleteMapping("/colors/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteColor(@PathVariable @Positive Long id, @RequestParam @PositiveOrZero long version) { service.deleteColor(id, version); }

    @PostMapping("/sizes") @ResponseStatus(HttpStatus.CREATED)
    public SizeView createSize(@Valid @RequestBody SizeInput input) { return service.saveSize(null, input); }

    @PutMapping("/sizes/{id}")
    public SizeView updateSize(@PathVariable @Positive Long id, @Valid @RequestBody SizeInput input) { return service.saveSize(id, input); }

    @DeleteMapping("/sizes/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSize(@PathVariable @Positive Long id, @RequestParam @PositiveOrZero long version) { service.deleteSize(id, version); }
}
