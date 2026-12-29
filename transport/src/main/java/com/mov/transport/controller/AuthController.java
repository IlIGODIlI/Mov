package com.mov.transport.controller;

import com.mov.transport.config.JwtUtil;
import com.mov.transport.model.User;
import com.mov.transport.service.LoginThrottle;
import com.mov.transport.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@RestController
public class AuthController {

    /** BCrypt ignores everything after 72 bytes, so longer passwords are refused instead of cut. */
    public record Registration(@Size(max = 100) String name,
                               @NotBlank @Email @Size(max = 200) String email,
                               @NotBlank @Size(min = 8, max = 72) String password) {}

    public record NewUser(@Size(max = 100) String name,
                          @NotBlank @Email @Size(max = 200) String email,
                          @NotBlank @Size(min = 8, max = 72) String password,
                          @NotBlank String role) {}

    public record Credentials(@NotBlank String email, @NotBlank String password, @NotBlank String role) {}

    /** What clients may see. It has no password field, so a hash can't leak by accident. */
    public record UserView(Long id, String name, String email, String role) {
        static UserView of(User user) {
            return new UserView(user.getId(), user.getName(), user.getEmail(), user.getRole());
        }
    }

    private final UserService users;
    private final JwtUtil jwt;
    private final LoginThrottle throttle;

    public AuthController(UserService users, JwtUtil jwt, LoginThrottle throttle) {
        this.users = users;
        this.jwt = jwt;
        this.throttle = throttle;
    }

    /** Public sign-up always creates a student. Other roles need an admin. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserView register(@Valid @RequestBody Registration body) {
        return UserView.of(users.create(body.name(), body.email(), body.password(), "STUDENT"));
    }

    @PostMapping("/admin/createUser")
    @ResponseStatus(HttpStatus.CREATED)
    public UserView createUser(@Valid @RequestBody NewUser body) {
        return UserView.of(users.create(body.name(), body.email(), body.password(), body.role()));
    }

    @GetMapping("/admin/allUsers")
    public List<UserView> allUsers() {
        return users.all().stream().map(UserView::of).toList();
    }

    @PostMapping("/login")
    public String login(@Valid @RequestBody Credentials body, HttpServletRequest request) {
        String address = request.getRemoteAddr();
        Instant now = Instant.now();
        if (throttle.blocked(body.email(), address, now)) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts. Try again in a few minutes");
        }
        Optional<User> user = users.authenticate(body.email(), body.password())
                .filter(found -> found.getRole().equalsIgnoreCase(body.role()));
        if (user.isEmpty()) {
            throttle.failed(body.email(), address, now);
            // One message for every cause, so it doesn't reveal which emails exist
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong email, password or role");
        }
        throttle.clear(body.email(), address);
        return jwt.generateToken(user.get().getEmail(), user.get().getRole());
    }
}
