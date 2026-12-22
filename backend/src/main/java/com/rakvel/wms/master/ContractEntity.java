package com.rakvel.wms.master;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "contracts")
public class ContractEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "depositor_id")
    private DepositorEntity depositor;

    @Column(nullable = false, unique = true, length = 30)
    private String number;

    @Column(nullable = false)
    private LocalDate startsOn;

    @Column(nullable = false)
    private LocalDate endsOn;

    /** Monthly billing floor for the sum of services in the period. */
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal monthlyMinimum = BigDecimal.ZERO;

    @Column(nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "contract", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<TariffLineEntity> tariffLines = new ArrayList<>();

    public Long getId() { return id; }
    public DepositorEntity getDepositor() { return depositor; }
    public void setDepositor(DepositorEntity depositor) { this.depositor = depositor; }
    public String getNumber() { return number; }
    public void setNumber(String number) { this.number = number; }
    public LocalDate getStartsOn() { return startsOn; }
    public void setStartsOn(LocalDate startsOn) { this.startsOn = startsOn; }
    public LocalDate getEndsOn() { return endsOn; }
    public void setEndsOn(LocalDate endsOn) { this.endsOn = endsOn; }
    public BigDecimal getMonthlyMinimum() { return monthlyMinimum; }
    public void setMonthlyMinimum(BigDecimal monthlyMinimum) { this.monthlyMinimum = monthlyMinimum; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public List<TariffLineEntity> getTariffLines() { return tariffLines; }
    public void setTariffLines(List<TariffLineEntity> tariffLines) { this.tariffLines = tariffLines; }
}
