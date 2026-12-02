package iuh.fit.soleva.core.dto;

import iuh.fit.soleva.core.entity.SupportConversation.SenderRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class SupportChatDtos {

    private SupportChatDtos() {}

    public record SendCustomerMessageRequest(
            @NotBlank(message = "Vui lòng nhập nội dung tin nhắn.")
            @Size(max = 2000, message = "Tin nhắn tối đa 2000 ký tự.")
            String content,
            Long productId) {}

    public record SendAdminMessageRequest(
            @NotBlank(message = "Vui lòng nhập nội dung phản hồi.")
            @Size(max = 2000, message = "Tin nhắn tối đa 2000 ký tự.")
            String content) {}

    public record ProductAttachmentView(
            Long id,
            String name,
            String slug,
            BigDecimal price,
            String imageUrl) {}

    public record MessageView(
            Long id,
            Long conversationId,
            Long senderId,
            String senderName,
            SenderRole senderRole,
            String content,
            ProductAttachmentView product,
            Instant createdAt,
            Instant readAt) {}

    public record ConversationSummaryView(
            Long id,
            Long customerId,
            String customerName,
            String customerEmail,
            String customerPhone,
            String lastMessagePreview,
            SenderRole lastSenderRole,
            Instant lastMessageAt,
            int unreadForAdmin,
            int unreadForCustomer) {}

    public record CustomerThreadView(
            Long conversationId,
            int unreadCount,
            List<MessageView> messages) {}

    public record AdminConversationDetailView(
            ConversationSummaryView conversation,
            List<MessageView> messages) {}

    public record CustomerUnreadCountView(int unreadCount) {}

    public record AdminUnreadCountView(long unreadCount, long unreadConversations) {}

    public record ChatStreamEvent(
            String type,
            Long conversationId,
            ConversationSummaryView conversation,
            MessageView message) {}
}
