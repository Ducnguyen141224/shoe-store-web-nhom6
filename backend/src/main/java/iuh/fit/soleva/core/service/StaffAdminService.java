package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AuthDtos.PageResponse;
import iuh.fit.soleva.core.dto.StaffDtos.*;
import iuh.fit.soleva.core.entity.UserAccount;
import iuh.fit.soleva.core.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class StaffAdminService {
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwords;
    private final CheckoutDataRepository data;

    public PageResponse<View> list(String q, String status, int page, int size) {
        if(page<0 || size<1 || size>100) throw error(400,"BAD_PAGE","Phân trang không hợp lệ.");
        if(status!=null && !status.isBlank() && !java.util.List.of("ACTIVE","LOCKED").contains(status))
            throw error(400,"BAD_STATUS","Trạng thái nhân viên không hợp lệ.");
        var result=users.searchStaff(q==null || q.isBlank()?null:q.trim().toLowerCase(java.util.Locale.ROOT),
                status==null || status.isBlank()?null:status,PageRequest.of(page,size,Sort.by(Sort.Direction.DESC,"id")));
        return new PageResponse<>(result.stream().map(this::view).toList(),page,size,result.getTotalElements(),result.getTotalPages());
    }
    @Transactional public View create(Create request,long actor) {
        String email=AccountService.normalizeEmail(request.email());
        if(users.existsByNormalizedEmail(email)) throw error(409,"EMAIL_EXISTS","Email đã được sử dụng.");
        var user=new UserAccount();
        user.setRole(roles.findByCode("STAFF").orElseThrow(()->error(409,"STAFF_ROLE_MISSING","Cần cập nhật database bằng migration V10.")));
        user.setEmail(request.email().trim()); user.setNormalizedEmail(email);
        user.setFullName(request.fullName().trim()); user.setPhone(clean(request.phone()));
        user.setPasswordHash(passwords.encode(request.password())); user.setStatus("ACTIVE");
        users.saveAndFlush(user); audit(actor,"STAFF_CREATED",user.getId()); return view(user);
    }
    @Transactional public View update(long id,Update request,long actor) {
        var user=locked(id,request.version());
        user.setFullName(request.fullName().trim()); user.setPhone(clean(request.phone()));
        if(!user.getStatus().equals(request.status())) user.setSecurityVersion(user.getSecurityVersion()+1);
        user.setStatus(request.status()); users.saveAndFlush(user);
        audit(actor,"STAFF_UPDATED",id); return view(user);
    }
    @Transactional public View password(long id,Password request,long actor) {
        var user=locked(id,request.version());
        user.setPasswordHash(passwords.encode(request.password())); user.setSecurityVersion(user.getSecurityVersion()+1);
        users.saveAndFlush(user); audit(actor,"STAFF_PASSWORD_RESET",id); return view(user);
    }
    @Transactional public void delete(long id,long version,long actor) {
        var user=locked(id,version);
        var references=data.one("""
            SELECT (EXISTS(SELECT 1 FROM orders WHERE user_id=?)
              OR EXISTS(SELECT 1 FROM order_status_history WHERE actor_id=?)
              OR EXISTS(SELECT 1 FROM inventory_movements WHERE actor_id=?)
              OR EXISTS(SELECT 1 FROM audit_logs WHERE actor_id=?)
              OR EXISTS(SELECT 1 FROM exchange_events WHERE actor_id=?)
              OR EXISTS(SELECT 1 FROM after_sales_events WHERE actor_id=?)
              OR EXISTS(SELECT 1 FROM payments WHERE confirmed_by=?)
              OR EXISTS(SELECT 1 FROM refunds WHERE confirmed_by=?)) AS in_use
            """,id,id,id,id,id,id,id,id);
        if(CheckoutPricingService.truth(references.get("in_use")))
            throw error(409,"STAFF_IN_USE","Nhân viên đã có lịch sử xử lý. Hãy khóa tài khoản để giữ lại lịch sử.");
        users.delete(user); users.flush(); audit(actor,"STAFF_DELETED",id);
    }
    private UserAccount locked(long id,long version) {
        var user=users.lockById(id).filter(u->"STAFF".equals(u.getRole().getCode()))
                .orElseThrow(()->error(404,"STAFF_NOT_FOUND","Không tìm thấy nhân viên."));
        if(user.getVersion()!=version) throw error(409,"STALE_STAFF","Tài khoản đã thay đổi. Vui lòng tải lại.");
        return user;
    }
    private View view(UserAccount user) { return new View(user.getId().toString(),user.getFullName(),user.getEmail(),user.getPhone(),user.getStatus(),user.getVersion(),user.getCreatedAt()); }
    private void audit(long actor,String action,long id) {
        data.update("INSERT INTO audit_logs(actor_id,action,entity_type,entity_id,change_summary) VALUES(?,?,?,?,?)",actor,action,"STAFF",Long.toString(id),"{}");
    }
    private String clean(String value) { return value==null || value.isBlank()?null:value.trim(); }
    private CatalogException error(int status,String code,String message) { return new CatalogException(status,code,message); }
}
