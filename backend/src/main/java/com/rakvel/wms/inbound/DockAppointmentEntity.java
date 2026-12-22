package com.rakvel.wms.inbound;

import jakarta.persistence.*;

import java.time.Instant;

@Entity
@Table(name = "dock_appointments")
public class DockAppointmentEntity {

    public enum Status { SCHEDULED, IN_PROGRESS, DONE, CANCELED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "dock_id")
    private DockEntity dock;

    private Long asnId;

    @Column(nullable = false, length = 100)
    private String carrierName;

    @Column(nullable = false)
    private Instant startsAt;

    @Column(nullable = false)
    private Instant endsAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.SCHEDULED;

    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public DockEntity getDock() { return dock; }
    public void setDock(DockEntity dock) { this.dock = dock; }
    public Long getAsnId() { return asnId; }
    public void setAsnId(Long asnId) { this.asnId = asnId; }
    public String getCarrierName() { return carrierName; }
    public void setCarrierName(String carrierName) { this.carrierName = carrierName; }
    public Instant getStartsAt() { return startsAt; }
    public void setStartsAt(Instant startsAt) { this.startsAt = startsAt; }
    public Instant getEndsAt() { return endsAt; }
    public void setEndsAt(Instant endsAt) { this.endsAt = endsAt; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
}
