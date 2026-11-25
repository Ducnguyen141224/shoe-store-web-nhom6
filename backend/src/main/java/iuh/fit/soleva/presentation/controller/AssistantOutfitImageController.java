package iuh.fit.soleva.presentation.controller;

import iuh.fit.soleva.infrastructure.security.UserIdPrincipal;
import iuh.fit.soleva.infrastructure.storage.AssistantOutfitImageStorage;
import iuh.fit.soleva.infrastructure.storage.CatalogImageStorage;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/assistant/outfit-images")
public class AssistantOutfitImageController {
    private final AssistantOutfitImageStorage images;
    public AssistantOutfitImageController(AssistantOutfitImageStorage images) { this.images = images; }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CatalogImageStorage.Stored upload(@AuthenticationPrincipal UserIdPrincipal user, @RequestPart("file") MultipartFile file) {
        return images.store(user.getUserId(), file);
    }

    @GetMapping("/{key}")
    public ResponseEntity<byte[]> image(@AuthenticationPrincipal UserIdPrincipal user, @PathVariable String key) {
        var image = images.read(user.getUserId(), key);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.parseMediaType(image.contentType())).body(image.bytes());
    }
}
