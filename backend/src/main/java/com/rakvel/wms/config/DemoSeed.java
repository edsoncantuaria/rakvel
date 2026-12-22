package com.rakvel.wms.config;

import com.rakvel.wms.auth.UserEntity;
import com.rakvel.wms.auth.UserRepository;
import com.rakvel.wms.inbound.AsnEntity;
import com.rakvel.wms.inbound.AsnItemEntity;
import com.rakvel.wms.inbound.AsnRepository;
import com.rakvel.wms.inbound.DockEntity;
import com.rakvel.wms.inbound.DockRepository;
import com.rakvel.wms.master.*;
import com.rakvel.wms.outbound.OrderEntity;
import com.rakvel.wms.outbound.OrderItemEntity;
import com.rakvel.wms.outbound.OrderRepository;
import com.rakvel.wms.stock.StockEntity;
import com.rakvel.wms.stock.StockRepository;
import com.rakvel.wms.stock.StockService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Demo seed (RAKVEL_SEED_DEMO=true only): clearly labeled example
 * depositors/SKUs so the product can be explored. Every flow can also be
 * created from scratch through the interface. Never enable in production.
 */
@Component
@ConditionalOnProperty(prefix = "rakvel", name = "seed-demo", havingValue = "true")
public class DemoSeed implements CommandLineRunner {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final WarehouseRepository warehouses;
    private final ZoneRepository zones;
    private final LocationRepository locations;
    private final DepositorRepository depositors;
    private final ContractRepository contracts;
    private final SkuRepository skus;
    private final DockRepository docks;
    private final AsnRepository asns;
    private final OrderRepository orders;
    private final StockRepository stocks;
    private final StockService stockService;

    public DemoSeed(UserRepository users, PasswordEncoder encoder, WarehouseRepository warehouses,
                    ZoneRepository zones, LocationRepository locations, DepositorRepository depositors,
                    ContractRepository contracts, SkuRepository skus, DockRepository docks,
                    AsnRepository asns, OrderRepository orders, StockRepository stocks,
                    StockService stockService) {
        this.users = users;
        this.encoder = encoder;
        this.warehouses = warehouses;
        this.zones = zones;
        this.locations = locations;
        this.depositors = depositors;
        this.contracts = contracts;
        this.skus = skus;
        this.docks = docks;
        this.asns = asns;
        this.orders = orders;
        this.stocks = stocks;
        this.stockService = stockService;
    }

