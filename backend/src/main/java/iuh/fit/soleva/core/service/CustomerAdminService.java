package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.AuthDtos.*;
import iuh.fit.soleva.core.entity.*;
import iuh.fit.soleva.core.repository.*;
import iuh.fit.soleva.presentation.exception.ApiException;
import org.springframework.data.domain.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class CustomerAdminService {
    private final UserRepository users;
    private final RoleRepository roles;
    private final AccountService accounts;
    private final CustomerOrderMetricsRepository orderMetrics;

    public CustomerAdminService(UserRepository users, RoleRepository roles,
                                AccountService accounts, CustomerOrderMetricsRepository orderMetrics) {
        this.users = users;
        this.roles = roles;
        this.accounts = accounts;
        this.orderMetrics = orderMetrics;
    }

    @Transactional(readOnly = true)
    public PageResponse<CustomerView> list(String query, String status, int page, int size) {
        if (page < 0 || size < 1 || size > 100) throw new ApiException(HttpStatus.BAD_REQUEST,
                "BAD_PAGE", "Trang hoặc số bản ghi không hợp lệ.");
        String cleanQuery = query == null || query.isBlank() ? null : query.trim();
        String cleanStatus = status == null || status.isBlank() ? null : status;
        Page<UserAccount> result = users.searchCustomers(cleanQuery, cleanStatus,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id"))));
        List<CustomerView> items = result.getContent().stream().map(this::view).toList();
        return new PageResponse<>(items, page, size, result.getTotalElements(), result.getTotalPages());
    }

    @Transactional(readOnly = true)
    public CustomerView get(long id) { return view(requireCustomer(id)); }

    @Transactional
    public CustomerView invite(InviteCustomerRequest request) {
        String normalized = AccountService.normalizeEmail(request.email());
        if (users.existsByNormalizedEmail(normalized)) throw new ApiException(HttpStatus.CONFLICT,
                "EMAIL_EXISTS", "Email đã được sử dụng.");
        UserAccount user = new UserAccount();
        user.setRole(roles.findByCode("CUSTOMER").orElseThrow());
        user.setFullName(request.fullName().trim());
        user.setEmail(request.email().trim());
        user.setNormalizedEmail(normalized);
        user.setPhone(request.phone() == null || request.phone().isBlank() ? null : request.phone().trim());
        user.setAddress(request.address() == null || request.address().isBlank() ? null : request.address().trim());
        user.setDateOfBirth(request.dateOfBirth());
        user.setCustomerGroup(request.customerGroup() == null ? "NEW" : request.customerGroup());
        user.setStatus("INVITED");
        users.saveAndFlush(user);
        accounts.sendInvitation(user);
        return view(user);
    }

    @Transactional
    public CustomerView update(long id, CustomerUpdateRequest request) {
        UserAccount user = requireCustomer(id);
        if (user.getVersion() != request.version()) throw new ApiException(HttpStatus.CONFLICT,
                "STALE_VERSION", "Hồ sơ đã thay đổi. Vui lòng tải lại.");
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone() == null || request.phone().isBlank() ? null : request.phone().trim());
        user.setAddress(request.address() == null || request.address().isBlank() ? null : request.address().trim());
        user.setDateOfBirth(request.dateOfBirth());
        if (request.customerGroup() != null) user.setCustomerGroup(request.customerGroup());
        users.flush();
        return view(user);
    }

    @Transactional
    public CustomerView changeStatus(long id, StatusRequest request) {
        UserAccount user = requireCustomer(id);
        if ("INVITED".equals(user.getStatus())) throw new ApiException(HttpStatus.CONFLICT,
                "INVITATION_PENDING", "Khách chưa chấp nhận lời mời.");
        if (!user.getStatus().equals(request.status())) {
            user.setStatus(request.status());
            user.setSecurityVersion(user.getSecurityVersion() + 1);
            users.flush();
        }
        return view(user);
    }

    @Transactional
    public void delete(long id) {
        UserAccount user = requireCustomer(id);
        if (orderMetrics.orderCount(id) > 0) throw new ApiException(HttpStatus.CONFLICT,
                "CUSTOMER_HAS_ORDERS", "Không thể xóa khách hàng đã có đơn hàng.");
        users.delete(user);
        users.flush();
    }

    @Transactional
    public void sendPasswordReset(long id) { accounts.sendResetForAdmin(requireCustomer(id)); }

    private UserAccount requireCustomer(long id) {
        UserAccount user = users.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                "CUSTOMER_NOT_FOUND", "Không tìm thấy khách hàng."));
        if (!"CUSTOMER".equals(user.getRole().getCode())) throw new ApiException(HttpStatus.NOT_FOUND,
                "CUSTOMER_NOT_FOUND", "Không tìm thấy khách hàng.");
        return user;
    }

    private CustomerView view(UserAccount user) {
        return new CustomerView(String.valueOf(user.getId()), user.getFullName(), user.getEmail(),
                user.getPhone(), user.getAddress(), user.getDateOfBirth(), user.getStatus(),
                user.getCustomerGroup(), user.getCreatedAt(), orderMetrics.orderCount(user.getId()),
                orderMetrics.paidCompletedTotal(user.getId()).toPlainString(), user.getVersion());
    }
}
