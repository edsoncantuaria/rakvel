package com.rakvel.wms.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

/**
 * Resolves the caller either from a Bearer JWT or from an X-API-Key header
 * (integration keys bound to a depositor with scopes).
 */
@Component
public class RakvelAuthFilter extends OncePerRequestFilter {

    public static final String PRINCIPAL_KEY = "rakvel.principal";

    private final JwtService jwtService;
    private final UserRepository users;
    private final ApiKeyRepository apiKeys;

    public RakvelAuthFilter(JwtService jwtService, UserRepository users, ApiKeyRepository apiKeys) {
        this.jwtService = jwtService;
        this.users = users;
        this.apiKeys = apiKeys;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            jwtService.parse(header.substring(7)).ifPresent(principal -> {
                UserEntity user = users.findByEmailIgnoreCase(principal.email()).orElse(null);
                if (user != null && user.isActive()) {
                    authenticate(principal, List.of(new SimpleGrantedAuthority("ROLE_" + principal.role().name())));
                }
            });
        } else {
            String apiKey = request.getHeader("X-API-Key");
            if (apiKey != null && !apiKey.isBlank()) {
                String hash = sha256(apiKey);
                Optional<ApiKeyEntity> key = apiKeys.findByKeyHashAndActiveTrue(hash);
                key.ifPresent(k -> {
                    k.setLastUsedAt(java.time.Instant.now());
                    apiKeys.save(k);
                    JwtService.Principal principal = new JwtService.Principal(
                            "api-key:" + k.getName(), k.getName(),
                            UserEntity.Role.OPERATOR, k.getDepositorId(), true, k.getScopes());
                    authenticate(principal, List.of(new SimpleGrantedAuthority("ROLE_API_KEY")));
                });
            }
        }
        chain.doFilter(request, response);
    }

    private void authenticate(JwtService.Principal principal, List<SimpleGrantedAuthority> authorities) {
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(principal, null, authorities);
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    public static JwtService.Principal current() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof JwtService.Principal p) {
            return p;
        }
        throw com.rakvel.wms.common.ApiException.unauthorized("unauthenticated", "Authentication required");
    }

    /** Who performed an action, for audit trails. */
    public static String currentActor() {
        return current().email();
    }

    public static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
