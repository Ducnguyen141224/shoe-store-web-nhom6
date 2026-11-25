package iuh.fit.soleva.infrastructure;

import iuh.fit.soleva.core.service.CatalogException;
import iuh.fit.soleva.infrastructure.ai.AssistantImageAnalyzer;
import iuh.fit.soleva.infrastructure.storage.CatalogImageStorage.ValidatedImage;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.List;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AssistantImageAnalyzerTest {
    final ChatModel model = mock(ChatModel.class);
    final AssistantImageAnalyzer analyzer = new AssistantImageAnalyzer(ChatClient.builder(model).build(), "vision-model");
    final byte[] pixels = new byte[]{1, 2, 3};
    final ValidatedImage image = new ValidatedImage(pixels, "image/png", 3, 2);

    void response(String content) {
        when(model.call(any(Prompt.class))).thenReturn(new ChatResponse(List.of(new Generation(new AssistantMessage(content)))));
    }

    @Test void sendsActualImageBytesWithCorrectMimeTypeAndConfiguredVisionModel() {
        response("{\"footwear\":true,\"description\":\"Sneaker trắng đế thấp\"}");
        assertThat(analyzer.describe(image).description()).isEqualTo("Sneaker trắng đế thấp");
        var captured = ArgumentCaptor.forClass(Prompt.class);
        verify(model).call(captured.capture());
        var prompt = captured.getValue();
        assertThat(prompt.getOptions().getModel()).isEqualTo("vision-model");
        var user = (UserMessage) prompt.getInstructions().getLast();
        assertThat(user.getMedia()).hasSize(1);
        assertThat(user.getMedia().getFirst().getMimeType().toString()).isEqualTo("image/png");
        assertThat((byte[]) user.getMedia().getFirst().getData()).containsExactly(pixels);
    }

    @Test void noFootwearIsAnOrdinaryResult() {
        response("{\"footwear\":false,\"description\":\"\"}");
        assertThat(analyzer.describe(image).footwear()).isFalse();
    }

    @Test void invalidOrEmptyModelOutputBecomesActionableServiceError() {
        for (String text : List.of("not json", "null", "{}", "{\"footwear\":true,\"description\":\"\"}")) {
            response(text);
            assertThatThrownBy(() -> analyzer.describe(image)).isInstanceOfSatisfying(CatalogException.class, error -> {
                assertThat(error.getStatus()).isEqualTo(503);
                assertThat(error.getCode()).isEqualTo("IMAGE_ANALYSIS_UNAVAILABLE");
            });
        }
    }

    @Test void upstreamFailureDoesNotLeakProviderErrorOrCredentials() {
        when(model.call(any(Prompt.class))).thenThrow(new IllegalStateException("secret upstream payload"));
        assertThatThrownBy(() -> analyzer.describe(image)).hasMessageContaining("hỗ trợ ảnh")
                .hasMessageNotContaining("secret upstream payload");
    }

    @Test void parsesMarkdownFencedOrProseWrappedJsonAndTruncatesLongDescription() {
        response("Đây là kết quả:\n```json\n{\"footwear\":true,\"description\":\"Sneaker đen đế trắng\"}\n```");
        assertThat(analyzer.describe(image).description()).isEqualTo("Sneaker đen đế trắng");

        String longText = "Giày thể thao màu trắng ".repeat(50).trim();
        response("{\"footwear\":true,\"description\":\"" + longText + "\"}");
        var truncated = analyzer.describe(image);
        assertThat(truncated.footwear()).isTrue();
        assertThat(truncated.description().length()).isLessThanOrEqualTo(600);
    }

    @Test void blankVisionModelFallsBackToDefaultChatClientModel() {
        var defaultAnalyzer = new AssistantImageAnalyzer(ChatClient.builder(model).build(), "  ");
        response("{\"footwear\":true,\"description\":\"Giày chạy bộ\"}");
        assertThat(defaultAnalyzer.describe(image).description()).isEqualTo("Giày chạy bộ");
        var captured = ArgumentCaptor.forClass(Prompt.class);
        verify(model).call(captured.capture());
        assertThat(captured.getValue().getOptions()).isNull();
    }
}
