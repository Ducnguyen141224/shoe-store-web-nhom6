package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.StoreDtos.*;
import iuh.fit.soleva.core.entity.Coupon;
import iuh.fit.soleva.core.model.BusinessException;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.infrastructure.mapper.StoreMapper;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.time.*;
import java.util.*;

@Service @Transactional(readOnly = true)
public class CouponService {
    private final CouponRepository coupons;
    private final CouponRedemptionRepository redemptions;
    private final Clock clock;
    public CouponService(CouponRepository coupons, CouponRedemptionRepository redemptions, Clock clock) {
        this.coupons=coupons; this.redemptions=redemptions; this.clock=clock;
    }
    public static String normalize(String code) { return code.trim().toUpperCase(Locale.ROOT); }
    public Coupon find(String code) {
        return coupons.findByCode(normalize(code)).orElseThrow(() -> new BusinessException(422, "COUPON_NOT_FOUND", "Mã khuyến mãi không tồn tại"));
    }
    public BigDecimal discount(Coupon c, BigDecimal subtotal, Long userId) {
        Instant now=clock.instant();
        if (!c.active || (c.startsAt != null && now.isBefore(c.startsAt)) || (c.expiresAt != null && !now.isBefore(c.expiresAt)))
            throw new BusinessException(422, "COUPON_EXPIRED", "Mã chưa có hiệu lực hoặc đã hết hạn");
        if(c.usageLimit != null && c.usedCount >= c.usageLimit) throw new BusinessException(422, "COUPON_EXHAUSTED", "Mã đã hết lượt sử dụng");
        if(subtotal.compareTo(c.minimumSubtotal)<0) throw new BusinessException(422, "COUPON_MINIMUM", "Giỏ chưa đạt giá trị tối thiểu");
        if(userId != null && c.perUserLimit != null && redemptions.countByCouponIdAndUserId(c.id, userId)>=c.perUserLimit)
            throw new BusinessException(422, "COUPON_USER_LIMIT", "Bạn đã dùng hết lượt của mã này");
        BigDecimal amount="PERCENT".equals(c.discountType)
                ? subtotal.multiply(c.discountValue).divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP) : c.discountValue;
        if(c.maximumDiscount != null) amount=amount.min(c.maximumDiscount);
        return amount.min(subtotal).max(BigDecimal.ZERO);
    }
    public List<CouponResponse> list(int page) {
        return coupons.findAll(PageRequest.of(Math.max(page,0),50,Sort.by("id"))).stream().map(StoreMapper::coupon).toList();
    }
    @Transactional
    public CouponResponse save(Long id, CouponRequest r) {
        if ((r.startsAt() != null && r.expiresAt() != null && !r.expiresAt().isAfter(r.startsAt()))
                || ("PERCENT".equals(r.discountType()) && r.discountValue().compareTo(BigDecimal.valueOf(100)) > 0))
            throw new BusinessException(400,"INVALID_COUPON","Thời hạn hoặc mức phần trăm không hợp lệ");
        Coupon c=id==null ? new Coupon() : coupons.findById(id).orElseThrow(() -> new BusinessException(404,"COUPON_NOT_FOUND","Không tìm thấy mã"));
        CatalogService.checkVersion(c.version,r.expectedVersion());
        if(id != null && !c.code.equals(normalize(r.code()))) throw new BusinessException(409,"COUPON_CODE_IMMUTABLE","Không đổi mã đã tạo; hãy tạo mã mới");
        if(r.usageLimit() != null && r.usageLimit() < c.usedCount) throw new BusinessException(400,"INVALID_USAGE_LIMIT","Hạn mức phải lớn hơn hoặc bằng lượt đã dùng");
        c.code=normalize(r.code()); c.discountType=r.discountType(); c.discountValue=r.discountValue();
        c.maximumDiscount=r.maximumDiscount(); c.minimumSubtotal=r.minimumSubtotal(); c.startsAt=r.startsAt(); c.expiresAt=r.expiresAt();
        c.usageLimit=r.usageLimit(); c.perUserLimit=r.perUserLimit(); c.active=r.active();
        return StoreMapper.coupon(coupons.saveAndFlush(c));
    }
}
