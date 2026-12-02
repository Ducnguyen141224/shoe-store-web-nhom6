package iuh.fit.soleva.core.repository;

import iuh.fit.soleva.core.entity.SupportConversation.SenderRole;
import iuh.fit.soleva.core.entity.SupportMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface SupportMessageRepository extends JpaRepository<SupportMessage, Long> {

    @EntityGraph(attributePaths = "sender")
    @Query("select m from SupportMessage m where m.conversation.id = :conversationId order by m.id desc")
    List<SupportMessage> findLatestByConversationId(@Param("conversationId") Long conversationId, Pageable pageable);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update SupportMessage m
            set m.readAt = :readAt
            where m.conversation.id = :conversationId
              and m.senderRole = :senderRole
              and m.readAt is null
            """)
    int markRoleMessagesRead(
            @Param("conversationId") Long conversationId,
            @Param("senderRole") SenderRole senderRole,
            @Param("readAt") LocalDateTime readAt);
}
