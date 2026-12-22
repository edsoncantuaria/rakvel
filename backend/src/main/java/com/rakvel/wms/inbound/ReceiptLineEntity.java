package com.rakvel.wms.inbound;

import com.rakvel.wms.master.SkuEntity;
import com.rakvel.wms.master.SkuRepository;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** One scanned confirmation of an ASN line during receipt. */
@Entity
@Table(name = "receipt_lines")
public class ReceiptLineEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "receipt_id")
    private ReceiptEntity receipt;

    @ManyToOne(optional = false)
    @JoinColumn(name = "asn_item_id")
    private AsnItemEntity asnItem;

    @ManyToOne(optional = false)
    @JoinColumn(name = "sku_id")
    private SkuEntity sku;

    private String lotCode;
    private LocalDate expiryDate;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal qtyGood;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal qtyDamaged = BigDecimal.ZERO;

    @Column(nullable = false)
    private String scannedBy;

    @Column(nullable = false)
    private Instant scannedAt = Instant.now();

    public Long getId() { return id; }
    public ReceiptEntity getReceipt() { return receipt; }
    public void setReceipt(ReceiptEntity receipt) { this.receipt = receipt; }
    public AsnItemEntity getAsnItem() { return asnItem; }
    public void setAsnItem(AsnItemEntity asnItem) { this.asnItem = asnItem; }
    public SkuEntity getSku() { return sku; }
    public void setSku(SkuEntity sku) { this.sku = sku; }
    public String getLotCode() { return lotCode; }
    public void setLotCode(String lotCode) { this.lotCode = lotCode; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public BigDecimal getQtyGood() { return qtyGood; }
    public void setQtyGood(BigDecimal qtyGood) { this.qtyGood = qtyGood; }
    public BigDecimal getQtyDamaged() { return qtyDamaged; }
    public void setQtyDamaged(BigDecimal qtyDamaged) { this.qtyDamaged = qtyDamaged; }
    public String getScannedBy() { return scannedBy; }
    public void setScannedBy(String scannedBy) { this.scannedBy = scannedBy; }
    public Instant getScannedAt() { return scannedAt; }
}
