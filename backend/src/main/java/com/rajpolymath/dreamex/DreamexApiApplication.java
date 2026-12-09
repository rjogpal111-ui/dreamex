
package com.rajpolymath.dreamex;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Logins use JWT tokens, so Spring's built-in test user is switched off. */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@EnableAsync
@EnableScheduling
public class DreamexApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(DreamexApiApplication.class, args);
    }
}
