package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.ContentPageDtos.*;
import iuh.fit.soleva.core.service.ContentPageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequestMapping("/api/v1/admin/pages") @RequiredArgsConstructor
public class AdminContentPageController {
    private final ContentPageService service;
    @GetMapping public List<PageView> list() { return service.list(); }
    @GetMapping("/{slug}") public PageView get(@PathVariable String slug) { return service.get(slug, true); }
    @PutMapping("/{slug}") public PageView save(@PathVariable String slug, @Valid @RequestBody PageInput input) { return service.save(slug, input); }
}
