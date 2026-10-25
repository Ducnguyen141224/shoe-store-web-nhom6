package iuh.fit.soleva;

import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** Reuses the HTTP suite against an explicitly provided, separate SQL Server test DB. */
@EnabledIfEnvironmentVariable(named="TEST_DB_URL",matches="jdbc:sqlserver:.*")
@ActiveProfiles(value="sqlserver",inheritProfiles=false)
@SpringBootTest(properties={
    "spring.datasource.url=${TEST_DB_URL}",
    "spring.datasource.username=${TEST_DB_USERNAME}",
    "spring.datasource.password=${TEST_DB_PASSWORD}",
    "soleva.quote-secret=sqlserver-integration-tests-only-secret-32-characters",
    "soleva.mail.enabled=false",
    "soleva.throttle.enabled=false"
})
class SqlServerStoreApiTest extends StoreApiTest { }
