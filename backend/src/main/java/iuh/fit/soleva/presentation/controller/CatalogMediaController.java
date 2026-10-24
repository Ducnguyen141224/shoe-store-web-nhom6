package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.infrastructure.storage.CatalogImageStorage;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.concurrent.TimeUnit;

@RestController @RequestMapping("/api/v1/media") @RequiredArgsConstructor
public class CatalogMediaController {
    private final CatalogImageStorage storage;
    @GetMapping("/{key}")
    public ResponseEntity<byte[]> get(@PathVariable String key) {
        var media = storage.read(key);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(media.contentType()))
                .cacheControl(CacheControl.maxAge(365, TimeUnit.DAYS).cachePublic().immutable())
                .header("X-Content-Type-Options", "nosniff").body(media.bytes());
    }
}
