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
}
