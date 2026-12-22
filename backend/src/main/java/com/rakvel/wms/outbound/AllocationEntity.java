package com.rakvel.wms.outbound;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "allocations")
public class AllocationEntity {

    public enum Status { RESERVED, PICKED, SHORT }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "wave_id")
    private WaveEntity wave;

    @ManyToOne(optional = false)
    @JoinColumn(name = "order_item_id")
    private OrderItemEntity orderItem;

    @Column(nullable = false, length = 40)
    private String locationCode;

    private String lotCode;
    private java.time.LocalDate expiryDate;

    @Column(nullable = false, precision = 14, scale = 3)
    private BigDecimal qty;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status = Status.RESERVED;

    public Long getId() { return id; }
    public WaveEntity getWave() { return wave; }
    public void setWave(WaveEntity wave) { this.wave = wave; }
    public OrderItemEntity getOrderItem() { return orderItem; }
    public void setOrderItem(OrderItemEntity orderItem) { this.orderItem = orderItem; }
    public String getLocationCode() { return locationCode; }
    public void setLocationCode(String locationCode) { this.locationCode = locationCode; }
    public String getLotCode() { return lotCode; }
    public void setLotCode(String lotCode) { this.lotCode = lotCode; }
    public java.time.LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(java.time.LocalDate expiryDate) { this.expiryDate = expiryDate; }
    public BigDecimal getQty() { return qty; }
    public void setQty(BigDecimal qty) { this.qty = qty; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
}
