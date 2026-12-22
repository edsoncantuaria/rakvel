package com.rakvel.wms.auth;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;

@Entity
@Table(name = "api_keys")
public class ApiKeyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    /** Full key is shown once at creation; only a SHA-256 hash is stored. */
    @Column(nullable = false, length = 64, unique = true)
    private String keyHash;

    /** Short human prefix stored in clear for identification (first 12 chars). */
    @Column(nullable = false)
    private String keyPrefix;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "api_key_scopes", joinColumns = @JoinColumn(name = "api_key_id"))
    @Column(name = "scope")
    private Set<String> scopes = new LinkedHashSet<>();

    /** Bound depositor: integrations act on behalf of this depositor. */
    @Column(nullable = false)
    private Long depositorId;

    @Column(nullable = false)
    private boolean active = true;

    private Instant createdAt = Instant.now();
    private Instant lastUsedAt;

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getKeyHash() { return keyHash; }
    public void setKeyHash(String keyHash) { this.keyHash = keyHash; }
    public String getKeyPrefix() { return keyPrefix; }
    public void setKeyPrefix(String keyPrefix) { this.keyPrefix = keyPrefix; }
    public Set<String> getScopes() { return scopes; }
    public void setScopes(Set<String> scopes) { this.scopes = scopes; }
    public Long getDepositorId() { return depositorId; }
    public void setDepositorId(Long depositorId) { this.depositorId = depositorId; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastUsedAt() { return lastUsedAt; }
    public void setLastUsedAt(Instant lastUsedAt) { this.lastUsedAt = lastUsedAt; }
}
