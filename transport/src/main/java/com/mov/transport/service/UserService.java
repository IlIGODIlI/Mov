package com.mov.transport.service;

import com.mov.transport.model.User;
import com.mov.transport.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
public class UserService {

    private static final Set<String> ROLES = Set.of("STUDENT", "DRIVER", "ADMIN");

    private final UserRepository users;
    private final PasswordEncoder passwords;
    private final String dummyHash;

    public UserService(UserRepository users, PasswordEncoder passwords) {
        this.users = users;
        this.passwords = passwords;
        this.dummyHash = passwords.encode("no such user");
    }

    public static String normalise(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public User create(String name, String email, String password, String role) {
        String knownRole = role.toUpperCase(Locale.ROOT);
        if (!ROLES.contains(knownRole)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown role");
        }
        if (users.findByEmail(normalise(email)) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That email is already registered");
        }
        User user = new User();
        user.setName(name);
        user.setEmail(normalise(email));
        user.setPassword(passwords.encode(password));
        user.setRole(knownRole);
        return users.save(user);
    }

    public Optional<User> authenticate(String email, String password) {
        User user = users.findByEmail(normalise(email));
        // Always hash, so response time doesn't reveal which emails exist
        boolean matches = passwords.matches(password, user == null ? dummyHash : user.getPassword());
        return user != null && matches ? Optional.of(user) : Optional.empty();
    }

    public boolean adminExists() {
        return users.existsByRole("ADMIN");
    }

    public List<User> all() {
        return users.findAll();
    }
}
