package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.*;
import java.util.List;

public final class ProductImageDtos {
    private ProductImageDtos() {}
    public record ImageView(Long id, long version, Long colorId, String url, String contentType,
                            long byteSize, int width, int height, String altText, int position, boolean primaryImage,String mediaKind,Byte spriteIndex) {}
    public record ImagePatch(@NotNull @PositiveOrZero Long version,
                             @NotNull @Size(max = 200) String altText,
                             @Min(0) @Max(100000) int position, @NotNull Boolean primaryImage) {}
    public record ImageResult(Long productId, long productVersion, List<ImageView> images) {}
}
