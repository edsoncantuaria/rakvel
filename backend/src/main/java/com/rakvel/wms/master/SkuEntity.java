package com.rakvel.wms.master;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "skus")
public class SkuEntity {

    /** Thermal range the product must be kept in; null = ambient. */
    @Embeddable
    public static class ThermalRange {
        @Column(name = "temp_min_c", precision = 6, scale = 1)
        private BigDecimal tempMinC;
        @Column(name = "temp_max_c", precision = 6, scale = 1)
        private BigDecimal tempMaxC;

        public BigDecimal getTempMinC() { return tempMinC; }
        public void setTempMinC(BigDecimal tempMinC) { this.tempMinC = tempMinC; }
        public BigDecimal getTempMaxC() { return tempMaxC; }
        public void setTempMaxC(BigDecimal tempMaxC) { this.tempMaxC = tempMaxC; }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "depositor_id")
    private DepositorEntity depositor;

    @Column(nullable = false, length = 40)
    private String code;

    @Column(nullable = false)
    private String description;

    /** GTIN/EAN-8/12/13/14, digit-checked. */
    @Column(length = 20)
    private String ean;

    @Column(nullable = false, length = 12)
    private String unit;

    @Column(name = "unit_weight_kg", nullable = false, precision = 12, scale = 4)
    private BigDecimal unitWeightKg = BigDecimal.ONE;

    @Column(name = "unit_volume_m3", nullable = false, precision = 12, scale = 6)
    private BigDecimal unitVolumeM3 = new BigDecimal("0.01");

    /** Pallet equivalents per unit (1.0 = one full pallet). */
    @Column(name = "pallet_factor", nullable = false, precision = 10, scale = 4)
    private BigDecimal palletFactor = new BigDecimal("0.01");

    @Column(nullable = false)
    private boolean lotControlled = false;

    @Column(nullable = false)
    private boolean expiryControlled = false;

    @Embedded
    private ThermalRange thermalRange = new ThermalRange();

    @Column(nullable = false)
    private int minStock = 0;

    /** Calculated ABC curve classification, recomputed from outbound history. */
    @Column(length = 1)
    private String abcClass;

    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public DepositorEntity getDepositor() { return depositor; }
    public void setDepositor(DepositorEntity depositor) { this.depositor = depositor; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getEan() { return ean; }
    public void setEan(String ean) { this.ean = ean; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public BigDecimal getUnitWeightKg() { return unitWeightKg; }
    public void setUnitWeightKg(BigDecimal unitWeightKg) { this.unitWeightKg = unitWeightKg; }
    public BigDecimal getUnitVolumeM3() { return unitVolumeM3; }
    public void setUnitVolumeM3(BigDecimal unitVolumeM3) { this.unitVolumeM3 = unitVolumeM3; }
    public BigDecimal getPalletFactor() { return palletFactor; }
    public void setPalletFactor(BigDecimal palletFactor) { this.palletFactor = palletFactor; }
    public boolean isLotControlled() { return lotControlled; }
    public void setLotControlled(boolean lotControlled) { this.lotControlled = lotControlled; }
    public boolean isExpiryControlled() { return expiryControlled; }
    public void setExpiryControlled(boolean expiryControlled) { this.expiryControlled = expiryControlled; }
    public ThermalRange getThermalRange() {
        if (thermalRange == null) {
            thermalRange = new ThermalRange();
        }
        return thermalRange;
    }
    public void setThermalRange(ThermalRange thermalRange) { this.thermalRange = thermalRange; }
    public int getMinStock() { return minStock; }
    public void setMinStock(int minStock) { this.minStock = minStock; }
    public String getAbcClass() { return abcClass; }
    public void setAbcClass(String abcClass) { this.abcClass = abcClass; }
    public Instant getCreatedAt() { return createdAt; }
}
