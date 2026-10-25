package iuh.fit.soleva.infrastructure.security;

import iuh.fit.soleva.core.service.AdminProvisioningService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("provision-admin")
public class AdminProvisioningRunner implements ApplicationRunner {
    private final AdminProvisioningService admins;
    private final ConfigurableApplicationContext context;
    private final String email;
    private final String fullName;
    private final String password;

    public AdminProvisioningRunner(AdminProvisioningService admins, ConfigurableApplicationContext context,
                                   @Value("${ADMIN_BOOTSTRAP_EMAIL:}") String email,
                                   @Value("${ADMIN_BOOTSTRAP_FULL_NAME:}") String fullName,
                                   @Value("${ADMIN_BOOTSTRAP_PASSWORD:}") String password) {
        this.admins = admins;
        this.context = context;
        this.email = email;
        this.fullName = fullName;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        admins.create(email, fullName, password);
        System.out.println("Created ADMIN account: " + email);
        System.exit(SpringApplication.exit(context));
    }
}
