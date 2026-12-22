package com.rakvel.wms.billing;

import com.rakvel.wms.master.DepositorEntity;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Extra handling / VAS service entered manually and billed per unit. */
@Entity
@Table(name = "service_entries")
public class ServiceEntryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "depositor_id")
    private DepositorEntity depositor;

    @Column(name = "service_day", nullable = false)
    private LocalDate day;

    @Column(nullable = false, length = 80)
    private String description;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal qty;

    @Column(nullable = false)
    private String createdBy;

    private Instant createdAt = Instant.now();

    /** Set when the service has already been billed (prevents double billing). */
    private Long invoiceId;

    public Long getId() { return id; }
    public DepositorEntity getDepositor() { return depositor; }
    public void setDepositor(DepositorEntity depositor) { this.depositor = depositor; }
    public LocalDate getDay() { return day; }
    public void setDay(LocalDate day) { this.day = day; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Long getInvoiceId() { return invoiceId; }
    public void setInvoiceId(Long invoiceId) { this.invoiceId = invoiceId; }
}
