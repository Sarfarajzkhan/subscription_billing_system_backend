package com.subscript.subscription.main.config;

import com.subscript.subscription.api.model.User;
import com.subscript.subscription.service.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the first IT admin account on startup.
 *
 * Self-registration always creates customers, and staff accounts can only be
 * created by an IT admin, so a fresh database needs one admin to start with.
 * Set ADMIN_EMAIL and ADMIN_PASSWORD (environment variables) to enable this.
 * The account is created only if no user with that email exists yet; an
 * existing account is never modified, so restarts are safe.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);
    private static final int MIN_PASSWORD_LENGTH = 8;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;
    private final String firstName;
    private final String lastName;

    public AdminBootstrap(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.admin.email:}") String email,
            @Value("${app.admin.password:}") String password,
            @Value("${app.admin.first-name:Admin}") String firstName,
            @Value("${app.admin.last-name:User}") String lastName) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email == null ? "" : email.trim().toLowerCase();
        this.password = password == null ? "" : password;
        this.firstName = firstName;
        this.lastName = lastName;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (email.isEmpty() || password.isEmpty()) {
            log.info("Admin bootstrap skipped: ADMIN_EMAIL / ADMIN_PASSWORD not set");
            return;
        }
        if (password.length() < MIN_PASSWORD_LENGTH) {
            log.warn("Admin bootstrap skipped: ADMIN_PASSWORD must be at least {} characters", MIN_PASSWORD_LENGTH);
            return;
        }

        userRepository.findByEmail(email).ifPresentOrElse(
                existing -> {
                    if (existing.getRole() == User.Role.it_admin) {
                        log.info("Admin bootstrap: IT admin {} already exists", email);
                    } else {
                        log.warn("Admin bootstrap: {} already exists with role '{}'; it was not changed. "
                                + "Use a different ADMIN_EMAIL.", email, existing.getRole());
                    }
                },
                () -> {
                    User admin = new User();
                    admin.setEmail(email);
                    admin.setFirstName(firstName);
                    admin.setLastName(lastName);
                    admin.setPasswordHash(passwordEncoder.encode(password));
                    admin.setRole(User.Role.it_admin);
                    admin.setStatus(User.Status.active);
                    userRepository.save(admin);
                    log.info("Admin bootstrap: created IT admin account {}", email);
                });
    }
}
