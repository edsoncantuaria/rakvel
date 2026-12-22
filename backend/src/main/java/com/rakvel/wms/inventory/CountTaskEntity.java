package com.rakvel.wms.inventory;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "count_tasks")
public class CountTaskEntity {

    public enum Status { PENDING, COUNTED, DIVERGENT, RECOUNT, ADJUSTED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "campaign_id")
    private CountCampaignEntity campaign;

    @Column(nullable = false, length = 40)
    private String locationCode;

    @Column(nullable = false)
    private Long skuId;

    private String lotCode;

    /** Hidden from the counter until counted (blind count). */
    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal systemQty;

    private BigDecimal countedQty;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status = Status.PENDING;

    private int attempt = 1;

    private String countedBy;
    private Instant countedAt;

    public Long getId() { return id; }
    public CountCampaignEntity getCampaign() { return campaign; }
    public void setCampaign(CountCampaignEntity campaign) { this.campaign = campaign; }
    public String getLocationCode() { return locationCode; }
    public void setLocationCode(String locationCode) { this.locationCode = locationCode; }
    public Long getSkuId() { return skuId; }
    public void setSkuId(Long skuId) { this.skuId = skuId; }
    public String getLotCode() { return lotCode; }
    public void setLotCode(String lotCode) { this.lotCode = lotCode; }
    public BigDecimal getSystemQty() { return systemQty; }
    public void setSystemQty(BigDecimal systemQty) { this.systemQty = systemQty; }
    public BigDecimal getCountedQty() { return countedQty; }
    public void setCountedQty(BigDecimal countedQty) { this.countedQty = countedQty; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public int getAttempt() { return attempt; }
    public void setAttempt(int attempt) { this.attempt = attempt; }
    public String getCountedBy() { return countedBy; }
    public void setCountedBy(String countedBy) { this.countedBy = countedBy; }
    public Instant getCountedAt() { return countedAt; }
    public void setCountedAt(Instant countedAt) { this.countedAt = countedAt; }
}
