package dev.sbomwatch.advisory;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(scanBasePackages = "dev.sbomwatch", exclude = UserDetailsServiceAutoConfiguration.class)
public class AdvisoryServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AdvisoryServiceApplication.class, args);
    }
}
