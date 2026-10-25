package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.core.dto.ContentPageDtos.PageView;
import iuh.fit.soleva.core.service.ContentPageService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/pages") @RequiredArgsConstructor
public class ContentPageController {
    private final ContentPageService service;
    @GetMapping("/{slug}")
    public PageView get(@PathVariable String slug) { return service.get(slug, false); }
}
