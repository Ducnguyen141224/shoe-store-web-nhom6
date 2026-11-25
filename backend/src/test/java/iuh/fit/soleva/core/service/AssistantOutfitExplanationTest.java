package iuh.fit.soleva.core.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import iuh.fit.soleva.core.dto.AssistantComparison;
import iuh.fit.soleva.core.dto.AssistantProduct;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AssistantOutfitExplanationTest {
    private final ObjectMapper json = new ObjectMapper();

    private AssistantComparison.Product product(String description, String material) {
        return new AssistantComparison.Product(1L, "Urban Court", "urban-court", "Sneaker đô thị", material,
                description, "Unisex", new BigDecimal("990000"), List.of(new AssistantProduct.AvailableVariant("Trắng", "39", 3)), List.of());
    }

    private JsonNode evidence(String field, String quote) {
        return json.valueToTree(List.of(java.util.Map.of("field", field, "quote", quote)));
    }

    @Test void explainsBothTheActualColorRelationshipAndAnIndividualCatalogDetail() {
        var fact = product("Sneaker cổ thấp với đường nét gọn gàng, dễ phối trang phục. Vệ sinh bằng khăn mềm.", "Mesh và cao su");
        var result = AssistantOutfitExplanation.create(fact, "giày", "Trắng", "NEUTRAL", "Áo sơ mi đen",
                evidence("description", "đường nét gọn gàng"));
        assertThat(result.reason()).contains("tạo điểm sáng", "Áo sơ mi đen", "Urban Court", "Sneaker cổ thấp với đường nét gọn gàng, dễ phối trang phục")
                .doesNotContain("Vệ sinh", "êm chân", "chống nước");
        assertThat(result.evidence()).containsExactly("Sneaker cổ thấp với đường nét gọn gàng, dễ phối trang phục");
    }

    @Test void categoryOnlyModelAnswersStillGetTheProductsOwnDescriptionAndAConcreteColorExplanation() {
        var result = AssistantOutfitExplanation.create(product("Phom cổ thấp cổ điển dành cho lịch trình hằng ngày.", "Vải"),
                "giày", "Đen", "OCCASION", "Áo sơ mi đen", evidence("category", "Sneaker đô thị"));
        assertThat(result.reason()).contains("lặp lại sắc màu", "Áo sơ mi đen", "Phom cổ thấp cổ điển")
                .doesNotContain("thuộc danh mục Sneaker đô thị kết hợp");
        assertThat(result.evidence()).contains("Phom cổ thấp cổ điển dành cho lịch trình hằng ngày", "Sneaker đô thị");
    }

    @Test void materialAndCategoryFallbacksDoNotInventMissingDesignDetails() {
        var material = AssistantOutfitExplanation.create(product(null, "Canvas và đế cao su"), "giày", "Trắng", "NEUTRAL",
                "Quần jean xanh", evidence("material", "Canvas và đế cao su"));
        assertThat(material.reason()).contains("Chất liệu", "Canvas và đế cao su").doesNotContain("cổ thấp");
        var category = AssistantOutfitExplanation.create(product(null, null), "mẫu", "Trắng", "OCCASION",
                "Quần jean xanh", evidence("category", "Sneaker đô thị"));
        assertThat(category.reason()).contains("chủ yếu dựa vào cách phối màu").doesNotContain("cổ thấp", "êm", "chống nước");
    }

    @Test void quotedFragmentsCannotDropCatalogNegationsAndSentencePunctuationIsAccepted() {
        var fact = product("Không chống nước. Phom cổ thấp gọn gàng.", "Vải");
        var negative = AssistantOutfitExplanation.create(fact, "giày", "Đen", "TONAL", "Áo đen", evidence("description", "chống nước"));
        assertThat(negative.reason()).contains("“Không chống nước”");
        var wholeSentence = AssistantOutfitExplanation.create(fact, "giày", "Đen", "TONAL", "Áo đen", evidence("description", "Phom cổ thấp gọn gàng."));
        assertThat(wholeSentence.reason()).contains("“Phom cổ thấp gọn gàng”");
    }

    @Test void unsupportedClaimsAndContradictoryStylingAreRejected() {
        var fact = product("Giày cổ thấp gọn gàng", "Vải");
        assertThat(AssistantOutfitExplanation.create(fact, "giày", "Trắng", "NEUTRAL", "Áo đen", evidence("description", "Chống nước tuyệt đối"))).isNull();
        var valid = evidence("description", fact.description());
        assertThat(AssistantOutfitExplanation.create(fact, "giày", "Đỏ", "NEUTRAL", "Áo trắng", valid)).isNull();
        assertThat(AssistantOutfitExplanation.create(fact, "giày", "Trắng", "TONAL", "Áo đen", valid)).isNull();
        assertThat(AssistantOutfitExplanation.create(fact, "giày", "Đen", "CONTRAST", "Áo đen", valid)).isNull();
        assertThat(AssistantOutfitExplanation.create(fact, "giày", "Trắng", "UNKNOWN", "Áo đen", valid)).isNull();
    }
}
