package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.entity.Product;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.assertThat;

class AssistantSearchConstraintsTest {
    @Test void readsVietnameseConstraintsAndChecksVariantTogether() {
        var filter = AssistantSearchConstraints.parse("Giày nam màu đen dưới 1,5 triệu size 42");
        assertThat(filter.maxPrice()).isEqualByComparingTo("1500000");
        assertThat(filter.matchesProduct(new BigDecimal("1200000"), Product.Gender.UNISEX)).isTrue();
        assertThat(filter.matchesProduct(new BigDecimal("1600000"), Product.Gender.MALE)).isFalse();
        assertThat(filter.matchesProduct(new BigDecimal("1200000"), Product.Gender.FEMALE)).isFalse();
        assertThat(filter.matchesVariant("Đen", "42")).isTrue();
        assertThat(filter.matchesVariant("Đen", "41")).isFalse();
        assertThat(filter.matchesVariant("Trắng", "42")).isFalse();
    }
    @Test void latestExplicitChoiceOverridesEarlierHistory() {
        var filter = AssistantSearchConstraints.parse("dưới 2 triệu size 40 màu trắng nam\nđổi sang nữ màu đen size 42 dưới 900k");
        assertThat(filter.maxPrice()).isEqualByComparingTo("900000");
        assertThat(filter.size()).isEqualTo("42");
        assertThat(filter.gender()).isEqualTo(Product.Gender.FEMALE);
        assertThat(filter.color()).isEqualTo("den");
    }
    @Test void readsGroupedVndAndDoesNotInventConstraints() {
        assertThat(AssistantSearchConstraints.parse("dưới 1.000.000 đồng").maxPrice()).isEqualByComparingTo("1000000");
        var filter = AssistantSearchConstraints.parse("giày đi học thoáng nhẹ");
        assertThat(filter.maxPrice()).isNull();
        assertThat(filter.matchesVariant("Xanh", "39")).isTrue();
    }
}
