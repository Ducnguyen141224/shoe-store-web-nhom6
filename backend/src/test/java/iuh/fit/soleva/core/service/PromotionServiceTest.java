package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.PromotionDtos.Request;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class PromotionServiceTest {
    final PromotionRepository repository = mock(PromotionRepository.class);
    final ProductRepository products = mock(ProductRepository.class);
    final Instant now = Instant.parse("2026-11-25T00:00:00Z");
    final PromotionService service = new PromotionService(repository, products, Clock.fixed(now, ZoneOffset.UTC));

    @Test void choosesBestDiscountWithoutStackingOrChangingBasePrice() {
        var percentage = new Promotion(); percentage.discountType = "PERCENT"; percentage.discountValue = new BigDecimal("15");
        var fixed = new Promotion(); fixed.discountType = "FIXED"; fixed.discountValue = new BigDecimal("200000");
        when(repository.applicable(7, now)).thenReturn(List.of(percentage, fixed));
        var base = new BigDecimal("1000000");
        assertThat(service.price(7, base)).isEqualByComparingTo("800000");
        assertThat(base).isEqualByComparingTo("1000000");
        when(repository.applicable(7, now)).thenReturn(List.of());
        assertThat(service.price(7, base)).isEqualByComparingTo(base);
    }

    @Test void roundsVndAndProtectsPriceAfterBasePriceIsLowered() {
        var promotion = new Promotion(); promotion.discountType = "PERCENT"; promotion.discountValue = new BigDecimal("15");
        when(repository.applicable(7, now)).thenReturn(List.of(promotion));
        assertThat(service.price(7, new BigDecimal("1010"))).isEqualByComparingTo("858");
        promotion.discountType = "FIXED"; promotion.discountValue = new BigDecimal("2000");
        assertThat(service.price(7, new BigDecimal("1000"))).isEqualByComparingTo("1");
    }

    Request request(String type, String value, Instant end, long version) {
        return new Request("Cuối tuần", type, new BigDecimal(value), now, end, true, Set.of(7L), version);
    }

    @Test void rejectsInvalidDatesPercentAndMissingProducts() {
        assertThatThrownBy(() -> service.save(null, request("PERCENT", "10", now, 0))).hasMessageContaining("kết thúc");
        assertThatThrownBy(() -> service.save(null, request("PERCENT", "100", now.plusSeconds(60), 0))).hasMessageContaining("1 đến 99");
        when(products.findAllById(Set.of(7L))).thenReturn(List.of());
        assertThatThrownBy(() -> service.save(null, request("PERCENT", "10", now.plusSeconds(60), 0))).hasMessageContaining("không còn tồn tại");
        verify(repository, never()).saveAndFlush(any());
    }

    @Test void validatesFixedDiscountAndVersionBeforeSaving() {
        var product = new Product(); product.setPrice(new BigDecimal("500000"));
        when(products.findAllById(Set.of(7L))).thenReturn(List.of(product));
        assertThatThrownBy(() -> service.save(null, request("FIXED", "500000", now.plusSeconds(60), 0))).hasMessageContaining("nhỏ hơn giá bán");
        var promotion = new Promotion(); promotion.id = 1L; promotion.version = 2;
        when(repository.findForUpdate(1L)).thenReturn(Optional.of(promotion));
        assertThatThrownBy(() -> service.save(1L, request("PERCENT", "10", now.plusSeconds(60), 1))).hasMessageContaining("đã thay đổi");
        assertThatThrownBy(() -> service.delete(1L, 1)).hasMessageContaining("đã thay đổi");
        verify(repository, never()).delete(any());
        service.delete(1L, 2);
        verify(repository).delete(promotion);
    }
}
