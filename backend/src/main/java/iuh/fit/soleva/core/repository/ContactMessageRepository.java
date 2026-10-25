package iuh.fit.soleva.core.repository;
import iuh.fit.soleva.core.entity.ContactMessage;
import org.springframework.data.jpa.repository.JpaRepository;
public interface ContactMessageRepository extends JpaRepository<ContactMessage, Long> { }
