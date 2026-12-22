package com.rakvel.wms.auth;

import com.rakvel.wms.auth.UserEntity.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

@Service
public class JwtService {

    public record Principal(String email, String name, Role role, Long depositorId,
                            boolean apiKey, java.util.Set<String> scopes) {
        public boolean hasRole(Role... roles) {
            for (Role r : roles) {
                if (r == role) return true;
            }
            return false;
        }
    }

    private final SecretKey key;
    private final long expirationHours;

    public JwtService(com.rakvel.wms.config.RakvelProperties properties) {
        this.key = Keys.hmacShaKeyFor((properties.jwtSecret()).getBytes(StandardCharsets.UTF_8));
        this.expirationHours = properties.jwtExpirationHours();
    }

    public String issue(UserEntity user) {
        Instant now = Instant.now();
        var builder = Jwts.builder()
                .subject(user.getEmail())
                .claim("name", user.getName())
                .claim("role", user.getRole().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expirationHours * 3600)));
        if (user.getDepositorId() != null) {
            builder.claim("depositorId", user.getDepositorId());
        }
        return builder.signWith(key).compact();
    }

    public Optional<Principal> parse(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build()
                    .parseSignedClaims(token).getPayload();
            Role role = Role.valueOf(claims.get("role", String.class));
            Long depositorId = claims.get("depositorId", Long.class);
            return Optional.of(new Principal(claims.getSubject(), claims.get("name", String.class),
                    role, depositorId, false, null));
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
