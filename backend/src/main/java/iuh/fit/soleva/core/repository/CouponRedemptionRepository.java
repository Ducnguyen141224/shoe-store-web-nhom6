package iuh.fit.soleva.core.repository;
import iuh.fit.soleva.core.entity.CouponRedemption;
import org.springframework.data.jpa.repository.JpaRepository;
public interface CouponRedemptionRepository extends JpaRepository<CouponRedemption, Long> {
    @org.springframework.data.jpa.repository.Query(value="SELECT COUNT(*) FROM coupon_redemptions WHERE coupon_id=:couponId AND user_id=:userId AND status='USED'",nativeQuery=true)
    long countByCouponIdAndUserId(@org.springframework.data.repository.query.Param("couponId") long couponId,@org.springframework.data.repository.query.Param("userId") long userId);
}
