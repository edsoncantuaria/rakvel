package com.rakvel.wms.outbound;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "waves")
public class WaveEntity {

    public enum Status { OPEN, RELEASED, IN_PROGRESS, DONE, CANCELED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String code;

    @Column(nullable = false)
    private Long warehouseId;

    /** Selection criteria snapshot shown in the interface. */
    @Column(length = 300)
    private String criteria;

    private String carrierFilter;
    private Instant windowFrom;
    private Instant windowTo;
    private String priorityFilter;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private Status status = Status.OPEN;

    private Instant createdAt = Instant.now();
    private Instant releasedAt;
    private Instant doneAt;

    /** FEFO (earliest expiry) or FIFO (earliest receipt). */
    @Column(nullable = false, length = 10)
    private String allocationRule = "FEFO";

    public Long getId() { return id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long warehouseId) { this.warehouseId = warehouseId; }
    public String getCriteria() { return criteria; }
    public void setCriteria(String criteria) { this.criteria = criteria; }
    public String getCarrierFilter() { return carrierFilter; }
    public void setCarrierFilter(String carrierFilter) { this.carrierFilter = carrierFilter; }
    public Instant getWindowFrom() { return windowFrom; }
    public void setWindowFrom(Instant windowFrom) { this.windowFrom = windowFrom; }
    public Instant getWindowTo() { return windowTo; }
    public void setWindowTo(Instant windowTo) { this.windowTo = windowTo; }
    public String getPriorityFilter() { return priorityFilter; }
    public void setPriorityFilter(String priorityFilter) { this.priorityFilter = priorityFilter; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReleasedAt() { return releasedAt; }
    public void setReleasedAt(Instant releasedAt) { this.releasedAt = releasedAt; }
    public Instant getDoneAt() { return doneAt; }
    public void setDoneAt(Instant doneAt) { this.doneAt = doneAt; }
    public String getAllocationRule() { return allocationRule; }
    public void setAllocationRule(String allocationRule) { this.allocationRule = allocationRule; }
}
