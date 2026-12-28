package com.mov.transport.config;

import com.mov.transport.service.UserService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Creates the first admin from ADMIN_EMAIL and ADMIN_PASSWORD. After that, admins create other admins. */
@Component
public class FirstAdmin implements ApplicationRunner {

    private final UserService users;
    private final String email;
    private final String password;

    public FirstAdmin(UserService users,
                      @Value("${admin.email:}") String email,
                      @Value("${admin.password:}") String password) {
        this.users = users;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!email.isBlank() && !password.isBlank() && !users.adminExists()) {
            users.create("Administrator", email, password, "ADMIN");
        }
    }
}
