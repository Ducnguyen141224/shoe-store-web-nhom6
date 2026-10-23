package iuh.fit.soleva.core.repository;
import iuh.fit.soleva.core.entity.CouponRedemption;
import org.springframework.data.jpa.repository.JpaRepository;
public interface CouponRedemptionRepository extends JpaRepository<CouponRedemption, Long> {
    long countByCouponIdAndUserId(long couponId, long userId);
}
