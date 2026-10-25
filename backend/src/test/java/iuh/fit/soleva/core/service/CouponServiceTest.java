package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.entity.Coupon;
import iuh.fit.soleva.core.model.BusinessException;
import iuh.fit.soleva.core.repository.*;
import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.time.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CouponServiceTest {
    private final Instant now=Instant.parse("2026-10-19T00:00:00Z");
    private final CouponRedemptionRepository redemptions=mock(CouponRedemptionRepository.class);
    private final CouponService service=new CouponService(mock(CouponRepository.class),redemptions,Clock.fixed(now,ZoneOffset.UTC));
    private Coupon coupon;
    @BeforeEach void fixture() {
        coupon=new Coupon(); coupon.id=1L; coupon.discountType="PERCENT"; coupon.discountValue=BigDecimal.TEN;
        coupon.minimumSubtotal=new BigDecimal("500000"); coupon.startsAt=now.minusSeconds(60); coupon.expiresAt=now.plusSeconds(60);
        coupon.usageLimit=10; coupon.perUserLimit=1;
    }
    @Test void capsPercentageAndNeverDiscountsMoreThanSubtotal() {
        coupon.maximumDiscount=new BigDecimal("200000");
        assertEquals(new BigDecimal("200000"),service.discount(coupon,new BigDecimal("3000000"),null));
        coupon.discountType="FIXED"; coupon.discountValue=new BigDecimal("999999"); coupon.maximumDiscount=null;
        assertEquals(new BigDecimal("500000"),service.discount(coupon,new BigDecimal("500000"),null));
    }
    @Test void roundsVndHalfUp() {
        assertEquals(new BigDecimal("50001"),service.discount(coupon,new BigDecimal("500005"),null));
    }
    @Test void startIsInclusiveAndExpiryIsExclusive() {
        coupon.startsAt=now;
        assertDoesNotThrow(() -> service.discount(coupon,new BigDecimal("500000"),null));
        coupon.expiresAt=now;
        assertEquals("COUPON_EXPIRED",assertThrows(BusinessException.class,() -> service.discount(coupon,new BigDecimal("500000"),null)).getCode());
    }
    @Test void limitsAndMinimumAreEnforced() {
        assertEquals("COUPON_MINIMUM",assertThrows(BusinessException.class,() -> service.discount(coupon,new BigDecimal("499999"),null)).getCode());
        coupon.usedCount=10;
        assertEquals("COUPON_EXHAUSTED",assertThrows(BusinessException.class,() -> service.discount(coupon,new BigDecimal("500000"),null)).getCode());
        coupon.usedCount=0; when(redemptions.countByCouponIdAndUserId(1,2)).thenReturn(1L);
        assertEquals("COUPON_USER_LIMIT",assertThrows(BusinessException.class,() -> service.discount(coupon,new BigDecimal("500000"),2L)).getCode());
    }
}
