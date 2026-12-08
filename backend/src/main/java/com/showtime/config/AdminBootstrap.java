package com.showtime.config;

import com.showtime.user.Role;
import com.showtime.user.User;
import com.showtime.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the first admin from configuration. There is deliberately no public admin sign-up. */
@Slf4j
@Component
@Order(1)
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AppProperties props;

    @Override
    public void run(ApplicationArguments args) {
        String email = props.admin().email().toLowerCase();
        if (!users.existsByEmail(email)) {
            User admin = new User(props.admin().name(), email, encoder.encode(props.admin().password()), Role.ADMIN);
            admin.setEmailVerified(true);
            users.save(admin);
            log.info("Created admin account {}", email);
        }
    }
}
