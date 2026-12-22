package com.rakvel.wms.master;

import jakarta.persistence.*;

@Entity
@Table(name = "zones")
public class ZoneEntity {

    public enum ZoneType { RECEIVING, RESERVE, PICKING, QUARANTINE, SHIPPING, COLD }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "warehouse_id")
    private WarehouseEntity warehouse;

    @Column(nullable = false, length = 20)
    private String code;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ZoneType type;

    public Long getId() { return id; }
    public WarehouseEntity getWarehouse() { return warehouse; }
    public void setWarehouse(WarehouseEntity warehouse) { this.warehouse = warehouse; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public ZoneType getType() { return type; }
    public void setType(ZoneType type) { this.type = type; }
}
