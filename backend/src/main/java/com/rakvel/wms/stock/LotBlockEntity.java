package com.rakvel.wms.stock;

import jakarta.persistence.*;

import java.time.Instant;

/** Recall / quality block for a SKU lot: reserved stock is removed from allocation. */
@Entity
@Table(name = "lot_blocks")
public class LotBlockEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long skuId;

    @Column(nullable = false, length = 40)
    private String lotCode;

    @Column(nullable = false, length = 300)
    private String reason;

    @Column(nullable = false)
    private String blockedBy;

    @Column(nullable = false)
    private Instant blockedAt = Instant.now();

    private Instant unblockedAt;
    private String unblockedBy;

    @Column(nullable = false)
    private boolean active = true;

    public Long getId() { return id; }
    public Long getSkuId() { return skuId; }
    public void setSkuId(Long skuId) { this.skuId = skuId; }
    public String getLotCode() { return lotCode; }
    public void setLotCode(String lotCode) { this.lotCode = lotCode; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public String getBlockedBy() { return blockedBy; }
    public void setBlockedBy(String blockedBy) { this.blockedBy = blockedBy; }
    public Instant getBlockedAt() { return blockedAt; }
    public Instant getUnblockedAt() { return unblockedAt; }
    public void setUnblockedAt(Instant unblockedAt) { this.unblockedAt = unblockedAt; }
    public String getUnblockedBy() { return unblockedBy; }
    public void setUnblockedBy(String unblockedBy) { this.unblockedBy = unblockedBy; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
