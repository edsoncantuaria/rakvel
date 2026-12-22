package com.rakvel.wms.inbound;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "receipts")
public class ReceiptEntity {

    public enum Status { OPEN, CLOSED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "asn_id")
    private AsnEntity asn;

    private Long dockId;

    /** Where goods wait before putaway (staging / quarantine address). */
    @Column(nullable = false, length = 40)
    private String stagingLocation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Status status = Status.OPEN;

    @Column(nullable = false)
    private String startedBy;

    private Instant startedAt = Instant.now();
    private Instant finishedAt;
    private String finishedBy;

    public Long getId() { return id; }
    public AsnEntity getAsn() { return asn; }
    public void setAsn(AsnEntity asn) { this.asn = asn; }
    public Long getDockId() { return dockId; }
    public void setDockId(Long dockId) { this.dockId = dockId; }
    public String getStagingLocation() { return stagingLocation; }
    public void setStagingLocation(String stagingLocation) { this.stagingLocation = stagingLocation; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public String getStartedBy() { return startedBy; }
    public void setStartedBy(String startedBy) { this.startedBy = startedBy; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public void setFinishedAt(Instant finishedAt) { this.finishedAt = finishedAt; }
    public String getFinishedBy() { return finishedBy; }
    public void setFinishedBy(String finishedBy) { this.finishedBy = finishedBy; }
}
