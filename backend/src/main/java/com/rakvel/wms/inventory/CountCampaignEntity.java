package com.rakvel.wms.inventory;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "count_campaigns")
public class CountCampaignEntity {

    public enum ScopeType { ZONE, LOCATION, ABC }
    public enum Status { OPEN, CLOSED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String code;

    @Column(nullable = false)
    private Long warehouseId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ScopeType scopeType;

    /** Zone code, address code or ABC class depending on the scope. */
    @Column(nullable = false, length = 40)
    private String scopeValue;

    /** Divergence above this percentage triggers an automatic recount. */
    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal tolerancePct = new BigDecimal("2");

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status = Status.OPEN;

    @Column(nullable = false)
    private String createdBy;

    private Instant createdAt = Instant.now();
    private Instant closedAt;

    @OneToMany(mappedBy = "campaign", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CountTaskEntity> tasks = new ArrayList<>();

    public Long getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long warehouseId) { this.warehouseId = warehouseId; }
    public ScopeType getScopeType() { return scopeType; }
    public void setScopeType(ScopeType scopeType) { this.scopeType = scopeType; }
    public String getScopeValue() { return scopeValue; }
    public void setScopeValue(String scopeValue) { this.scopeValue = scopeValue; }
    public BigDecimal getTolerancePct() { return tolerancePct; }
    public void setTolerancePct(BigDecimal tolerancePct) { this.tolerancePct = tolerancePct; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getClosedAt() { return closedAt; }
    public void setClosedAt(Instant closedAt) { this.closedAt = closedAt; }
    public List<CountTaskEntity> getTasks() { return tasks; }
    public void setTasks(List<CountTaskEntity> tasks) { this.tasks = tasks; }
}
