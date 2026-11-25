package iuh.fit.soleva.core.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.web.multipart.MultipartFile;

public record AssistantImageSearchRequest(
        @NotNull(message = "Vui lòng chọn ảnh để tìm kiếm.") MultipartFile image,
        @Size(max = 2000, message = "Yêu cầu không được quá 2000 ký tự.") String message,
        @PositiveOrZero Long revision) { }