    @Override
    public void run(String... args) {
        if (users.count() > 0) {
            return;
        }
        // Staff accounts — passwords documented in README (demo only).
        user("admin@rakvel.local", "admin1234", "Ana Administradora", UserEntity.Role.ADMIN, null);
        user("supervisor@rakvel.local", "supervisor1234", "Sérgio Supervisor", UserEntity.Role.SUPERVISOR, null);
        user("operador@rakvel.local", "operador1234", "Olívia Operadora", UserEntity.Role.OPERATOR, null);
        user("financeiro@rakvel.local", "financeiro1234", "Fábio Financeiro", UserEntity.Role.FINANCE, null);

        WarehouseEntity wh = new WarehouseEntity();
        wh.setCode("SP1");
        wh.setName("Galpão Guarulhos (example)");
        wh.setCity("Guarulhos");
        wh.setAddress("Av. das Nações, 1200 — example data");
        warehouses.save(wh);

        zone(wh, "REC", "Receiving", ZoneEntity.ZoneType.RECEIVING);
        zone(wh, "RSD", "Reserve", ZoneEntity.ZoneType.RESERVE);
        zone(wh, "PCK", "Picking", ZoneEntity.ZoneType.PICKING);
        zone(wh, "QRT", "Quarantine", ZoneEntity.ZoneType.QUARANTINE);
        zone(wh, "EXP", "Expedition", ZoneEntity.ZoneType.SHIPPING);
        zone(wh, "FRG", "Refrigerated", ZoneEntity.ZoneType.COLD);
        generateAddresses(wh, "REC", 2, 2, 1, "A", 500, 1.0, null, null);
        generateAddresses(wh, "RSD", 3, 6, 4, "A", 1200, 2.4, null, null);
        generateAddresses(wh, "PCK", 1, 4, 3, "A", 800, 1.6, null, null);
        generateAddresses(wh, "QRT", 1, 1, 1, "A", 500, 1.0, null, null);
        generateAddresses(wh, "EXP", 1, 2, 1, "A", 500, 1.0, null, null);
        generateAddresses(wh, "FRG", 1, 2, 2, "A", 1000, 2.0, new BigDecimal("0"), new BigDecimal("8"));

        DockEntity dock1 = new DockEntity();
        dock1.setWarehouseId(wh.getId());
        dock1.setCode("D1");
        dock1.setName("Dock 1 — receiving");
        dock1.setShipping(false);
        docks.save(dock1);
        DockEntity dock2 = new DockEntity();
        dock2.setWarehouseId(wh.getId());
        dock2.setCode("D2");
        dock2.setName("Dock 2 — expedition");
        dock2.setReceiving(false);
        docks.save(dock2);

        DepositorEntity dep1 = depositor("Supermercado Exemplo Ltda (sample)", "12345678000190",
                "logistica@exemplo-sample.com.br");
        DepositorEntity dep2 = depositor("Distribuidora Fictícia SA (sample)", "98765432000155",
                "operacoes@ficticia-sample.com.br");

        contract(dep1, new BigDecimal("1500.00"), Map.of(
                TariffLineEntity.Service.STORAGE_PALLET_DAY, "2.50",
                TariffLineEntity.Service.RECEIVING_UNIT, "0.35",
                TariffLineEntity.Service.PICKING_LINE, "1.20",
                TariffLineEntity.Service.PICKING_UNIT, "0.15",
                TariffLineEntity.Service.HANDLING_VAS, "0.80"));
        contract(dep2, BigDecimal.ZERO, Map.of(
                TariffLineEntity.Service.STORAGE_PALLET_DAY, "2.20",
                TariffLineEntity.Service.STORAGE_M3_DAY, "0.60",
                TariffLineEntity.Service.RECEIVING_UNIT, "0.30",
                TariffLineEntity.Service.PICKING_UNIT, "0.12"));

        SkuEntity arroz = sku(dep1, "EX-ARROZ-5K", "Rice 5kg pack (sample)", "7891234567890",
                "PACK", false, true, null, null, new BigDecimal("0.012"));
        SkuEntity oleo = sku(dep1, "EX-OLEO-900", "Soy oil 900ml (sample)", "7891234567897",
                "CASE", false, true, null, null, new BigDecimal("0.008"));
        SkuEntity frio = sku(dep2, "EX-FRIO-01", "Chilled sample product", null,
                "BOX", true, true, new BigDecimal("0"), new BigDecimal("8"), new BigDecimal("0.04"));

        user("depositante@rakvel.local", "depositante1234", "Débora Depositante",
                UserEntity.Role.DEPOSITOR, dep1.getId());

        // ASN scheduled for tomorrow.
        AsnEntity asn = new AsnEntity();
        asn.setNumber("ASN-000001");
        asn.setWarehouseId(wh.getId());
        asn.setDepositor(dep1);
        asn.setCarrierName("Transportadora Exemplo (sample)");
        asn.setExpectedAt(Instant.now().plusSeconds(86400));
        asn.setReference("PO-4431 (sample)");
        AsnItemEntity asnItem1 = new AsnItemEntity();
        asnItem1.setAsn(asn);
        asnItem1.setSku(arroz);
        asnItem1.setExpectedQty(new BigDecimal("600"));
        AsnItemEntity asnItem2 = new AsnItemEntity();
        asnItem2.setAsn(asn);
        asnItem2.setSku(oleo);
        asnItem2.setExpectedQty(new BigDecimal("300"));
        asn.getItems().add(asnItem1);
        asn.getItems().add(asnItem2);
        asns.save(asn);

        // Sample order waiting for a wave.
        OrderEntity order = new OrderEntity();
        order.setNumber("ORD-000001");
        order.setWarehouseId(wh.getId());
        order.setDepositor(dep1);
        order.setCarrierName("Transportadora Exemplo (sample)");
        order.setShipWindow(Instant.now().plusSeconds(2 * 86400));
        order.setNotes("Sample order created by the demo seed");
        order.setCreatedBy("demo-seed");
        OrderItemEntity orderItem = new OrderItemEntity();
        orderItem.setOrder(order);
        orderItem.setSku(arroz);
        orderItem.setQty(new BigDecimal("120"));
        order.getItems().add(orderItem);
        orders.save(order);
    }

