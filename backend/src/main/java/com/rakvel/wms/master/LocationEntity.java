package com.rakvel.wms.master;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "locations")
public class LocationEntity {

    public enum LocType { PALLET, SHELF, FLOOR }
    public enum LocStatus { FREE, OCCUPIED, BLOCKED, INVENTORY }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "warehouse_id")
    private WarehouseEntity warehouse;

    @ManyToOne(optional = false)
    @JoinColumn(name = "zone_id")
    private ZoneEntity zone;

    /** Hierarchical, human-readable address: SP1-R03-P02-N1-A */
    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 8)
    private String street;

    @Column(nullable = false, length = 8)
    private String building;

    @Column(nullable = false, length = 8)
    private String level;

    @Column(nullable = false, length = 8)
    private String position;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LocType type = LocType.PALLET;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LocStatus status = LocStatus.FREE;

    @Column(name = "max_weight_kg", nullable = false, precision = 12, scale = 2)
    private BigDecimal maxWeightKg = new BigDecimal("1000");

    @Column(name = "max_volume_m3", nullable = false, precision = 12, scale = 3)
    private BigDecimal maxVolumeM3 = new BigDecimal("2");

    /** Temperature range this position can hold (null = ambient). */
    @Column(name = "temp_min_c", precision = 6, scale = 1)
    private BigDecimal tempMinC;

    @Column(name = "temp_max_c", precision = 6, scale = 1)
    private BigDecimal tempMaxC;

    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public WarehouseEntity getWarehouse() { return warehouse; }
    public void setWarehouse(WarehouseEntity warehouse) { this.warehouse = warehouse; }
    public ZoneEntity getZone() { return zone; }
    public void setZone(ZoneEntity zone) { this.zone = zone; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getStreet() { return street; }
    public void setStreet(String street) { this.street = street; }
    public String getBuilding() { return building; }
    public void setBuilding(String building) { this.building = building; }
    public String getLevel() { return level; }
    public void setLevel(String level) { this.level = level; }
    public String getPosition() { return position; }
    public void setPosition(String position) { this.position = position; }
    public LocType getType() { return type; }
    public void setType(LocType type) { this.type = type; }
    public LocStatus getStatus() { return status; }
    public void setStatus(LocStatus status) { this.status = status; }
    public BigDecimal getMaxWeightKg() { return maxWeightKg; }
    public void setMaxWeightKg(BigDecimal maxWeightKg) { this.maxWeightKg = maxWeightKg; }
    public BigDecimal getMaxVolumeM3() { return maxVolumeM3; }
    public void setMaxVolumeM3(BigDecimal maxVolumeM3) { this.maxVolumeM3 = maxVolumeM3; }
    public BigDecimal getTempMinC() { return tempMinC; }
    public void setTempMinC(BigDecimal tempMinC) { this.tempMinC = tempMinC; }
    public BigDecimal getTempMaxC() { return tempMaxC; }
    public void setTempMaxC(BigDecimal tempMaxC) { this.tempMaxC = tempMaxC; }
    public Instant getCreatedAt() { return createdAt; }
}
