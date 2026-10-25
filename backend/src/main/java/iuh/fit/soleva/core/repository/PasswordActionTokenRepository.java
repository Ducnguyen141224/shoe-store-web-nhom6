package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.PasswordActionToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import java.util.Optional;
import java.util.List;

public interface PasswordActionTokenRepository extends JpaRepository<PasswordActionToken, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<PasswordActionToken> findByTokenHashAndPurpose(String tokenHash, String purpose);
    List<PasswordActionToken> findByUserIdAndPurposeAndUsedAtIsNull(Long userId, String purpose);
}
