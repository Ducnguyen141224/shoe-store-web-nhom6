package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.*;

public final class ContentPageDtos {
    private ContentPageDtos() {}
    public record PageInput(@PositiveOrZero Long version, @NotBlank @Size(max = 200) String title,
                            @NotBlank @Size(max = 20000) String body, @NotNull Boolean published) {}
    public record PageView(Long id, long version, String slug, String title, String body, boolean published) {}
}
