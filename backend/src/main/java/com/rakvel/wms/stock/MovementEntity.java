package com.rakvel.wms.stock;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Kardex: every stock movement, complete audit history per SKU/lot. */
@Entity
@Table(name = "movements")
public class MovementEntity {

    public enum MovementType {
        RECEIPT, PUTAWAY, TRANSFER, PICK, SHIP, ADJUST_IN, ADJUST_OUT, BLOCK, UNBLOCK, QUARANTINE, RELEASE
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long warehouseId;

    @Column(nullable = false)
    private Long depositorId;

    @Column(nullable = false)
    private Long skuId;

    private String lotCode;
    private LocalDate expiryDate;

    private String fromLocation;
    private String toLocation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MovementType type;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal qty;

    @Column(nullable = false, precision = 14, scale = 4)
    private BigDecimal pallets = BigDecimal.ZERO;

    @Column(name = "volume_m3", nullable = false, precision = 14, scale = 4)
    private BigDecimal volumeM3 = BigDecimal.ZERO;

    private Long orderId;
    private String reference;
    private String actor;

    @Column(nullable = false)
    private Instant at = Instant.now();

    @Column(length = 500)
    private String note;

    public Long getId() { return id; }
    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long warehouseId) { this.warehouseId = warehouseId; }
    public Long getDepositorId() { return depositorId; }
    public void setDepositorId(Long depositorId) { this.depositorId = depositorId; }
    public Long getSkuId() { return skuId; }
    public void setSkuId(Long skuId) { this.skuId = skuId; }
    public String getLotCode() { return lotCode; }
    public void setLotCode(String lotCode) { this.lotCode = lotCode; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public String getFromLocation() { return fromLocation; }
    public void setFromLocation(String fromLocation) { this.fromLocation = fromLocation; }
    public String getToLocation() { return toLocation; }
    public void setToLocation(String toLocation) { this.toLocation = toLocation; }
    public MovementType getType() { return type; }
    public void setType(MovementType type) { this.type = type; }
    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }
    public BigDecimal getPallets() { return pallets; }
    public void setPallets(BigDecimal pallets) { this.pallets = pallets; }
    public BigDecimal getVolumeM3() { return volumeM3; }
    public void setVolumeM3(BigDecimal volumeM3) { this.volumeM3 = volumeM3; }
    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }
    public String getActor() { return actor; }
    public void setActor(String actor) { this.actor = actor; }
    public Instant getAt() { return at; }
    public void setAt(Instant at) { this.at = at; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
