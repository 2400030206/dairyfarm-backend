package com.dairyfarm.config;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.entity.User;
import com.dairyfarm.enums.*;
import com.dairyfarm.repository.UserRepository;
import com.dairyfarm.security.Passwords;

import jakarta.validation.Validator;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Component
public class AdminInitializer implements CommandLineRunner {
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;
    @Autowired private Validator validator;

    @Value("${app.admin.email}")
    private String email;

    @Value("${app.admin.password}")
    private String password;

    @Override
    @Transactional
    public void run(String... args) {
        if (users.existsByRole(Role.ROLE_ADMIN)) {
            return;
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (!validator.validate(new LoginRequest(normalized, password)).isEmpty()) {
            throw new IllegalStateException("Invalid admin credentials configuration");
        }
        if (users.existsByEmail(normalized)) {
            throw new IllegalStateException("Configured admin email belongs to a customer");
        }
        Passwords.check(password, password);
        User admin = new User();
        admin.setEmail(normalized);
        admin.setFullName("Farm administrator");
        admin.setPassword(encoder.encode(password));
        admin.setRole(Role.ROLE_ADMIN);
        users.save(admin);
    }
}
