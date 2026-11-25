package iuh.fit.soleva.core.service;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class AssistantTurnPolicyTest {
    @Test void socialAndExplanatoryTurnsDoNotGetCatalogTools() {
        for (String text : new String[]{"Chào bạn!", "Xin chào Sole", "Cảm ơn nhé", "ok", "Tạm biệt",
                "Vector database là gì?", "Tại sao phải dùng embedding?", "Chính sách đổi trả thế nào?",
                "Không cần gợi ý sản phẩm"}) assertThat(AssistantTurnPolicy.allowsCatalog(text)).as(text).isFalse();
    }
    @Test void searchAndFollowUpsCanUseTools() {
        for (String text : new String[]{"Tìm giày nam dưới 1 triệu", "Gợi ý theo sở thích của tôi", "Size 42",
                "Thêm Canvas Weekend màu trắng size 42 vào giỏ", "Chào bạn, tìm giày đi học giúp tôi"})
            assertThat(AssistantTurnPolicy.allowsCatalog(text)).as(text).isTrue();
    }
    @Test void removesVisibleMarkdownStarsButPreservesPricesAndLines() {
        assertThat(AssistantTurnPolicy.plainReply("1. **Canvas Weekend** – **790.000đ**\n  * **Màu sắc:** Trắng, Kem."))
                .isEqualTo("1. Canvas Weekend – 790.000đ\n- Màu sắc: Trắng, Kem.");
    }
    @Test void recognizesPersonalRecommendationsWithoutTreatingEverySearchAsPersonal() {
        for (String text : new String[]{"Gợi ý đôi phù hợp với tôi", "Gợi ý theo sở thích của tôi",
                "Tư vấn cho tôi", "Hãy gợi ý cho tôi", "Gợi ý cho tôi một đôi giày", "Bạn có thể gợi ý đôi giày phù hợp với mình không?",
                "Dựa trên sản phẩm tôi vừa xem, gợi ý đôi phù hợp với tôi"})
            assertThat(AssistantTurnPolicy.asksPersonalRecommendation(text)).as(text).isTrue();
        for (String text : new String[]{"Chào bạn", "Tìm giày đi học", "Đặt đôi thứ hai size 40"})
            assertThat(AssistantTurnPolicy.asksPersonalRecommendation(text)).as(text).isFalse();
    }
    @Test void onlyConcreteShoppingInformationCountsAsKnownNeeds() {
        for (String text : new String[]{"Đi học", "Dưới 900k", "Size 40", "Giày nữ màu trắng", "Tôi thích giày thoáng khí"})
            assertThat(AssistantTurnPolicy.hasShoppingNeeds(text)).as(text).isTrue();
        for (String text : new String[]{"Gợi ý đôi phù hợp với tôi", "Xin chào", "Cảm ơn", "Cho tôi gợi ý nhé"})
            assertThat(AssistantTurnPolicy.hasShoppingNeeds(text)).as(text).isFalse();
    }
    @Test void whyARecommendationWasMadeDoesNotSearchAgainUnlessRequested() {
        for (String text : new String[]{"tại sao lại gợi ý như vậy", "Vì sao bạn đề xuất đôi này?",
                "Giải thích lý do gợi ý những đôi trên"})
            assertThat(AssistantTurnPolicy.allowsCatalog(text)).as(text).isFalse();
        for (String text : new String[]{"Tại sao gợi ý vậy? Tìm đôi khác dưới 1 triệu", "Giải thích rồi gợi ý thêm đôi khác", "Vì sao gợi ý này, thêm đôi thứ hai vào giỏ"})
            assertThat(AssistantTurnPolicy.allowsCatalog(text)).as(text).isTrue();
    }
}
