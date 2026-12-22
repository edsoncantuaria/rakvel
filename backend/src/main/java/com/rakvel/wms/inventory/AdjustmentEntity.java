package com.rakvel.wms.inventory;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

/** Approved stock correction with mandatory reason and full audit trail. */
@Entity
@Table(name = "adjustments")
public class AdjustmentEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "task_id")
    private CountTaskEntity task;

    @Column(nullable = false)
    private Long skuId;

    private String lotCode;

    @Column(nullable = false, length = 40)
    private String locationCode;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal systemQty;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal countedQty;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal diff;

    @Column(nullable = false, length = 300)
    private String reason;

    @Column(nullable = false)
    private String approvedBy;

    @Column(nullable = false)
    private Instant approvedAt = Instant.now();

    public Long getId() { return id; }
    public CountTaskEntity getTask() { return task; }
    public void setTask(CountTaskEntity task) { this.task = task; }
    public Long getSkuId() { return skuId; }
    public void setSkuId(Long skuId) { this.skuId = skuId; }
    public String getLotCode() { return lotCode; }
    public void setLotCode(String lotCode) { this.lotCode = lotCode; }
    public String getLocationCode() { return locationCode; }
    public void setLocationCode(String locationCode) { this.locationCode = locationCode; }
    public BigDecimal getSystemQty() { return systemQty; }
    public void setSystemQty(BigDecimal systemQty) { this.systemQty = systemQty; }
    public BigDecimal getCountedQty() { return countedQty; }
    public void setCountedQty(BigDecimal countedQty) { this.countedQty = countedQty; }
    public BigDecimal getDiff() { return diff; }
    public void setDiff(BigDecimal diff) { this.diff = diff; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String approvedBy) { this.approvedBy = approvedBy; }
    public Instant getApprovedAt() { return approvedAt; }
}
