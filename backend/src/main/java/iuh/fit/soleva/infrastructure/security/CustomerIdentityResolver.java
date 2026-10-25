package iuh.fit.soleva.infrastructure.security;

import iuh.fit.soleva.core.model.CatalogCustomerPrincipal;
import iuh.fit.soleva.core.service.CatalogException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
public class CustomerIdentityResolver {
    public Long requireCustomerId(Authentication authentication) {
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof CatalogCustomerPrincipal customer
                && customer.getUserId() != null && customer.getUserId() > 0) return customer.getUserId();
        throw new CatalogException(503, "CUSTOMER_IDENTITY_UNAVAILABLE", "Principal đăng nhập chưa cung cấp userId của khách hàng.");
    }
}
