package iuh.fit.soleva.core.service;

import iuh.fit.soleva.core.dto.StoreDtos.*;
import iuh.fit.soleva.core.entity.UserAccount;
import iuh.fit.soleva.core.model.BusinessException;
import iuh.fit.soleva.core.repository.UserAccountRepository;
import iuh.fit.soleva.infrastructure.mapper.StoreMapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Locale;

@Service @Transactional(readOnly=true)
public class AccountService {
    private final UserAccountRepository users;
    private final PasswordEncoder passwords;
    public AccountService(UserAccountRepository users,PasswordEncoder passwords) { this.users=users; this.passwords=passwords; }
    public static String normalizeEmail(String email) { return email.trim().toLowerCase(Locale.ROOT); }
    @Transactional
    public UserResponse register(RegisterRequest r) {
        String email=normalizeEmail(r.email());
        if(users.findByNormalizedEmail(email).isPresent()) throw new BusinessException(409,"EMAIL_EXISTS","Email đã được đăng ký");
        if(r.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length>72)
            throw new BusinessException(400,"INVALID_PASSWORD","Mật khẩu tối đa 72 byte UTF-8");
        UserAccount user=new UserAccount(); user.fullName=r.fullName().trim(); user.normalizedEmail=email;
        user.passwordHash=passwords.encode(r.password());
        return StoreMapper.user(users.saveAndFlush(user));
    }
    public UserResponse me(long id) { return StoreMapper.user(users.findById(id).orElseThrow()); }
}
