package com.rakvel.wms.stock;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "stocks")
public class StockEntity {

    public enum StockStatus { AVAILABLE, RESERVED, QUARANTINE, DAMAGED, BLOCKED, RECEIVING }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long warehouseId;

    @Column(nullable = false)
    private Long depositorId;

    @Column(nullable = false)
    private Long skuId;

    @Column(nullable = false, length = 40)
    private String locationCode;

    private String lotCode;

    private LocalDate expiryDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StockStatus status = StockStatus.AVAILABLE;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal qty = BigDecimal.ZERO;

    @Column(nullable = false, precision = 14, scale = 4)
    private BigDecimal pallets = BigDecimal.ZERO;

    @Column(name = "volume_m3", nullable = false, precision = 14, scale = 4)
    private BigDecimal volumeM3 = BigDecimal.ZERO;

    private LocalDate createdAt = LocalDate.now();

    public Long getId() { return id; }
    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long warehouseId) { this.warehouseId = warehouseId; }
    public Long getDepositorId() { return depositorId; }
    public void setDepositorId(Long depositorId) { this.depositorId = depositorId; }
    public Long getSkuId() { return skuId; }
    public void setSkuId(Long skuId) { this.skuId = skuId; }
    public String getLocationCode() { return locationCode; }
    public void setLocationCode(String locationCode) { this.locationCode = locationCode; }
    public String getLotCode() { return lotCode; }
    public void setLotCode(String lotCode) { this.lotCode = lotCode; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public StockStatus getStatus() { return status; }
    public void setStatus(StockEntity.StockStatus status) { this.status = status; }
    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }
    public BigDecimal getPallets() { return pallets; }
    public void setPallets(BigDecimal pallets) { this.pallets = pallets; }
    public BigDecimal getVolumeM3() { return volumeM3; }
    public void setVolumeM3(BigDecimal volumeM3) { this.volumeM3 = volumeM3; }
    public LocalDate getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDate createdAt) { this.createdAt = createdAt; }
}
