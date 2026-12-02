package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.SupportChatDtos.*;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.entity.SupportConversation.SenderRole;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SupportChatServiceTest {

    @Mock SupportConversationRepository conversations;
    @Mock SupportMessageRepository messages;
    @Mock UserRepository users;
    @Mock ProductRepository products;
    @Mock ProductImageRepository productImages;
    @Mock PromotionService promotions;
    @Mock SupportChatSseHub sseHub;

    SupportChatService service;

    UserAccount customer;
    UserAccount admin;

    @BeforeEach
    void setUp() {
        service = new SupportChatService(conversations, messages, users, products, productImages, promotions, sseHub);

        customer = new UserAccount();
        customer.setId(10L);
        customer.setFullName("Nguyễn Văn Nam");
        customer.setEmail("nam@soleva.vn");
        customer.setPhone("0949276795");

        admin = new UserAccount();
        admin.setId(1L);
        admin.setFullName("Chủ Shop SOLEVA");
        admin.setEmail("admin@soleva.vn");
    }

    @Test
    void customerFirstMessageCreatesConversationAttachesProductAndPublishesSse() {
        Product product = new Product();
        product.setId(55L);
        product.setName("Soleva Runner X");
        product.setSlug("soleva-runner-x");
        product.setPrice(new BigDecimal("1890000"));
        product.setLifecycleStatus(Product.LifecycleStatus.ACTIVE);

        ProductImage img = new ProductImage();
        img.setMediaKind("FILE");
        img.setStorageKey("runner-x.webp");
        img.setPrimaryImage(true);

        when(users.lockById(10L)).thenReturn(Optional.of(customer));
        when(users.findFirstByRole_CodeAndStatusOrderByIdAsc("ADMIN", "ACTIVE")).thenReturn(Optional.of(admin));
        when(conversations.lockByCustomerId(10L)).thenReturn(Optional.empty());
        when(conversations.saveAndFlush(any(SupportConversation.class))).thenAnswer(inv -> {
            SupportConversation c = inv.getArgument(0);
            if (c.getId() == null) c.setId(100L);
            return c;
        });
        when(products.findById(55L)).thenReturn(Optional.of(product));
        when(promotions.price(55L, new BigDecimal("1890000"))).thenReturn(new BigDecimal("1690000"));
        when(productImages.findByProductIdOrderByPositionAscIdAsc(55L)).thenReturn(List.of(img));
        var nextMessageId = new long[]{501L};
        when(messages.saveAndFlush(any(SupportMessage.class))).thenAnswer(inv -> {
            SupportMessage m = inv.getArgument(0);
            m.setId(nextMessageId[0]++);
            return m;
        });

        MessageView result = service.sendCustomerMessage(10L, new SendCustomerMessageRequest("  Đôi này còn size 41 không shop? ", 55L));

        assertThat(result.id()).isEqualTo(501L);
        assertThat(result.conversationId()).isEqualTo(100L);
        assertThat(result.senderRole()).isEqualTo(SenderRole.CUSTOMER);
        assertThat(result.content()).isEqualTo("Đôi này còn size 41 không shop?");
        assertThat(result.product()).isNotNull();
        assertThat(result.product().name()).isEqualTo("Soleva Runner X");
        assertThat(result.product().price()).isEqualByComparingTo("1690000");
        assertThat(result.product().imageUrl()).isEqualTo("/api/v1/media/runner-x.webp");

        ArgumentCaptor<ChatStreamEvent> eventCaptor = ArgumentCaptor.forClass(ChatStreamEvent.class);
        verify(sseHub, times(2)).publish(eq(10L), eventCaptor.capture());
        List<ChatStreamEvent> events = eventCaptor.getAllValues();
        assertThat(events.get(0).type()).isEqualTo("message");
        assertThat(events.get(0).message().senderRole()).isEqualTo(SenderRole.CUSTOMER);
        assertThat(events.get(0).conversation().unreadForAdmin()).isEqualTo(1);
        assertThat(events.get(0).conversation().unreadForCustomer()).isZero();
        assertThat(events.get(1).message().senderRole()).isEqualTo(SenderRole.ADMIN);
        assertThat(events.get(1).message().content()).isEqualTo(SupportChatService.AUTO_REPLY_CONTENT);
        assertThat(events.get(1).conversation().lastSenderRole()).isEqualTo(SenderRole.CUSTOMER);
        assertThat(events.get(1).conversation().unreadForAdmin()).isEqualTo(1);
    }

    @Test
    void customerFollowUpWithinCooldownDoesNotRepeatAutoReply() {
        SupportConversation conv = new SupportConversation();
        conv.setId(100L);
        conv.setCustomer(customer);
        conv.setLastMessageAt(LocalDateTime.now(ZoneOffset.UTC).minusMinutes(5));
        conv.setUnreadForAdmin(1);

        when(users.lockById(10L)).thenReturn(Optional.of(customer));
        when(conversations.lockByCustomerId(10L)).thenReturn(Optional.of(conv));
        when(conversations.saveAndFlush(any(SupportConversation.class))).thenAnswer(inv -> inv.getArgument(0));
        when(messages.saveAndFlush(any(SupportMessage.class))).thenAnswer(inv -> {
            SupportMessage m = inv.getArgument(0);
            m.setId(503L);
            return m;
        });

        service.sendCustomerMessage(10L, new SendCustomerMessageRequest("Mình gửi thêm mã đơn nhé", null));

        verify(users, never()).findFirstByRole_CodeAndStatusOrderByIdAsc(anyString(), anyString());
        verify(sseHub, times(1)).publish(eq(10L), any(ChatStreamEvent.class));
        assertThat(conv.getUnreadForAdmin()).isEqualTo(2);
    }

    @Test
    void adminReplyResetsAdminUnreadIncrementsCustomerUnreadAndPublishesSse() {
        SupportConversation conv = new SupportConversation();
        conv.setId(100L);
        conv.setCustomer(customer);
        conv.setUnreadForAdmin(2);
        conv.setUnreadForCustomer(0);

        when(users.findById(1L)).thenReturn(Optional.of(admin));
        when(conversations.lockById(100L)).thenReturn(Optional.of(conv));
        when(conversations.saveAndFlush(any(SupportConversation.class))).thenAnswer(inv -> inv.getArgument(0));
        when(messages.saveAndFlush(any(SupportMessage.class))).thenAnswer(inv -> {
            SupportMessage m = inv.getArgument(0);
            m.setId(502L);
            return m;
        });

        MessageView reply = service.sendAdminMessage(1L, 100L, new SendAdminMessageRequest("Shop còn size 41 bạn nhé!"));

        assertThat(reply.senderRole()).isEqualTo(SenderRole.ADMIN);
        assertThat(conv.getUnreadForAdmin()).isZero();
        assertThat(conv.getUnreadForCustomer()).isEqualTo(1);
        verify(messages).markRoleMessagesRead(eq(100L), eq(SenderRole.CUSTOMER), any(LocalDateTime.class));
        verify(sseHub).publish(eq(10L), argThat(ev ->
                "message".equals(ev.type())
                        && ev.conversation().unreadForCustomer() == 1
                        && ev.conversation().unreadForAdmin() == 0));
    }

    @Test
    void markCustomerReadMarksAdminMessagesAndBroadcastsReadEvent() {
        SupportConversation conv = new SupportConversation();
        conv.setId(100L);
        conv.setCustomer(customer);
        conv.setUnreadForCustomer(3);
        conv.setLastMessageAt(LocalDateTime.now(ZoneOffset.UTC));

        when(conversations.lockByCustomerId(10L)).thenReturn(Optional.of(conv));
        when(messages.markRoleMessagesRead(eq(100L), eq(SenderRole.ADMIN), any(LocalDateTime.class))).thenReturn(3);
        when(conversations.saveAndFlush(conv)).thenReturn(conv);

        ConversationSummaryView summary = service.markCustomerRead(10L);

        assertThat(summary).isNotNull();
        assertThat(summary.unreadForCustomer()).isZero();
        verify(sseHub).publish(eq(10L), argThat(ev -> "read".equals(ev.type()) && ev.conversationId().equals(100L)));
    }

    @Test
    void blankMessageIsRejected() {
        assertThatThrownBy(() -> service.sendCustomerMessage(10L, new SendCustomerMessageRequest("   ", null)))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("Vui lòng nhập nội dung");
        verifyNoInteractions(sseHub);
    }
}
