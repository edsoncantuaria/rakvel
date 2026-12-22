package com.rakvel.wms.auth;

import com.rakvel.wms.common.ApiException;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    public interface Dtos {
        record LoginRequest(@Email @NotBlank String email, @NotBlank String password) {}
        record SetupRequest(@Email @NotBlank String email, @NotBlank @Size(min = 8, max = 100) String password,
                            @NotBlank String name) {}
        record TokenResponse(String token, String name, String email, UserEntity.Role role, Long depositorId) {}
        record SetupStatus(boolean needsSetup) {}
    }

    private final UserRepository users;
    private final JwtService jwtService;
    private final PasswordEncoder encoder;

    public AuthController(UserRepository users, JwtService jwtService, PasswordEncoder encoder) {
        this.users = users;
        this.jwtService = jwtService;
        this.encoder = encoder;
    }

    @PostMapping("/login")
    public Dtos.TokenResponse login(@jakarta.validation.Valid @RequestBody Dtos.LoginRequest body) {
        UserEntity user = users.findByEmailIgnoreCase(body.email())
                .orElseThrow(() -> ApiException.unauthorized("bad_credentials", "Invalid e-mail or password"));
        if (!user.isActive() || !encoder.matches(body.password(), user.getPasswordHash())) {
            throw ApiException.unauthorized("bad_credentials", "Invalid e-mail or password");
        }
        return new Dtos.TokenResponse(jwtService.issue(user), user.getName(), user.getEmail(),
                user.getRole(), user.getDepositorId());
    }

    @GetMapping("/status")
    public Dtos.SetupStatus status() {
        return new Dtos.SetupStatus(users.count() == 0);
    }

    /** First run: creates the administrator account when no user exists yet. */
    @PostMapping("/setup")
    public Dtos.TokenResponse setup(@jakarta.validation.Valid @RequestBody Dtos.SetupRequest body) {
        if (users.count() > 0) {
            throw ApiException.conflict("setup_done", "An administrator already exists; sign in instead");
        }
        UserEntity user = new UserEntity();
        user.setEmail(body.email().toLowerCase());
        user.setName(body.name());
        user.setPasswordHash(encoder.encode(body.password()));
        user.setRole(UserEntity.Role.ADMIN);
        users.save(user);
        return new Dtos.TokenResponse(jwtService.issue(user), user.getName(), user.getEmail(),
                user.getRole(), null);
    }

    @GetMapping("/me")
    public Map<String, Object> me() {
        JwtService.Principal p = RakvelAuthFilter.current();
        return Map.of("email", p.email(), "name", p.name(), "role", p.role().name(),
                "depositorId", p.depositorId() == null ? Map.of() : p.depositorId(),
                "apiKey", p.apiKey());
    }

    @GetMapping("/users")
    public List<Map<String, Object>> listUsers() {
        RakvelAuthFilter.current();
        return users.findAll().stream().map(u -> Map.<String, Object>of(
                "id", u.getId(), "email", u.getEmail(), "name", u.getName(),
                "role", u.getRole().name(), "active", u.isActive(),
                "depositorId", u.getDepositorId() == null ? 0 : u.getDepositorId())).toList();
    }

    public record CreateUser(@Email @NotBlank String email, @NotBlank @Size(min = 8, max = 100) String password,
                             @NotBlank String name, UserEntity.Role role, Long depositorId) {}

    @PostMapping("/users")
    public Map<String, Object> createUser(@jakarta.validation.Valid @RequestBody CreateUser body) {
        requireAdmin();
        if (users.existsByEmailIgnoreCase(body.email())) {
            throw ApiException.conflict("email_taken", "A user with this e-mail already exists");
        }
        if (body.role() == UserEntity.Role.DEPOSITOR && body.depositorId() == null) {
            throw ApiException.badRequest("depositor_required", "Depositor accounts must be bound to a depositor");
        }
        UserEntity user = new UserEntity();
        user.setEmail(body.email().toLowerCase());
        user.setName(body.name());
        user.setPasswordHash(encoder.encode(body.password()));
        user.setRole(body.role());
        user.setDepositorId(body.depositorId());
        users.save(user);
        return Map.of("id", user.getId(), "email", user.getEmail());
    }

    public record UpdateUser(String name, UserEntity.Role role, Boolean active, Long depositorId,
                             @Size(min = 8, max = 100) String password) {}

    @PatchMapping("/users/{id}")
    public Map<String, Object> updateUser(@PathVariable Long id, @jakarta.validation.Valid @RequestBody UpdateUser body) {
        requireAdmin();
        UserEntity user = users.findById(id)
                .orElseThrow(() -> ApiException.notFound("user_not_found", "User not found"));
        if (body.name() != null) user.setName(body.name());
        if (body.role() != null) user.setRole(body.role());
        if (body.active() != null) user.setActive(body.active());
        if (body.depositorId() != null) user.setDepositorId(body.depositorId());
        if (body.password() != null && !body.password().isBlank()) {
            user.setPasswordHash(encoder.encode(body.password()));
        }
        users.save(user);
        return Map.of("id", user.getId(), "active", user.isActive());
    }

    private void requireAdmin() {
        if (!RakvelAuthFilter.current().hasRole(UserEntity.Role.ADMIN)) {
            throw ApiException.forbidden("admin_required", "Only administrators manage users");
        }
    }
}
