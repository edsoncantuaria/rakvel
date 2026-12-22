package com.rakvel.wms.integration;

import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Fires outbound webhooks for subscribed depositors: signed with
 * HMAC-SHA256 (X-Rakvel-Signature + X-Rakvel-Timestamp), retried with
 * exponential backoff (1m, 5m, 15m, 60m), full delivery log.
 */
@Service
public class WebhookService {

    public static final Set<String> EVENTS = Set.of(
            "asn.received", "order.shipped", "invoice.issued", "stock.expiring");

    /** Backoff between attempts in seconds. */
    static final long[] BACKOFF = {60, 300, 900, 3600};
    static final int MAX_ATTEMPTS = 5;

    private final WebhookSubscriptionRepository subscriptions;
    private final WebhookDeliveryRepository deliveries;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();

    public WebhookService(WebhookSubscriptionRepository subscriptions,
                          WebhookDeliveryRepository deliveries) {
        this.subscriptions = subscriptions;
        this.deliveries = deliveries;
    }

    /** Enqueue the event for every active subscription listening to it. */
    public void fire(String event, Long depositorId, Object payloadBody) {
        String payload = toJson(event, depositorId, payloadBody);
        for (WebhookSubscriptionEntity sub : subscriptions.findActive(depositorId)) {
            if (!sub.getEvents().contains(event)) continue;
            WebhookDeliveryEntity d = new WebhookDeliveryEntity();
            d.setSubscription(sub);
            d.setEvent(event);
            d.setPayload(payload);
            d.setNextAttemptAt(Instant.now());
            deliveries.save(d);
        }
        // Best effort: deliver new entries immediately.
        processPending();
    }

    /** One pass over due deliveries; returns how many were processed. */
    public synchronized int processPending() {
        int processed = 0;
        for (WebhookDeliveryEntity d : deliveries.findByStatus(WebhookDeliveryEntity.Status.PENDING)) {
            if (d.getNextAttemptAt() != null && d.getNextAttemptAt().isAfter(Instant.now())) continue;
            deliver(d);
            processed++;
            if (processed >= 20) break;
        }
        return processed;
    }

    private void deliver(WebhookDeliveryEntity d) {
        d.setAttempts(d.getAttempts() + 1);
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        String signature = HmacService.signature(d.getSubscription().getSecret(), timestamp, d.getPayload());
        d.setLastSignature(signature);
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(d.getSubscription().getUrl()))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json")
                    .header("X-Rakvel-Event", d.getEvent())
                    .header("X-Rakvel-Signature", signature)
                    .header("X-Rakvel-Timestamp", timestamp)
                    .POST(HttpRequest.BodyPublishers.ofString(d.getPayload()))
                    .build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                d.setStatus(WebhookDeliveryEntity.Status.DELIVERED);
                d.setDeliveredAt(Instant.now());
                d.setLastResponse("HTTP " + response.statusCode());
            } else {
                scheduleRetry(d, "HTTP " + response.statusCode());
            }
        } catch (Exception e) {
            scheduleRetry(d, e.getMessage() == null ? "connection error" : e.getMessage());
        }
        deliveries.save(d);
    }

    private void scheduleRetry(WebhookDeliveryEntity d, String reason) {
        d.setLastResponse(reason);
        if (d.getAttempts() >= MAX_ATTEMPTS) {
            d.setStatus(WebhookDeliveryEntity.Status.FAILED);
        } else {
            long backoff = BACKOFF[Math.min(d.getAttempts() - 1, BACKOFF.length - 1)];
            d.setNextAttemptAt(Instant.now().plusSeconds(backoff));
        }
    }

    /** Retry sweep every minute. */
    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    public void retrySweep() {
        processPending();
    }

    public static String toJson(String event, Long depositorId, Object body) {
        StringBuilder sb = new StringBuilder(256);
        sb.append('{');
        sb.append("\"event\":\"").append(event).append('"');
        if (depositorId != null) {
            sb.append(",\"depositorId\":").append(depositorId);
        }
        sb.append(",\"occurredAt\":\"").append(Instant.now().toString()).append('"');
        sb.append(",\"data\":").append(com.rakvel.wms.common.JsonSupport.serialize(body));
        sb.append('}');
        return sb.toString();
    }

    public Map<String, Object> deliveryLog(Long subscriptionId) {
        List<WebhookDeliveryEntity> list = subscriptionId == null
                ? deliveries.findTop100ByOrderByCreatedAtDesc()
                : deliveries.findBySubscriptionIdOrderByCreatedAtDesc(subscriptionId);
        List<Map<String, Object>> rows = list.stream().map(d -> {
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("id", d.getId());
            row.put("subscriptionId", d.getSubscription().getId());
            row.put("url", d.getSubscription().getUrl());
            row.put("event", d.getEvent());
            row.put("status", d.getStatus().name());
            row.put("attempts", d.getAttempts());
            row.put("createdAt", d.getCreatedAt().toString());
            row.put("deliveredAt", d.getDeliveredAt() == null ? null : d.getDeliveredAt().toString());
            row.put("lastResponse", d.getLastResponse());
            row.put("lastSignature", d.getLastSignature());
            row.put("payload", d.getPayload());
            return row;
        }).toList();
        return Map.of("content", rows);
    }
}
