package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.SupportConversation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SupportConversationRepository extends JpaRepository<SupportConversation, Long> {

    @EntityGraph(attributePaths = "customer")
    Optional<SupportConversation> findByCustomerId(Long customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from SupportConversation c join fetch c.customer where c.customer.id = :customerId")
    Optional<SupportConversation> lockByCustomerId(@Param("customerId") Long customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from SupportConversation c join fetch c.customer where c.id = :id")
    Optional<SupportConversation> lockById(@Param("id") Long id);

    @EntityGraph(attributePaths = "customer")
    @Query("""
            select c from SupportConversation c
            where c.lastMessageAt is not null
              and (:unreadOnly = false or c.unreadForAdmin > 0)
              and (
                :query is null
                or lower(c.customer.fullName) like lower(concat('%', :query, '%'))
                or lower(c.customer.email) like lower(concat('%', :query, '%'))
                or (c.customer.phone is not null and c.customer.phone like concat('%', :query, '%'))
                or (c.lastMessagePreview is not null and lower(c.lastMessagePreview) like lower(concat('%', :query, '%')))
              )
            order by c.lastMessageAt desc, c.id desc
            """)
    List<SupportConversation> searchForAdmin(@Param("query") String query, @Param("unreadOnly") boolean unreadOnly);

    @Query("select coalesce(sum(c.unreadForAdmin), 0) from SupportConversation c")
    long sumUnreadForAdmin();

    @Query("select count(c) from SupportConversation c where c.unreadForAdmin > 0")
    long countUnreadConversationsForAdmin();
}
