package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AssistantComparison;
import iuh.fit.soleva.core.dto.AssistantOutfit.StylingPreference;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AssistantOutfitStylingTest {
    @Test void readsExplicitChoicesAndShortAnswersWithoutTreatingClothingDescriptionsAsPreferences() {
        for (String text : List.of("thanh lịch", "Mình thích gọn gàng, thanh lịch", "ưu tiên tối giản nhé", "Mình muốn phong cách thanh lịch"))
            assertThat(AssistantOutfitStyling.choice(text).preference()).as(text).isEqualTo(StylingPreference.ELEGANT);
        for (String text : List.of("thể thao", "mình chọn năng động", "đổi từ thanh lịch sang thể thao"))
            assertThat(AssistantOutfitStyling.choice(text).preference()).as(text).isEqualTo(StylingPreference.SPORTY);
        assertThat(AssistantOutfitStyling.choice("Áo thun thể thao, quần jean đen").stated()).isFalse();
        assertThat(AssistantOutfitStyling.choice("Đi chơi dưới 1 triệu size 39").stated()).isFalse();
        assertThat(AssistantOutfitStyling.choice("phong cách nào cũng được").preference()).isEqualTo(StylingPreference.ANY);
    }

    @Test void ambiguousAndNegatedChoicesAskAgainInsteadOfGuessingTheOpposite() {
        for (String text : List.of("thanh lịch hay thể thao", "mình thích thanh lịch hoặc thể thao", "không thích thể thao")) {
            var choice = AssistantOutfitStyling.choice(text);
            assertThat(choice.stated()).as(text).isTrue();
            assertThat(choice.preference()).isNull();
        }
        assertThat(AssistantOutfitStyling.choice("không thích thể thao, chọn thanh lịch").preference()).isEqualTo(StylingPreference.ELEGANT);
    }

    @Test void catalogStyleNeedsAnExplicitDesignTraitRatherThanNameCategoryGripOrMaterials() {
        var clean = product("Sneaker cổ thấp, đường nét gọn gàng.");
        var sporty = product("Phom trail thành thị với độ bám tốt.");
        assertThat(AssistantOutfitStyling.match(clean, StylingPreference.ELEGANT).trait()).isEqualTo("cổ thấp");
        assertThat(AssistantOutfitStyling.match(clean, StylingPreference.SPORTY)).isNull();
        assertThat(AssistantOutfitStyling.match(sporty, StylingPreference.SPORTY).trait()).isEqualTo("Phom trail");
        assertThat(AssistantOutfitStyling.match(sporty, StylingPreference.ELEGANT)).isNull();
        assertThat(AssistantOutfitStyling.match(product("Đế bám đa hướng, chất liệu da và mesh."), StylingPreference.ELEGANT)).isNull();
        assertThat(AssistantOutfitStyling.match(product("Đế bám đa hướng, chất liệu da và mesh."), StylingPreference.SPORTY)).isNull();
        assertThat(AssistantOutfitStyling.match(product("Không có thiết kế thể thao."), StylingPreference.SPORTY)).isNull();
        assertThat(AssistantOutfitStyling.match(product("Không tối giản. Phom trail thành thị."), StylingPreference.ELEGANT)).isNull();
    }

    @Test void handlesDecomposedUnicodeNfdDescriptionsSafely() {
        String nfdClean = Normalizer.normalize("Sneaker cổ thấp, lịch sự.", Normalizer.Form.NFD);
        String nfdEndVowel = Normalizer.normalize("Thiết kế lịch sự.", Normalizer.Form.NFD);
        assertThat(AssistantOutfitStyling.match(product(nfdClean), StylingPreference.ELEGANT).trait())
                .isEqualTo(Normalizer.normalize("cổ thấp", Normalizer.Form.NFD));
        assertThat(AssistantOutfitStyling.match(product(nfdEndVowel), StylingPreference.ELEGANT).trait())
                .isEqualTo(Normalizer.normalize("lịch sự", Normalizer.Form.NFD));
    }

    private AssistantComparison.Product product(String description) {
        return new AssistantComparison.Product(1L, "Trail Elegant Sport", "test", "Giày thể thao", "Da, cao su",
                description, "Unisex", new BigDecimal("990000"), List.of(), List.of());
    }
}
