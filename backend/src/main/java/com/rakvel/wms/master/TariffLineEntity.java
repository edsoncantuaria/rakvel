package com.rakvel.wms.master;

import jakarta.persistence.*;

import java.math.BigDecimal;

@Entity
@Table(name = "tariff_lines")
public class TariffLineEntity {

    public enum Service {
        STORAGE_PALLET_DAY("Pallet-day storage"),
        STORAGE_M3_DAY("Cubic-meter-day storage"),
        RECEIVING_UNIT("Receiving per unit"),
        RECEIVING_PALLET("Receiving per pallet"),
        PICKING_LINE("Picking per line"),
        PICKING_UNIT("Picking per unit"),
        HANDLING_VAS("Handling / value-added service");

        public final String label;

        Service(String label) {
            this.label = label;
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "contract_id")
    private ContractEntity contract;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Service service;

    @Column(nullable = false, precision = 14, scale = 4)
    private BigDecimal price;

    public Long getId() { return id; }
    public ContractEntity getContract() { return contract; }
    public void setContract(ContractEntity contract) { this.contract = contract; }
    public Service getService() { return service; }
    public void setService(Service service) { this.service = service; }
    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }
}
