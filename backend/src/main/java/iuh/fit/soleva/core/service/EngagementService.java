package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.StoreDtos.*;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.model.BusinessException;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.infrastructure.mapper.StoreMapper;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Clock;
import java.util.List;

@Service @Transactional
public class EngagementService {
    private final ContactMessageRepository contacts;
    private final Clock clock;
    public EngagementService(ContactMessageRepository contacts,Clock clock) {
        this.contacts=contacts; this.clock=clock;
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
