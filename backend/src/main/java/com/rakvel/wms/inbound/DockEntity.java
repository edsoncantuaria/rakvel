package com.rakvel.wms.inbound;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "docks")
public class DockEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long warehouseId;

    @Column(nullable = false, length = 20)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private boolean receiving = true;

    @Column(nullable = false)
    private boolean shipping = true;

    @Column(nullable = false)
    private boolean active = true;

    public Long getId() { return id; }
    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long warehouseId) { this.warehouseId = warehouseId; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public boolean isReceiving() { return receiving; }
    public void setReceiving(boolean receiving) { this.receiving = receiving; }
    public boolean isShipping() { return shipping; }
    public void setShipping(boolean shipping) { this.shipping = shipping; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
