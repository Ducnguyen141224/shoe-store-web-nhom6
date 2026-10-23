package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.ExternalIdentity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ExternalIdentityRepository extends JpaRepository<ExternalIdentity, Long> {
    Optional<ExternalIdentity> findByProviderAndSubject(String provider, String subject);
    List<ExternalIdentity> findByUserId(Long userId);
}
