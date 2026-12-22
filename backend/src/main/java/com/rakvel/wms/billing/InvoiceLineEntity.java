package com.rakvel.wms.billing;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "invoice_lines")
public class InvoiceLineEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "invoice_id")
    private InvoiceEntity invoice;

    /** Tariff service or "MINIMUM" for the monthly floor adjustment. */
    @Column(nullable = false, length = 30)
    private String service;

    @Column(nullable = false, length = 300)
    private String description;

    @Column(nullable = false, precision = 16, scale = 4)
    private BigDecimal qty;

    @Column(nullable = false, precision = 14, scale = 4)
    private BigDecimal unitPrice;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    /** Line-by-line calculation memory shown in the preview and invoice. */
    @Column(nullable = false, length = 500)
    private String calcDetail;

    public Long getId() { return id; }
    public InvoiceEntity getInvoice() { return invoice; }
    public void setInvoice(InvoiceEntity invoice) { this.invoice = invoice; }
    public String getService() { return service; }
    public void setService(String service) { this.service = service; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCalcDetail() { return calcDetail; }
    public void setCalcDetail(String calcDetail) { this.calcDetail = calcDetail; }
}
