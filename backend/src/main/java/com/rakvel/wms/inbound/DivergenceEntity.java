package com.rakvel.wms.inbound;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

/** Shortage, overage or damage found during receipt; damage goes to quarantine. */
@Entity
@Table(name = "divergences")
public class DivergenceEntity {

    public enum Type { SHORT, OVER, DAMAGE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "receipt_id")
    private ReceiptEntity receipt;

    @ManyToOne(optional = false)
    @JoinColumn(name = "asn_item_id")
    private AsnItemEntity asnItem;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Type type;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal qty;

    @Column(nullable = false, length = 300)
    private String reason;

    @Column(nullable = false)
    private boolean quarantine = false;

    @Column(nullable = false)
    private Instant at = Instant.now();

    public Long getId() { return id; }
    public ReceiptEntity getReceipt() { return receipt; }
    public void setReceipt(ReceiptEntity receipt) { this.receipt = receipt; }
    public AsnItemEntity getAsnItem() { return asnItem; }
    public void setAsnItem(AsnItemEntity asnItem) { this.asnItem = asnItem; }
    public Type getType() { return type; }
    public void setType(Type type) { this.type = type; }
    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public boolean isQuarantine() { return quarantine; }
    public void setQuarantine(boolean quarantine) { this.quarantine = quarantine; }
    public Instant getAt() { return at; }
}
