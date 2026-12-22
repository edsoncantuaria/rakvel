package com.rakvel.wms.inbound;

import com.rakvel.wms.master.SkuEntity;
import com.rakvel.wms.master.SkuRepository;
import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "asn_items")
public class AsnItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "asn_id")
    private AsnEntity asn;

    @ManyToOne(optional = false)
    @JoinColumn(name = "sku_id")
    private SkuEntity sku;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal expectedQty;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal receivedQty = BigDecimal.ZERO;

    private boolean received = false;

    public Long getId() { return id; }
    public AsnEntity getAsn() { return asn; }
    public void setAsn(AsnEntity asn) { this.asn = asn; }
    public SkuEntity getSku() { return sku; }
    public void setSku(SkuEntity sku) { this.sku = sku; }
    public BigDecimal getExpectedQty() { return expectedQty; }
    public void setExpectedQty(BigDecimal expectedQty) { this.expectedQty = expectedQty; }
    public BigDecimal getReceivedQty() { return receivedQty; }
    public void setReceivedQty(BigDecimal receivedQty) { this.receivedQty = receivedQty; }
    public boolean isReceived() { return received; }
    public void setReceived(boolean received) { this.received = received; }
}
