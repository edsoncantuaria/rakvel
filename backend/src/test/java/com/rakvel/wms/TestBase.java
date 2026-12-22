package com.rakvel.wms;

import com.rakvel.wms.inbound.DockEntity;
import com.rakvel.wms.inbound.DockRepository;
import com.rakvel.wms.master.*;
import com.rakvel.wms.stock.StockEntity;
import com.rakvel.wms.stock.StockRepository;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Shared test base: boots the app on H2 (profile test) and offers helpers
 * to build realistic master data quickly.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Tag("integration")
@Transactional
public abstract class TestBase {

    @Autowired
    protected WarehouseRepository warehouses;
    @Autowired
    protected ZoneRepository zones;
    @Autowired
    protected LocationRepository locations;
    @Autowired
    protected DepositorRepository depositors;
    @Autowired
    protected ContractRepository contracts;
    @Autowired
    protected SkuRepository skus;
    @Autowired
    protected DockRepository docks;
    @Autowired
    protected StockRepository stocks;

    protected WarehouseEntity warehouse(String code) {
        WarehouseEntity wh = new WarehouseEntity();
        wh.setCode(code);
        wh.setName("Warehouse " + code);
        wh.setCity("Test city");
        warehouses.save(wh);
        zone(wh, "REC", "Receiving", ZoneEntity.ZoneType.RECEIVING);
        zone(wh, "RSD", "Reserve", ZoneEntity.ZoneType.RESERVE);
        zone(wh, "PCK", "Picking", ZoneEntity.ZoneType.PICKING);
        zone(wh, "QRT", "Quarantine", ZoneEntity.ZoneType.QUARANTINE);
        zone(wh, "EXP", "Expedition", ZoneEntity.ZoneType.SHIPPING);
        zone(wh, "FRG", "Cold", ZoneEntity.ZoneType.COLD);
        dock(wh, "D1", true, false);
        dock(wh, "D2", false, true);
        return wh;
    }

    protected ZoneEntity zone(WarehouseEntity wh, String code, String name, ZoneEntity.ZoneType type) {
        ZoneEntity z = new ZoneEntity();
        z.setWarehouse(wh);
        z.setCode(code);
        z.setName(name);
        z.setType(type);
        zones.save(z);
        return z;
    }

    protected DockEntity dock(WarehouseEntity wh, String code, boolean receiving, boolean shipping) {
        DockEntity d = new DockEntity();
        d.setWarehouseId(wh.getId());
        d.setCode(code);
        d.setName("Dock " + code);
        d.setReceiving(receiving);
        d.setShipping(shipping);
        docks.save(d);
        return d;
    }

    protected LocationEntity location(WarehouseEntity wh, String zoneCode, String street, String building,
                                      String level, String position, BigDecimal maxWeight, BigDecimal maxVolume,
                                      BigDecimal tempMin, BigDecimal tempMax) {
        ZoneEntity zone = zones.findByWarehouseIdAndCode(wh.getId(), zoneCode).orElseThrow();
        LocationEntity l = new LocationEntity();
        l.setWarehouse(wh);
        l.setZone(zone);
        // Hierarchical code without the zone segment: SP1-R03-P02-N1-A
        l.setCode(String.format("%s-%s-%s-%s-%s", wh.getCode(), street, building, level, position));
        l.setStreet(street);
        l.setBuilding(building);
        l.setLevel(level);
        l.setPosition(position);
        l.setMaxWeightKg(maxWeight);
        l.setMaxVolumeM3(maxVolume);
        l.setTempMinC(tempMin);
        l.setTempMaxC(tempMax);
        locations.save(l);
        return l;
    }

    protected DepositorEntity depositor(String name, String taxId) {
        DepositorEntity d = new DepositorEntity();
        d.setName(name);
        d.setTaxId(taxId);
        d.setEmail("finance@" + taxId + ".example");
        depositors.save(d);
        return d;
    }

    protected ContractEntity contract(DepositorEntity depositor, BigDecimal minimum,
                                      java.util.Map<TariffLineEntity.Service, String> prices) {
        ContractEntity c = new ContractEntity();
        c.setDepositor(depositor);
        c.setNumber("CTR-T-" + depositor.getId());
        c.setStartsOn(LocalDate.now().minusMonths(2));
        c.setEndsOn(LocalDate.now().plusYears(1));
        c.setMonthlyMinimum(minimum);
        for (var entry : prices.entrySet()) {
            TariffLineEntity line = new TariffLineEntity();
            line.setContract(c);
            line.setService(entry.getKey());
            line.setPrice(new BigDecimal(entry.getValue()));
            c.getTariffLines().add(line);
        }
        contracts.save(c);
        return c;
    }

    protected SkuEntity sku(DepositorEntity depositor, String code, String unit,
                            boolean lot, boolean expiry,
                            BigDecimal tempMin, BigDecimal tempMax, String palletFactor) {
        SkuEntity s = new SkuEntity();
        s.setDepositor(depositor);
        s.setCode(code);
        s.setDescription(code + " description");
        s.setUnit(unit);
        s.setLotControlled(lot);
        s.setExpiryControlled(expiry);
        s.getThermalRange().setTempMinC(tempMin);
        s.getThermalRange().setTempMaxC(tempMax);
        s.setPalletFactor(new BigDecimal(palletFactor));
        skus.save(s);
        return s;
    }

    protected StockEntity putStock(WarehouseEntity wh, DepositorEntity dep, SkuEntity sku,
                                   String locationCode, String lot, LocalDate expiry,
                                   BigDecimal qty, StockEntity.StockStatus status) {
        StockEntity s = new StockEntity();
        s.setWarehouseId(wh.getId());
        s.setDepositorId(dep.getId());
        s.setSkuId(sku.getId());
        s.setLocationCode(locationCode);
        s.setLotCode(lot);
        s.setExpiryDate(expiry);
        s.setStatus(status);
        s.setQty(qty);
        s.setPallets(sku.getPalletFactor().multiply(qty));
        s.setVolumeM3(sku.getUnitVolumeM3().multiply(qty));
        s.setCreatedAt(LocalDate.now());
        stocks.save(s);
        return s;
    }

    protected Instant utc(int plusDays, int hour) {
        return LocalDate.now().plusDays(plusDays).atTime(hour, 0)
                .toInstant(java.time.ZoneOffset.UTC);
    }
}
