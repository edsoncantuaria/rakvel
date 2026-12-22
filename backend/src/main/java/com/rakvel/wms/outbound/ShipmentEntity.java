package com.rakvel.wms.outbound;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "shipments")
public class ShipmentEntity {

    public enum Status { PACKING, READY, DISPATCHED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "order_id")
    private OrderEntity order;

    @Column(nullable = false, unique = true, length = 30)
    private String manifestCode;

    private Long dockId;

    @Column(nullable = false, length = 100)
    private String carrierName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private Status status = Status.PACKING;

    private Instant readyAt;
    private Instant dispatchedAt;
    private String dispatchedBy;

    public Long getId() { return id; }
    public OrderEntity getOrder() { return order; }
    public void setOrder(OrderEntity order) { this.order = order; }
    public String getManifestCode() { return manifestCode; }
    public void setManifestCode(String manifestCode) { this.manifestCode = manifestCode; }
    public Long getDockId() { return dockId; }
    public void setDockId(Long dockId) { this.dockId = dockId; }
    public String getCarrierName() { return carrierName; }
    public void setCarrierName(String carrierName) { this.carrierName = carrierName; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public Instant getReadyAt() { return readyAt; }
    public void setReadyAt(Instant readyAt) { this.readyAt = readyAt; }
    public Instant getDispatchedAt() { return dispatchedAt; }
    public void setDispatchedAt(Instant dispatchedAt) { this.dispatchedAt = dispatchedAt; }
    public String getDispatchedBy() { return dispatchedBy; }
    public void setDispatchedBy(String dispatchedBy) { this.dispatchedBy = dispatchedBy; }
}
