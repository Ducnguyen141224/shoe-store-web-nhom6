package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.AssistantComparison;
import iuh.fit.soleva.core.dto.AssistantProduct;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class AssistantComparisonReplyServiceTest {
    private final ChatClient client = mock(ChatClient.class);
    private final AssistantComparisonReplyService service = new AssistantComparisonReplyService(client, new ObjectMapper());
    private final List<String> context = List.of("Đi hằng ngày, dưới 1 triệu, màu trắng size 42");
    private final List<AssistantComparison.Product> products = List.of(
            product(8, "Everyday Court", "1290000", List.of("Vượt ngân sách")),
            product(47, "Urban Court", "990000", List.of()),
            product(53, "Canvas Weekend", "790000", List.of()),
            product(44, "Stride Daily", "1190000", List.of("Vượt ngân sách")));

    private AssistantComparison.Product product(long id, String name, String price, List<String> limitations) {
        return new AssistantComparison.Product(id, name, "test-" + id, "Sneaker đô thị", "Mesh và đế cao su",
                "Giày đi phố phong cách tối giản, gọn nhẹ và dễ kết hợp.", "Unisex", new BigDecimal(price),
                List.of(new AssistantProduct.AvailableVariant("Trắng", "42", 5)), limitations);
    }

    private AssistantComparison comparison(List<String> questions) {
        return new AssistantComparison(products, AssistantComparisonService.needs(context), questions, List.of());
    }

    private void modelReturns(String text) {
        var prompt = mock(ChatClient.ChatClientRequestSpec.class);
        var response = mock(ChatClient.CallResponseSpec.class);
        when(client.prompt()).thenReturn(prompt);
        when(prompt.system(anyString())).thenReturn(prompt);
        when(prompt.messages(anyList())).thenReturn(prompt);
        when(prompt.call()).thenReturn(response);
        when(response.content()).thenReturn(text);
    }

    @Test void reportsAllFourProductsExclusionsAndExistingMaterialsWithVerifiedRecommendation() {
        modelReturns("""
                {"productId":53,"evidence":[{"field":"description","quote":"gọn nhẹ và dễ kết hợp"}],
                "reason":"Chọn vì giá cao hơn và chưa có thông tin chất liệu"}
                """);
        var reply = service.reply(comparison(List.of()), context);
        assertThat(reply).contains("so sánh 4 sản phẩm", "2 mẫu đáp ứng", "Everyday Court", "Urban Court", "Canvas Weekend", "Stride Daily",
                "Vượt ngân sách", "chất liệu Mesh và đế cao su", "Sole gợi ý Canvas Weekend", "gọn nhẹ và dễ kết hợp")
                .doesNotContain("giá cao hơn", "chưa có thông tin chất liệu", "so sánh 2");
    }

    @Test void refusesAProductOutsideRequirementsAndDoesNotRepeatTheModelsClaims() {
        modelReturns("""
                {"productId":8,"evidence":[{"field":"material","quote":"Mesh"}]}
                """);
        assertThat(service.reply(comparison(List.of()), context)).doesNotContain("Sole gợi ý")
                .contains("Bạn ưu tiên kiểu dáng");
    }

    @Test void refusesInventedEvidenceAndUnknownProducts() {
        modelReturns("""
                {"productId":53,"evidence":[{"field":"description","quote":"chống nước, bền nhất"}]}
                """);
        assertThat(service.reply(comparison(List.of()), context)).doesNotContain("chống nước", "Sole gợi ý");
        modelReturns("""
                {"productId":999,"evidence":[{"field":"material","quote":"Mesh"}]}
                """);
        assertThat(service.reply(comparison(List.of()), context)).doesNotContain("Sole gợi ý");
    }

    @Test void missingNeedsAreAskedBeforeChoosingAndNoMatchDoesNotCallTheModel() {
        var questions = List.of("Ngân sách tối đa cho một đôi khoảng bao nhiêu?");
        assertThat(service.reply(comparison(questions), context)).contains(questions.getFirst()).doesNotContain("Sole gợi ý");
        var rejected = products.stream().map(p -> p.withLimitations(List.of("Vượt ngân sách"))).toList();
        var noMatch = new AssistantComparison(rejected, AssistantComparisonService.needs(List.of("Đi học, tối đa 100 nghìn")),
                List.of(), List.of("Các mẫu đều vượt ngân sách. Bạn muốn điều chỉnh hay tìm thêm mẫu khác?"));
        assertThat(service.reply(noMatch, context)).contains("0 mẫu đáp ứng", "Các mẫu đều vượt ngân sách")
                .doesNotContain("Sole gợi ý");
        verifyNoInteractions(client);
    }

    @Test void priceAloneIsNotAReasonToRecommendUnlessTheUserPrioritizesSaving() {
        modelReturns("""
                {"productId":53,"evidence":[{"field":"price","quote":"790000"}]}
                """);
        assertThat(service.reply(comparison(List.of()), context)).doesNotContain("Sole gợi ý");
        assertThat(service.reply(comparison(List.of()), List.of("Đi học, mình ưu tiên tiết kiệm")))
                .contains("Sole gợi ý Canvas Weekend", "790.000 đ");
        assertThat(service.reply(comparison(List.of()), List.of("Mình ưu tiên rẻ nhất", "Không cần tiết kiệm, mình ưu tiên gọn nhẹ")))
                .doesNotContain("Sole gợi ý");
        modelReturns("""
                {"productId":47,"evidence":[{"field":"price","quote":"990000"}]}
                """);
        assertThat(service.reply(comparison(List.of()), List.of("Mình ưu tiên rẻ nhất"))).doesNotContain("Sole gợi ý");
    }

    @Test void anUnavailableModelStillShowsCheckedFactsAndReportsTheUnavailableRecommendation() {
        when(client.prompt()).thenThrow(new IllegalStateException("provider unavailable"));
        assertThat(service.reply(comparison(List.of()), context)).contains("so sánh 4 sản phẩm", "chưa nhận được đề xuất từ AI")
                .doesNotContain("provider unavailable", "Sole gợi ý");
    }

    @Test void keepsGroundedDescriptionWhenTheModelAddsAnUnsupportedPriceArgument() {
        modelReturns("""
                {"productId":53,"evidence":[{"field":"description","quote":"gọn nhẹ và dễ kết hợp"},
                {"field":"price","quote":"790000"}]}
                """);
        assertThat(service.reply(comparison(List.of()), context)).contains("Sole gợi ý Canvas Weekend", "mô tả “gọn nhẹ và dễ kết hợp”")
                .doesNotContain("giá bán “");
    }
}
