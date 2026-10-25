package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.RegistrationChallenge;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDateTime;
import java.util.Optional;

public interface RegistrationChallengeRepository extends JpaRepository<RegistrationChallenge, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RegistrationChallenge> findByNormalizedEmail(String normalizedEmail);

    @Modifying
    @Query("delete from RegistrationChallenge c where c.expiresAt < :cutoff")
    int deleteExpiredBefore(LocalDateTime cutoff);
}
