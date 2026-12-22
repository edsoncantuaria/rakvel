package com.rakvel.wms.integration;

import com.rakvel.wms.auth.ApiKeyEntity;
import com.rakvel.wms.auth.ApiKeyRepository;
import com.rakvel.wms.auth.JwtService;
import com.rakvel.wms.auth.RakvelAuthFilter;
import com.rakvel.wms.auth.UserEntity;
import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.master.DepositorEntity;
import com.rakvel.wms.master.DepositorRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/v1/integrations")
public class IntegrationController {

    public interface Dtos {
        record ApiKeyIn(@NotBlank String name, @NotEmpty List<String> scopes, Long depositorId) {}
        record WebhookIn(@NotBlank String url, @NotEmpty List<String> events, Long depositorId) {}
    }

    public static final Set<String> SCOPES = Set.of("asn:write", "orders:write", "stock:read");

    private final ApiKeyRepository apiKeys;
    private final WebhookSubscriptionRepository subscriptions;
    private final WebhookDeliveryRepository deliveries;
    private final WebhookService webhooks;
    private final DepositorRepository depositors;
    private final SecureRandom random = new SecureRandom();

    public IntegrationController(ApiKeyRepository apiKeys, WebhookSubscriptionRepository subscriptions,
                                 WebhookDeliveryRepository deliveries, WebhookService webhooks,
                                 DepositorRepository depositors) {
        this.apiKeys = apiKeys;
        this.subscriptions = subscriptions;
        this.deliveries = deliveries;
        this.webhooks = webhooks;
        this.depositors = depositors;
    }

    private void requireAdmin() {
        JwtService.Principal principal = RakvelAuthFilter.current();
        if (!principal.hasRole(UserEntity.Role.ADMIN, UserEntity.Role.SUPERVISOR)) {
            throw ApiException.forbidden("admin_required",
                    "Integration settings are for administrators and supervisors");
        }
    }

    // ------------------------------------------------------------------ API keys

    @GetMapping("/api-keys")
    public List<Map<String, Object>> apiKeys() {
        requireAdmin();
        return apiKeys.findAll().stream().map(k -> {
            Map<String, Object> map = new LinkedHashMap<String, Object>();
            map.put("id", k.getId());
            map.put("name", k.getName());
            map.put("prefix", k.getKeyPrefix());
            map.put("scopes", k.getScopes());
            map.put("active", k.isActive());
            map.put("createdAt", k.getCreatedAt().toString());
            map.put("lastUsedAt", k.getLastUsedAt() == null ? null : k.getLastUsedAt().toString());
            depositors.findById(k.getDepositorId()).ifPresent(d -> map.put("depositorName", d.getName()));
            return map;
        }).toList();
    }

    /** Creates a key; the full value is returned exactly once. */
    @PostMapping("/api-keys")
    public Map<String, Object> createApiKey(@Valid @RequestBody Dtos.ApiKeyIn body) {
        requireAdmin();
        for (String scope : body.scopes()) {
            if (!SCOPES.contains(scope)) {
                throw ApiException.badRequest("invalid_scope",
                        "Valid scopes: " + String.join(", ", SCOPES));
            }
        }
        if (body.depositorId() == null) {
            throw ApiException.badRequest("depositor_required",
                    "Integration keys act on behalf of one depositor");
        }
        DepositorEntity depositor = depositors.findById(body.depositorId())
                .orElseThrow(() -> ApiException.notFound("depositor_not_found", "Depositor not found"));
        String key = "rkvl_" + randomString(32);
        ApiKeyEntity entity = new ApiKeyEntity();
        entity.setName(body.name());
        entity.setKeyHash(RakvelAuthFilter.sha256(key));
        entity.setKeyPrefix(key.substring(0, 12));
        entity.setScopes(new LinkedHashSet<>(body.scopes()));
        entity.setDepositorId(body.depositorId());
        apiKeys.save(entity);
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("id", entity.getId());
        result.put("key", key);
        result.put("warning", "Store this key now; it will not be shown again");
        return result;
    }

