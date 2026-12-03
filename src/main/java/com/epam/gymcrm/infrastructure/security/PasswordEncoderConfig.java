package com.epam.gymcrm.infrastructure.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * The password encoder of the application. It is a bean, so the password hashing of the services and the
 * login check of Spring Security use the same algorithm.
 */
@Configuration
public class PasswordEncoderConfig {

    /** BCrypt with the default strength 10. Every hash has its own random salt stored inside the hash. */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
