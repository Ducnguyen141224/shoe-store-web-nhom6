package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.SupportChatDtos.*;
import iuh.fit.soleva.core.entity.Product;
import iuh.fit.soleva.core.entity.ProductImage;
import iuh.fit.soleva.core.entity.SupportConversation;
import iuh.fit.soleva.core.entity.SupportConversation.SenderRole;
import iuh.fit.soleva.core.entity.SupportMessage;
import iuh.fit.soleva.core.entity.UserAccount;
import iuh.fit.soleva.core.repository.ProductImageRepository;
import iuh.fit.soleva.core.repository.ProductRepository;
import iuh.fit.soleva.core.repository.SupportConversationRepository;
import iuh.fit.soleva.core.repository.SupportMessageRepository;
import iuh.fit.soleva.core.repository.UserRepository;
import iuh.fit.soleva.presentation.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SupportChatService {

    private static final int DEFAULT_MESSAGE_LIMIT = 100;
    private static final int MAX_MESSAGE_LIMIT = 200;
    private static final int PREVIEW_MAX_LENGTH = 180;
    static final Duration AUTO_REPLY_COOLDOWN = Duration.ofHours(12);
    static final String AUTO_REPLY_CONTENT =
            "Cảm ơn bạn đã nhắn tin cho SOLEVA! Shop đã nhận được tin nhắn và sẽ phản hồi bạn sớm nhất. Nếu cần hỗ trợ gấp, bạn vui lòng gọi hotline 0949 276 795 ạ.";

    private final SupportConversationRepository conversations;
    private final SupportMessageRepository messages;
    private final UserRepository users;
    private final ProductRepository products;
    private final ProductImageRepository productImages;
    private final PromotionService promotions;
    private final SupportChatSseHub sseHub;

    @Transactional(readOnly = true)
    public CustomerThreadView getCustomerThread(Long customerId, int limit) {
        int safeLimit = clampLimit(limit);
        return conversations.findByCustomerId(customerId)
                .map(conv -> new CustomerThreadView(
                        conv.getId(),
                        conv.getUnreadForCustomer(),
                        loadMessagesChronological(conv.getId(), safeLimit)))
                .orElseGet(() -> new CustomerThreadView(null, 0, List.of()));
    }

    @Transactional(readOnly = true)
    public CustomerUnreadCountView getCustomerUnreadCount(Long customerId) {
        int count = conversations.findByCustomerId(customerId)
                .map(SupportConversation::getUnreadForCustomer)
                .orElse(0);
        return new CustomerUnreadCountView(count);
    }

    @Transactional
    public MessageView sendCustomerMessage(Long customerId, SendCustomerMessageRequest request) {
        String content = normalizeContent(request.content());
        UserAccount customer = users.lockById(customerId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy tài khoản."));

        SupportConversation conversation = conversations.lockByCustomerId(customerId)
                .orElseGet(() -> createConversation(customer));

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime previousMessageAt = conversation.getLastMessageAt();
        boolean shouldAutoReply = previousMessageAt == null
                || previousMessageAt.isBefore(now.minus(AUTO_REPLY_COOLDOWN));

        if (conversation.getUnreadForCustomer() > 0) {
            messages.markRoleMessagesRead(conversation.getId(), SenderRole.ADMIN, now);
            conversation.setUnreadForCustomer(0);
        }

        SupportMessage message = new SupportMessage();
        message.setConversation(conversation);
        message.setSender(customer);
        message.setSenderRole(SenderRole.CUSTOMER);
        message.setContent(content);
        message.setCreatedAt(now);
        attachProductSnapshot(message, request.productId());
        SupportMessage saved = messages.saveAndFlush(message);

        MessageView autoReplyView = null;
        if (shouldAutoReply) {
            UserAccount shopResponder = users.findFirstByRole_CodeAndStatusOrderByIdAsc("ADMIN", "ACTIVE").orElse(null);
            if (shopResponder != null) {
                LocalDateTime autoReplyTime = now.plusNanos(1_000_000L);
                SupportMessage autoReply = new SupportMessage();
                autoReply.setConversation(conversation);
                autoReply.setSender(shopResponder);
                autoReply.setSenderRole(SenderRole.ADMIN);
                autoReply.setContent(AUTO_REPLY_CONTENT);
                autoReply.setCreatedAt(autoReplyTime);
                autoReply.setReadAt(autoReplyTime);
                SupportMessage savedAutoReply = messages.saveAndFlush(autoReply);
                autoReplyView = toMessageView(savedAutoReply, shopResponder.getFullName());
            }
        }

        conversation.setLastMessagePreview(buildPreview(content, saved.getProductName()));
        conversation.setLastSenderRole(SenderRole.CUSTOMER);
        conversation.setLastMessageAt(now);
        conversation.setUnreadForAdmin(conversation.getUnreadForAdmin() + 1);
        conversations.saveAndFlush(conversation);

        ConversationSummaryView summary = toSummary(conversation);
        MessageView messageView = toMessageView(saved, customer.getFullName());
        publishAfterCommit(customerId, new ChatStreamEvent("message", conversation.getId(), summary, messageView));
        if (autoReplyView != null) {
            publishAfterCommit(customerId, new ChatStreamEvent("message", conversation.getId(), summary, autoReplyView));
        }
        return messageView;
    }

    @Transactional
    public ConversationSummaryView markCustomerRead(Long customerId) {
        SupportConversation conversation = conversations.lockByCustomerId(customerId).orElse(null);
        if (conversation == null) {
            return null;
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        int updated = messages.markRoleMessagesRead(conversation.getId(), SenderRole.ADMIN, now);
        boolean hadUnread = conversation.getUnreadForCustomer() > 0;
        if (hadUnread) {
            conversation.setUnreadForCustomer(0);
            conversations.saveAndFlush(conversation);
        }
        ConversationSummaryView summary = toSummary(conversation);
        if (hadUnread || updated > 0) {
            publishAfterCommit(customerId, new ChatStreamEvent("read", conversation.getId(), summary, null));
        }
        return summary;
    }

    @Transactional(readOnly = true)
    public List<ConversationSummaryView> listAdminConversations(String query, boolean unreadOnly) {
        String normalized = query == null || query.isBlank() ? null : query.trim();
        return conversations.searchForAdmin(normalized, unreadOnly).stream()
                .map(this::toSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public AdminUnreadCountView getAdminUnreadCount() {
        return new AdminUnreadCountView(
                conversations.sumUnreadForAdmin(),
                conversations.countUnreadConversationsForAdmin());
    }

    @Transactional(readOnly = true)
    public AdminConversationDetailView getAdminConversation(Long conversationId, int limit) {
        int safeLimit = clampLimit(limit);
        SupportConversation conversation = conversations.findById(conversationId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CONVERSATION_NOT_FOUND", "Không tìm thấy cuộc hội thoại."));
        return new AdminConversationDetailView(
                toSummary(conversation),
                loadMessagesChronological(conversation.getId(), safeLimit));
    }

    @Transactional
    public MessageView sendAdminMessage(Long adminId, Long conversationId, SendAdminMessageRequest request) {
        String content = normalizeContent(request.content());
        UserAccount admin = users.findById(adminId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "Không tìm thấy tài khoản quản trị."));
        SupportConversation conversation = conversations.lockById(conversationId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CONVERSATION_NOT_FOUND", "Không tìm thấy cuộc hội thoại."));

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (conversation.getUnreadForAdmin() > 0) {
            messages.markRoleMessagesRead(conversation.getId(), SenderRole.CUSTOMER, now);
            conversation.setUnreadForAdmin(0);
        }

        SupportMessage message = new SupportMessage();
        message.setConversation(conversation);
        message.setSender(admin);
        message.setSenderRole(SenderRole.ADMIN);
        message.setContent(content);
        message.setCreatedAt(now);
        SupportMessage saved = messages.saveAndFlush(message);

        conversation.setLastMessagePreview(buildPreview(content, null));
        conversation.setLastSenderRole(SenderRole.ADMIN);
        conversation.setLastMessageAt(now);
        conversation.setUnreadForCustomer(conversation.getUnreadForCustomer() + 1);
        conversations.saveAndFlush(conversation);

        Long customerId = conversation.getCustomer().getId();
        ConversationSummaryView summary = toSummary(conversation);
        MessageView messageView = toMessageView(saved, admin.getFullName());
        publishAfterCommit(customerId, new ChatStreamEvent("message", conversation.getId(), summary, messageView));
        return messageView;
    }

    @Transactional
    public ConversationSummaryView markAdminRead(Long conversationId) {
        SupportConversation conversation = conversations.lockById(conversationId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CONVERSATION_NOT_FOUND", "Không tìm thấy cuộc hội thoại."));

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        int updated = messages.markRoleMessagesRead(conversation.getId(), SenderRole.CUSTOMER, now);
        boolean hadUnread = conversation.getUnreadForAdmin() > 0;
        if (hadUnread) {
            conversation.setUnreadForAdmin(0);
            conversations.saveAndFlush(conversation);
        }
        ConversationSummaryView summary = toSummary(conversation);
        if (hadUnread || updated > 0) {
            publishAfterCommit(conversation.getCustomer().getId(), new ChatStreamEvent("read", conversation.getId(), summary, null));
        }
        return summary;
    }

    private SupportConversation createConversation(UserAccount customer) {
        SupportConversation conversation = new SupportConversation();
        conversation.setCustomer(customer);
        return conversations.saveAndFlush(conversation);
    }

    private List<MessageView> loadMessagesChronological(Long conversationId, int limit) {
        List<SupportMessage> latest = new ArrayList<>(
                messages.findLatestByConversationId(conversationId, PageRequest.of(0, limit)));
        Collections.reverse(latest);
        return latest.stream()
                .map(msg -> toMessageView(msg, msg.getSender().getFullName()))
                .toList();
    }

    private void attachProductSnapshot(SupportMessage message, Long productId) {
        if (productId == null) {
            return;
        }
        Product product = products.findById(productId)
                .filter(p -> p.getLifecycleStatus() == Product.LifecycleStatus.ACTIVE)
                .orElse(null);
        if (product == null) {
            return;
        }
        BigDecimal effectivePrice = promotions.price(product.getId(), product.getPrice());
        List<ProductImage> gallery = productImages.findByProductIdOrderByPositionAscIdAsc(product.getId());
        String imageUrl = gallery.stream()
                .filter(img -> !"LOCAL_SPRITE".equals(img.getMediaKind()) && img.getStorageKey() != null)
                .sorted((a, b) -> Boolean.compare(b.isPrimaryImage(), a.isPrimaryImage()))
                .map(img -> "/api/v1/media/" + img.getStorageKey())
                .findFirst()
                .orElse(null);

        message.setProductId(product.getId());
        message.setProductName(product.getName());
        message.setProductSlug(product.getSlug());
        message.setProductPrice(effectivePrice);
        message.setProductImageUrl(imageUrl);
    }

    private ConversationSummaryView toSummary(SupportConversation conv) {
        UserAccount customer = conv.getCustomer();
        return new ConversationSummaryView(
                conv.getId(),
                customer.getId(),
                customer.getFullName(),
                customer.getEmail(),
                customer.getPhone(),
                conv.getLastMessagePreview(),
                conv.getLastSenderRole(),
                toInstant(conv.getLastMessageAt()),
                conv.getUnreadForAdmin(),
                conv.getUnreadForCustomer());
    }

    private MessageView toMessageView(SupportMessage msg, String senderName) {
        ProductAttachmentView product = msg.getProductName() == null ? null : new ProductAttachmentView(
                msg.getProductId(),
                msg.getProductName(),
                msg.getProductSlug(),
                msg.getProductPrice(),
                msg.getProductImageUrl());
        return new MessageView(
                msg.getId(),
                msg.getConversation().getId(),
                msg.getSender().getId(),
                senderName,
                msg.getSenderRole(),
                msg.getContent(),
                product,
                toInstant(msg.getCreatedAt()),
                toInstant(msg.getReadAt()));
    }

    private void publishAfterCommit(Long customerId, ChatStreamEvent event) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sseHub.publish(customerId, event);
                }
            });
        } else {
            sseHub.publish(customerId, event);
        }
    }

    private static String normalizeContent(String raw) {
        String trimmed = raw == null ? "" : raw.trim();
        if (trimmed.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_MESSAGE", "Vui lòng nhập nội dung tin nhắn.");
        }
        if (trimmed.length() > 2000) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MESSAGE_TOO_LONG", "Tin nhắn tối đa 2000 ký tự.");
        }
        return trimmed;
    }

    private static String buildPreview(String content, String productName) {
        String singleLine = content.replaceAll("\\s+", " ").trim();
        String base = productName != null && !productName.isBlank()
                ? "[" + productName + "] " + singleLine
                : singleLine;
        if (base.length() <= PREVIEW_MAX_LENGTH) {
            return base;
        }
        return base.substring(0, PREVIEW_MAX_LENGTH - 1).trim() + "…";
    }

    private static int clampLimit(int limit) {
        if (limit <= 0) return DEFAULT_MESSAGE_LIMIT;
        return Math.min(limit, MAX_MESSAGE_LIMIT);
    }

    private static Instant toInstant(LocalDateTime dateTime) {
        return dateTime == null ? null : dateTime.toInstant(ZoneOffset.UTC);
    }
}
