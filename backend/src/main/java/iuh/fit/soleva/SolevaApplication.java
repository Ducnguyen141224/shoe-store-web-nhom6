package iuh.fit.soleva;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SolevaApplication {
    public static void main(String[] args) {
        SpringApplication.run(SolevaApplication.class, args);
    }
}
