package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.CatalogAttributeDtos.Attributes;
import iuh.fit.soleva.core.service.CatalogAttributeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class CatalogAttributeController {
    private final CatalogAttributeService service;

    @GetMapping("/api/v1/catalog/attributes")
    public Attributes attributes() { return service.attributes(false); }
}
