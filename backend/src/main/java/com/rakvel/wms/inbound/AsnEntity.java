package com.rakvel.wms.inbound;

import com.rakvel.wms.master.DepositorEntity;
import com.rakvel.wms.master.DepositorRepository;
import jakarta.persistence.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "asns")
public class AsnEntity {

    public enum AsnStatus { SCHEDULED, RECEIVING, COMPLETED, CANCELED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String number;

    @Column(nullable = false)
    private Long warehouseId;

    @ManyToOne(optional = false)
    @JoinColumn(name = "depositor_id")
    private DepositorEntity depositor;

    @Column(nullable = false, length = 100)
    private String carrierName;

    @Column(nullable = false)
    private Instant expectedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AsnStatus status = AsnStatus.SCHEDULED;

    @Column(length = 300)
    private String reference;

    private Instant createdAt = Instant.now();
    private Instant completedAt;

    @OneToMany(mappedBy = "asn", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<AsnItemEntity> items = new ArrayList<>();

    public Long getId() { return id; }
    public String getNumber() { return number; }
    public void setNumber(String number) { this.number = number; }
    public Long getWarehouseId() { return warehouseId; }
    public void setWarehouseId(Long warehouseId) { this.warehouseId = warehouseId; }
    public DepositorEntity getDepositor() { return depositor; }
    public void setDepositor(DepositorEntity depositor) { this.depositor = depositor; }
    public String getCarrierName() { return carrierName; }
    public void setCarrierName(String carrierName) { this.carrierName = carrierName; }
    public Instant getExpectedAt() { return expectedAt; }
    public void setExpectedAt(Instant expectedAt) { this.expectedAt = expectedAt; }
    public AsnStatus getStatus() { return status; }
    public void setStatus(AsnStatus status) { this.status = status; }
    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
    public List<AsnItemEntity> getItems() { return items; }
    public void setItems(List<AsnItemEntity> items) { this.items = items; }
}
