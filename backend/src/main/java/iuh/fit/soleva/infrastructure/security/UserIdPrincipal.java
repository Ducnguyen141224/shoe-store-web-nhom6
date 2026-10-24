package iuh.fit.soleva.infrastructure.security;

import java.security.Principal;

public interface UserIdPrincipal extends Principal {

    Long getUserId();
}