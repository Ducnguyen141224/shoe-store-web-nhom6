package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.StoreDtos.*;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.model.BusinessException;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.infrastructure.mapper.StoreMapper;
import iuh.fit.soleva.infrastructure.security.TokenService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.util.List;

@Service @Transactional
public class EngagementService {
    private final NewsletterRepository newsletters;
    private final ContactMessageRepository contacts;
    private final OutboxService outbox;
    private final TokenService tokens;
    private final Clock clock;
    private final String publicUrl;
    public EngagementService(NewsletterRepository newsletters,ContactMessageRepository contacts,OutboxService outbox,
            TokenService tokens,Clock clock,@Value("${soleva.public-url}") String publicUrl) {
        this.newsletters=newsletters; this.contacts=contacts; this.outbox=outbox; this.tokens=tokens; this.clock=clock; this.publicUrl=publicUrl;
    }
    public void subscribe(EmailRequest request) {
        String email=request.email().trim().toLowerCase(java.util.Locale.ROOT);
        NewsletterSubscription sub=newsletters.findByNormalizedEmail(email).orElseGet(NewsletterSubscription::new);
        // Duplicate requests neither reveal membership nor send unbounded repeat mail.
        if("ACTIVE".equals(sub.status) || (sub.confirmationExpiresAt!=null && sub.confirmationExpiresAt.isAfter(clock.instant()))) return;
        String token=tokens.randomToken(); sub.normalizedEmail=email; sub.email=email; sub.status="PENDING";
        sub.confirmationHash=tokens.hash(token); sub.confirmationExpiresAt=clock.instant().plusSeconds(86400);
        sub.consentAt=clock.instant(); newsletters.save(sub);
        outbox.enqueue(email,"Xác nhận đăng ký bản tin SOLEVA","Mở liên kết rồi bấm xác nhận: "+publicUrl+"/api/v1/newsletter/confirm?token="+token+"\nLiên kết hết hạn sau 24 giờ.");
    }
    public void confirm(String token) {
        NewsletterSubscription sub=newsletters.findByConfirmationHash(tokens.hash(token))
                .orElseThrow(() -> new BusinessException(400,"INVALID_TOKEN","Token không hợp lệ hoặc đã sử dụng"));
        if(sub.confirmationExpiresAt==null || !sub.confirmationExpiresAt.isAfter(clock.instant()))
            throw new BusinessException(400,"TOKEN_EXPIRED","Token đã hết hạn");
        sub.status="ACTIVE"; sub.confirmationHash=null; sub.confirmationExpiresAt=null;
        String unsubscribe=tokens.randomToken(); sub.unsubscribeHash=tokens.hash(unsubscribe);
        outbox.enqueue(sub.normalizedEmail,"Đã xác nhận bản tin SOLEVA","Bạn đã đăng ký nhận tin. Hủy đăng ký tại: "+publicUrl+"/api/v1/newsletter/unsubscribe?token="+unsubscribe);
    }
    public void unsubscribe(String token) {
        NewsletterSubscription sub=newsletters.findByUnsubscribeHash(tokens.hash(token))
                .orElseThrow(() -> new BusinessException(400,"INVALID_TOKEN","Token không hợp lệ hoặc đã sử dụng"));
        sub.status="UNSUBSCRIBED"; sub.unsubscribeHash=null; sub.confirmationHash=null; sub.confirmationExpiresAt=null;
    }
    public ContactResponse contact(ContactRequest r) {
        ContactMessage c=new ContactMessage(); c.fullName=r.fullName().trim(); c.email=r.email().trim().toLowerCase(java.util.Locale.ROOT);
        c.subject=r.subject().trim(); c.message=r.message().trim(); c.createdAt=clock.instant();
        return StoreMapper.contact(contacts.save(c));
    }
    @Transactional(readOnly=true)
    public List<ContactResponse> contacts(int page) {
        return contacts.findAll(PageRequest.of(Math.max(0,page),50,Sort.by(Sort.Direction.DESC,"id"))).stream().map(StoreMapper::contact).toList();
    }
    public ContactResponse updateContact(long id,String status) {
        ContactMessage c=contacts.findById(id).orElseThrow(() -> new BusinessException(404,"CONTACT_NOT_FOUND","Không tìm thấy yêu cầu"));
        c.status=status; return StoreMapper.contact(c);
    }
}
