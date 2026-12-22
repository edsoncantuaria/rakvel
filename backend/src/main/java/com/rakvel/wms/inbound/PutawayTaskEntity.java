package com.rakvel.wms.inbound;

import com.rakvel.wms.master.SkuEntity;
import com.rakvel.wms.master.SkuRepository;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Putaway driven task: a suggested address the operator confirms by reading it. */
@Entity
@Table(name = "putaway_tasks")
public class PutawayTaskEntity {

    public enum Status { PENDING, DONE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "receipt_id")
    private ReceiptEntity receipt;

    @ManyToOne(optional = false)
    @JoinColumn(name = "sku_id")
    private SkuEntity sku;

    private String lotCode;
    private LocalDate expiryDate;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal qty;

    @Column(nullable = false, length = 40)
    private String fromLocation;

    /** Suggested by the directed putaway engine; may be replaced by the operator. */
    @Column(nullable = false, length = 40)
    private String suggestedLocation;

    private String confirmedLocation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status = Status.PENDING;

    private Instant createdAt = Instant.now();
    private Instant doneAt;
    private String doneBy;

    public Long getId() { return id; }
    public ReceiptEntity getReceipt() { return receipt; }
    public void setReceipt(ReceiptEntity receipt) { this.receipt = receipt; }
    public SkuEntity getSku() { return sku; }
    public void setSku(SkuEntity sku) { this.sku = sku; }
    public String getLotCode() { return lotCode; }
    public void setLotCode(String lotCode) { this.lotCode = lotCode; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }
    public String getFromLocation() { return fromLocation; }
    public void setFromLocation(String fromLocation) { this.fromLocation = fromLocation; }
    public String getSuggestedLocation() { return suggestedLocation; }
    public void setSuggestedLocation(String suggestedLocation) { this.suggestedLocation = suggestedLocation; }
    public String getConfirmedLocation() { return confirmedLocation; }
    public void setConfirmedLocation(String confirmedLocation) { this.confirmedLocation = confirmedLocation; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDoneAt() { return doneAt; }
    public void setDoneAt(Instant doneAt) { this.doneAt = doneAt; }
    public String getDoneBy() { return doneBy; }
    public void setDoneBy(String doneBy) { this.doneBy = doneBy; }
}
