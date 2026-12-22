package com.rakvel.wms.outbound;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "pick_tasks")
public class PickTaskEntity {

    public enum Status { PENDING, PICKED, SHORT }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "wave_id")
    private WaveEntity wave;

    @ManyToOne(optional = false)
    @JoinColumn(name = "allocation_id")
    private AllocationEntity allocation;

    /** Serpentine walk order within the wave. */
    @Column(nullable = false)
    private int pickSequence;

    @Column(nullable = false, length = 40)
    private String locationCode;

    private String lotCode;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal qty;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status = Status.PENDING;

    private BigDecimal pickedQty;
    private String pickedBy;
    private Instant pickedAt;
    private String shortReason;

    public Long getId() { return id; }
    public WaveEntity getWave() { return wave; }
    public void setWave(WaveEntity wave) { this.wave = wave; }
    public AllocationEntity getAllocation() { return allocation; }
    public void setAllocation(AllocationEntity allocation) { this.allocation = allocation; }
    public int getPickSequence() { return pickSequence; }
    public void setPickSequence(int pickSequence) { this.pickSequence = pickSequence; }
    public String getLocationCode() { return locationCode; }
    public void setLocationCode(String locationCode) { this.locationCode = locationCode; }
    public String getLotCode() { return lotCode; }
    public void setLotCode(String lotCode) { this.lotCode = lotCode; }
    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public BigDecimal getPickedQty() { return pickedQty; }
    public void setPickedQty(BigDecimal pickedQty) { this.pickedQty = pickedQty; }
    public String getPickedBy() { return pickedBy; }
    public void setPickedBy(String pickedBy) { this.pickedBy = pickedBy; }
    public Instant getPickedAt() { return pickedAt; }
    public void setPickedAt(Instant pickedAt) { this.pickedAt = pickedAt; }
    public String getShortReason() { return shortReason; }
    public void setShortReason(String shortReason) { this.shortReason = shortReason; }
}
