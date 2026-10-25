package iuh.fit.soleva.core.repository;
import iuh.fit.soleva.core.entity.NewsletterSubscription;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface NewsletterRepository extends JpaRepository<NewsletterSubscription, Long> {
    Optional<NewsletterSubscription> findByNormalizedEmail(String email);
    Optional<NewsletterSubscription> findByConfirmationHash(String hash);
    Optional<NewsletterSubscription> findByUnsubscribeHash(String hash);
}