    private void user(String email, String password, String name, UserEntity.Role role, Long depositorId) {
        UserEntity u = new UserEntity();
        u.setEmail(email);
        u.setPasswordHash(encoder.encode(password));
        u.setName(name);
        u.setRole(role);
        u.setDepositorId(depositorId);
        users.save(u);
    }

    private void zone(WarehouseEntity wh, String code, String name, ZoneEntity.ZoneType type) {
        ZoneEntity z = new ZoneEntity();
        z.setWarehouse(wh);
        z.setCode(code);
        z.setName(name + " (sample)");
        z.setType(type);
        zones.save(z);
    }

    private void generateAddresses(WarehouseEntity wh, String zoneCode, int streets, int buildings,
                                   int levels, String positions, double maxWeight, double maxVolume,
                                   BigDecimal tempMin, BigDecimal tempMax) {
        ZoneEntity zone = zones.findByWarehouseIdAndCode(wh.getId(), zoneCode).orElseThrow();
        for (int s = 1; s <= streets; s++) {
            for (int b = 1; b <= buildings; b++) {
                for (int n = 1; n <= levels; n++) {
                    for (String pos : positions.split("")) {
                        LocationEntity l = new LocationEntity();
                        l.setWarehouse(wh);
                        l.setZone(zone);
                        l.setCode(String.format("%s-%s-R%02d-P%02d-N%d-%s", wh.getCode(), zoneCode, s, b, n, pos));
                        l.setStreet(String.format("R%02d", s));
                        l.setBuilding(String.format("P%02d", b));
                        l.setLevel(String.format("N%d", n));
                        l.setPosition(pos);
                        l.setMaxWeightKg(BigDecimal.valueOf(maxWeight));
                        l.setMaxVolumeM3(BigDecimal.valueOf(maxVolume));
                        l.setTempMinC(tempMin);
                        l.setTempMaxC(tempMax);
                        locations.save(l);
                    }
                }
            }
        }
    }

    private DepositorEntity depositor(String name, String taxId, String email) {
        DepositorEntity d = new DepositorEntity();
        d.setName(name);
        d.setTaxId(taxId);
        d.setEmail(email);
        d.setPhone("+55 11 90000-0000");
        d.setAddress("Example street, 100 — sample data");
        depositors.save(d);
        return d;
    }

    private void contract(DepositorEntity depositor, BigDecimal minimum, Map<TariffLineEntity.Service, String> prices) {
        ContractEntity c = new ContractEntity();
        c.setDepositor(depositor);
        c.setNumber("CTR-" + depositor.getId() + "-" + LocalDate.now().getYear());
        c.setStartsOn(LocalDate.now().minusMonths(1));
        c.setEndsOn(LocalDate.now().plusYears(1));
        c.setMonthlyMinimum(minimum);
        for (Map.Entry<TariffLineEntity.Service, String> entry : prices.entrySet()) {
            TariffLineEntity line = new TariffLineEntity();
            line.setContract(c);
            line.setService(entry.getKey());
            line.setPrice(new BigDecimal(entry.getValue()));
            c.getTariffLines().add(line);
        }
        contracts.save(c);
    }

    private SkuEntity sku(DepositorEntity depositor, String code, String description, String ean,
                          String unit, boolean lotControlled, boolean expiryControlled,
                          BigDecimal tempMin, BigDecimal tempMax, BigDecimal palletFactor) {
        SkuEntity s = new SkuEntity();
        s.setDepositor(depositor);
        s.setCode(code);
        s.setDescription(description);
        s.setEan(ean);
        s.setUnit(unit);
        s.setLotControlled(lotControlled);
        s.setExpiryControlled(expiryControlled);
        s.getThermalRange().setTempMinC(tempMin);
        s.getThermalRange().setTempMaxC(tempMax);
        s.setPalletFactor(palletFactor);
        s.setMinStock(100);
        skus.save(s);
        return s;
    }
}
