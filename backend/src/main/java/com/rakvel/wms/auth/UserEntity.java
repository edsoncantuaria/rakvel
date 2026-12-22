package com.rakvel.wms.auth;

import jakarta.persistence.*;

@Entity
@Table(name = "users")
public class UserEntity {

    public enum Role { ADMIN, SUPERVISOR, OPERATOR, FINANCE, DEPOSITOR }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    /** For DEPOSITOR users: the only depositor this account can see. */
    private Long depositorId;

    @Column(nullable = false)
    private boolean active = true;

    private java.time.Instant createdAt = java.time.Instant.now();

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public Long getDepositorId() { return depositorId; }
    public void setDepositorId(Long depositorId) { this.depositorId = depositorId; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public java.time.Instant getCreatedAt() { return createdAt; }
}
