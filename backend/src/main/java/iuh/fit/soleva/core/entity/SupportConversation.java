package iuh.fit.soleva.core.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Entity
@Table(name = "support_conversations")
@Getter
@Setter
@NoArgsConstructor
public class SupportConversation {

    public enum SenderRole {
        CUSTOMER,
        ADMIN
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false, unique = true)
    private UserAccount customer;

    @Column(name = "last_message_preview", length = 240)
    private String lastMessagePreview;

    @Enumerated(EnumType.STRING)
    @Column(name = "last_sender_role", length = 16)
    private SenderRole lastSenderRole;

    @Column(name = "last_message_at")
    private LocalDateTime lastMessageAt;

    @Column(name = "unread_for_admin", nullable = false)
    private int unreadForAdmin;

    @Column(name = "unread_for_customer", nullable = false)
    private int unreadForCustomer;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (createdAt == null) createdAt = now;
        if (updatedAt == null) updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = LocalDateTime.now(ZoneOffset.UTC);
    }
}
