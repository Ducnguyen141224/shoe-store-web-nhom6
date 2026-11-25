package iuh.fit.soleva.core.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public record AssistantChatRequest(
        @NotBlank(message = "Vui lòng nhập câu hỏi.")
        @Size(
                max = 2000,
                message = "Câu hỏi không được quá 2000 ký tự."
        )
        String message,
        @Size(
                max = 20,
                message = "Chỉ gửi tối đa 20 tin nhắn gần nhất."
        )
        List<@NotNull @Valid HistoryMessage> history,
        @jakarta.validation.constraints.PositiveOrZero Long revision,
        @Pattern(regexp = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(png|jpg|webp)", message = "Ảnh outfit không hợp lệ.") String outfitImageId
) {
    // Compatibility only: client history is validated but never used as trusted memory.
    public AssistantChatRequest(String message, List<HistoryMessage> history) { this(message, history, null); }
    public AssistantChatRequest(String message, List<HistoryMessage> history, Long revision) { this(message, history, revision, null); }
    public record HistoryMessage(
            @NotBlank(message = "vai trò tin nhắn không được để trống")
            @Pattern(
                    regexp = "user|assistant",
                    message = "Vai trò chỉ được là user hoặc assitant."
            )
            String role,
            @NotBlank(message = "Nội dung tin nhắn không được để trống.")
            @Size(
                    max = 4000,
                    message = "Nội dung tin nhắn không được vượt quá 4000 ký tự."
            )
            String content
    ){

    }
}
