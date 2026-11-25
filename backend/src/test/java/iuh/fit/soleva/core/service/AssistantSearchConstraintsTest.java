package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.entity.Product;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.assertThat;

class AssistantSearchConstraintsTest {
    @Test void latestBudgetUpdateKeepsItsOwnBoundaryRule() {
        var inclusive = AssistantSearchConstraints.parse("dưới 1 triệu, đổi sang tối đa 900k");
        assertThat(inclusive.matchesPrice(new BigDecimal("900000"))).isTrue();
        var exclusive = AssistantSearchConstraints.parse("tối đa 1 triệu, đổi sang dưới 900k");
        assertThat(exclusive.matchesPrice(new BigDecimal("900000"))).isFalse();
        var range = AssistantSearchConstraints.parse("dưới 1 triệu, đổi từ 800k đến 1tr5");
        assertThat(range.matchesPrice(new BigDecimal("1500000"))).isTrue();
    }
    @Test void lowerBudgetsRecognizeColloquialMillionAmountsAndFilterLivePrices() {
        for (String amount : java.util.List.of("1 triệu 5", "1tr5", "1,5 triệu", "1.5tr", "1 triệu 500 nghìn", "1.500.000 đồng")) {
            var filter = AssistantSearchConstraints.parse("Mình đổi ngân sách từ " + amount + " trở lên.");
            assertThat(filter.minPrice()).as(amount).isEqualByComparingTo("1500000");
            assertThat(filter.maxPrice()).isNull();
            assertThat(filter.matchesProduct(new BigDecimal("990000"), Product.Gender.UNISEX)).isFalse();
            assertThat(filter.matchesProduct(new BigDecimal("1590000"), Product.Gender.UNISEX)).isTrue();
        }
        assertThat(AssistantSearchConstraints.parse("trên 1 triệu").minPrice()).isEqualByComparingTo("1000000");
        assertThat(AssistantSearchConstraints.parse("ít nhất 1500000").minPrice()).isEqualByComparingTo("1500000");
    }

    @Test void rangesCarryCurrencyUnitsAndRejectPricesOutsideBothBounds() {
        for (String text : java.util.List.of("từ 800k đến 1 triệu 5", "800 nghìn - 1,5 triệu", "ngân sách từ 800000 đến 1500000", "từ 800000 đến 1,5 triệu")) {
            var filter = AssistantSearchConstraints.parse(text);
            assertThat(filter.minPrice()).as(text).isEqualByComparingTo("800000");
            assertThat(filter.maxPrice()).as(text).isEqualByComparingTo("1500000");
            assertThat(filter.matchesPrice(new BigDecimal("790000"))).isFalse();
            assertThat(filter.matchesPrice(new BigDecimal("990000"))).isTrue();
            assertThat(filter.matchesPrice(new BigDecimal("1590000"))).isFalse();
        }
        var sharedUnit = AssistantSearchConstraints.parse("từ 1 đến 2 triệu");
        assertThat(sharedUnit.minPrice()).isEqualByComparingTo("1000000");
        assertThat(sharedUnit.maxPrice()).isEqualByComparingTo("2000000");
    }

    @Test void latestBudgetReplacesTheWholeRangeAndOtherNumbersDoNotBecomeMoney() {
        var changed = AssistantSearchConstraints.parse("dưới 1 triệu, đổi ngân sách từ 1tr5 trở lên");
        assertThat(changed.minPrice()).isEqualByComparingTo("1500000");
        assertThat(changed.maxPrice()).isNull();
        assertThat(AssistantSearchConstraints.parse("So sánh 3 mẫu, size 39, số lượng 2").maxPrice()).isNull();
        assertThat(AssistantSearchConstraints.parse("chọn từ 1 đến 3 mẫu size 39").maxPrice()).isNull();
        assertThat(AssistantSearchConstraints.parse("mã mẫu 1.2.3").maxPrice()).isNull();
        assertThat(AssistantSearchConstraints.parse("1 triệu, không giới hạn ngân sách").maxPrice()).isNull();
        assertThat(AssistantSearchConstraints.parse("không giới hạn ngân sách, tối đa 900k").maxPrice()).isEqualByComparingTo("900000");
    }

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
    @Test void underIsStrictButAtMostIncludesBoundaryAndTrAbbreviationWorks() {
        var under = AssistantSearchConstraints.parse("Giày size 40 giá dưới 1tr");
        assertThat(under.maxPrice()).isEqualByComparingTo("1000000");
        assertThat(under.matchesProduct(new BigDecimal("1000000"), Product.Gender.UNISEX)).isFalse();
        assertThat(under.matchesProduct(new BigDecimal("999999"), Product.Gender.UNISEX)).isTrue();
        assertThat(AssistantSearchConstraints.parse("tối đa 1 triệu")
                .matchesProduct(new BigDecimal("1000000"), Product.Gender.UNISEX)).isTrue();
    }
    @Test void genericShoeRequestDoesNotBecomeSlipperFilter() {
        assertThat(AssistantSearchConstraints.parse("Tìm giày dép dưới 1tr").productType()).isNull();
        assertThat(AssistantSearchConstraints.parse("Không cần giày chạy bộ. Tìm sandal dưới 500k").productType())
                .isEqualTo("sandal");
    }
}