    @PatchMapping("/api-keys/{id}")
    public Map<String, Object> toggleApiKey(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        requireAdmin();
        ApiKeyEntity key = apiKeys.findById(id)
                .orElseThrow(() -> ApiException.notFound("key_not_found", "API key not found"));
        if (body.containsKey("active")) key.setActive(Boolean.parseBoolean(String.valueOf(body.get("active"))));
        apiKeys.save(key);
        return Map.of("id", key.getId(), "active", key.isActive());
    }

    private String randomString(int length) {
        String alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(alphabet.charAt(random.nextInt(alphabet.length())));
        }
        return sb.toString();
    }

    // ------------------------------------------------------------------ webhooks

    @GetMapping("/webhooks")
    public List<Map<String, Object>> webhooks() {
        requireAdmin();
        return subscriptions.findAll().stream().map(s -> {
            Map<String, Object> map = new LinkedHashMap<String, Object>();
            map.put("id", s.getId());
            map.put("url", s.getUrl());
            map.put("events", s.getEvents());
            map.put("active", s.isActive());
            map.put("createdAt", s.getCreatedAt().toString());
            if (s.getDepositorId() != null) {
                depositors.findById(s.getDepositorId()).ifPresent(d -> map.put("depositorName", d.getName()));
            }
            return map;
        }).toList();
    }

    /** Creates the subscription and returns the signing secret once. */
    @PostMapping("/webhooks")
    public Map<String, Object> createWebhook(@Valid @RequestBody Dtos.WebhookIn body) {
        requireAdmin();
        for (String event : body.events()) {
            if (!WebhookService.EVENTS.contains(event)) {
                throw ApiException.badRequest("invalid_event",
                        "Valid events: " + String.join(", ", WebhookService.EVENTS));
            }
        }
        WebhookSubscriptionEntity sub = new WebhookSubscriptionEntity();
        sub.setUrl(body.url());
        sub.setEvents(new LinkedHashSet<>(body.events()));
        sub.setSecret("whsec_" + randomString(32));
        sub.setDepositorId(body.depositorId());
        subscriptions.save(sub);
        Map<String, Object> result = new LinkedHashMap<String, Object>();
        result.put("id", sub.getId());
        result.put("secret", sub.getSecret());
        result.put("warning", "Store this secret now; it will not be shown again");
        return result;
    }

    @PatchMapping("/webhooks/{id}")
    public Map<String, Object> toggleWebhook(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        requireAdmin();
        WebhookSubscriptionEntity sub = subscriptions.findById(id)
                .orElseThrow(() -> ApiException.notFound("webhook_not_found", "Webhook not found"));
        if (body.containsKey("active")) sub.setActive(Boolean.parseBoolean(String.valueOf(body.get("active"))));
        subscriptions.save(sub);
        return Map.of("id", sub.getId(), "active", sub.isActive());
    }

    @GetMapping("/deliveries")
    public Map<String, Object> deliveries(@RequestParam(required = false) Long subscriptionId) {
        requireAdmin();
        return webhooks.deliveryLog(subscriptionId);
    }

    @PostMapping("/deliveries/process")
    public Map<String, Object> processDeliveries() {
        requireAdmin();
        int processed = webhooks.processPending();
        return Map.of("processed", processed);
    }

    /** HMAC verification example value for the interface. */
    @GetMapping("/hmac-example")
    public Map<String, Object> hmacExample() {
        requireAdmin();
        String body = "{\"event\":\"example\"}";
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        String secret = "whsec_example";
        return Map.of(
                "payload", body,
                "timestamp", timestamp,
                "signature", HmacService.signature(secret, timestamp, body),
                "howToVerify", "signature = HMAC-SHA256(secret, timestamp + \".\" + rawBody), "
                        + "compared with the X-Rakvel-Signature header");
    }
}
