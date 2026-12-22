package com.rakvel.wms.stock;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Daily occupancy snapshot used for pallet-day and m3-day billing. */
@Entity
@Table(name = "occupancy_daily",
        uniqueConstraints = @UniqueConstraint(columnNames = {"occupancy_day", "warehouse_id", "depositor_id"}))
public class OccupancyDailyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "occupancy_day", nullable = false)
    private LocalDate day;

    @Column(nullable = false)
    private Long warehouseId;

    @Column(nullable = false)
    private Long depositorId;

    @Column(nullable = false, precision = 14, scale = 4)
    private BigDecimal pallets = BigDecimal.ZERO;

    @Column(name = "volume_m3", nullable = false, precision = 14, scale = 4)
    private BigDecimal volumeM3 = BigDecimal.ZERO;

    public Long getId() { return id; }
    public LocalDate getDay() { return day; }
    public void setDay(LocalDate day) { this.day = day; }
    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long warehouseId) { this.warehouseId = warehouseId; }
    public Long getDepositorId() { return depositorId; }
    public void setDepositorId(Long depositorId) { this.depositorId = depositorId; }
    public BigDecimal getPallets() { return pallets; }
    public void setPallets(BigDecimal pallets) { this.pallets = pallets; }
    public BigDecimal getVolumeM3() { return volumeM3; }
    public void setVolumeM3(BigDecimal volumeM3) { this.volumeM3 = volumeM3; }
}
