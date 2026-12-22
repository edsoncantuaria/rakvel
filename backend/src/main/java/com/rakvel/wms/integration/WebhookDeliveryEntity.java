package com.rakvel.wms.integration;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "webhook_deliveries")
public class WebhookDeliveryEntity {

    public enum Status { PENDING, DELIVERED, FAILED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "subscription_id")
    private WebhookSubscriptionEntity subscription;

    @Column(nullable = false, length = 50)
    private String event;

    @Column(nullable = false, length = 8000)
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status = Status.PENDING;

    @Column(nullable = false)
    private int attempts = 0;

    private Instant nextAttemptAt;

    private Instant createdAt = Instant.now();
    private Instant deliveredAt;

    @Column(length = 300)
    private String lastResponse;

    @Column(length = 200)
    private String lastSignature;

    public Long getId() { return id; }
    public WebhookSubscriptionEntity getSubscription() { return subscription; }
    public void setSubscription(WebhookSubscriptionEntity subscription) { this.subscription = subscription; }
    public String getEvent() { return event; }
    public void setEvent(String event) { this.event = event; }
    public String getPayload() { return payload; }
    public void setPayload(String payload) { this.payload = payload; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public int getAttempts() { return attempts; }
    public void setAttempts(int attempts) { this.attempts = attempts; }
    public Instant getNextAttemptAt() { return nextAttemptAt; }
    public void setNextAttemptAt(Instant nextAttemptAt) { this.nextAttemptAt = nextAttemptAt; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(Instant deliveredAt) { this.deliveredAt = deliveredAt; }
    public String getLastResponse() { return lastResponse; }
    public void setLastResponse(String lastResponse) { this.lastResponse = lastResponse; }
    public String getLastSignature() { return lastSignature; }
    public void setLastSignature(String lastSignature) { this.lastSignature = lastSignature; }
}
