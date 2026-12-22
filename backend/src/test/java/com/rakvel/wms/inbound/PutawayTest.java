package com.rakvel.wms.inbound;

import com.rakvel.wms.TestBase;
import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.master.*;
import com.rakvel.wms.stock.StockEntity;
import com.rakvel.wms.stock.StockRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Directed putaway rules: zone + thermal range + capacity, same-SKU
 * proximity preference, operator confirmation by address reading.
 */
class PutawayTest extends TestBase {

    @Autowired
    private ReceivingService receiving;
    @Autowired
    private PutawayService putaway;
    @Autowired
    private AsnRepository asns;
    @Autowired
    private StockRepository stocks;

    @Test
    void suggestsCompatibleAddressAndConfirmsByReading() {
        WarehouseEntity wh = warehouse("WPT");
        location(wh, "REC", "R09", "P01", "N1", "A", bd(500), bd(1), null, null);
        location(wh, "RSD", "R01", "P01", "N1", "A", bd(1000), bd(2), null, null);
        location(wh, "RSD", "R01", "P01", "N2", "A", bd(1000), bd(2), null, null);
        DepositorEntity dep = depositor("Depositor PT", "11111111000111");
        SkuEntity sku = sku(dep, "PT-SKU-1", "PACK", false, true, null, null, "0.01");

        AsnEntity asn = new AsnEntity();
        asn.setNumber("ASN-PT-1");
        asn.setWarehouseId(wh.getId());
        asn.setDepositor(dep);
        asn.setCarrierName("Carrier");
        asn.setExpectedAt(utc(1, 9));
        AsnItemEntity item = new AsnItemEntity();
        item.setAsn(asn);
        item.setSku(sku);
        item.setExpectedQty(new BigDecimal("100"));
        asn.getItems().add(item);
        asns.save(asn);

        ReceiptEntity receipt = receiving.openReceipt(asn.getId(), null, locationCode(wh, "R09", "P01", "N1", "A"));
        receiving.scan(receipt.getId(), sku.getCode(), new BigDecimal("100"), null,
                null, LocalDate.now().plusDays(200), null);
        receiving.closeReceipt(receipt.getId());

        var tasks = tasksRepository.findByStatusOrderByCreatedAtAsc(PutawayTaskEntity.Status.PENDING)
                .stream().filter(t -> t.getSku().getId().equals(sku.getId())).toList();
        assertThat(tasks).hasSize(1);
        PutawayTaskEntity task = tasks.get(0);
        // Suggested address must be a storage zone (reserve/picking/cold), not the staging address.
        String stagingCode = locationCode(wh, "R09", "P01", "N1", "A");
        assertThat(task.getSuggestedLocation()).isNotEqualTo(stagingCode);
        assertThat(locations.findByCode(task.getSuggestedLocation()).orElseThrow().getZone().getType())
                .isIn(ZoneEntity.ZoneType.RESERVE, ZoneEntity.ZoneType.PICKING);

        // Confirm by reading the suggested address: stock becomes AVAILABLE there.
        receiving.confirmPutaway(task.getId(), task.getSuggestedLocation());
        var balances = stocks.findByLocationCodeAndQtyGreaterThan(task.getSuggestedLocation(), BigDecimal.ZERO);
        assertThat(balances).anyMatch(s -> s.getStatus() == StockEntity.StockStatus.AVAILABLE
                && s.getQty().compareTo(new BigDecimal("100")) == 0);
        // Staging position is free again.
        var staging = stocks.findByLocationCodeAndQtyGreaterThan(
                locationCode(wh, "R09", "P01", "N1", "A"), BigDecimal.ZERO);
        assertThat(staging).isEmpty();
    }

    @Test
    void coldSkuCannotBePutawayAtAmbientAddress() {
        WarehouseEntity wh = warehouse("WCF");
        LocationEntity ambient = location(wh, "RSD", "R01", "P01", "N1", "A", bd(1000), bd(2), null, null);
        location(wh, "FRG", "R08", "P01", "N1", "A", bd(1000), bd(2), bd(0), bd(8));
        DepositorEntity dep = depositor("Depositor CF", "22222222000122");
        SkuEntity cold = sku(dep, "CF-SKU-1", "BOX", true, true, bd(0), bd(8), "0.02");

        var suggestions = putaway.suggest(wh.getId(), dep.getId(), cold, "L1", new BigDecimal("10"));
        assertThat(suggestions).isNotEmpty();
        assertThat(suggestions.stream().map(PutawayService.Suggestion::locationCode))
                .allSatisfy(code -> assertThat(locations.findByCode(code).orElseThrow().getZone().getType())
                        .isEqualTo(ZoneEntity.ZoneType.COLD));
        // Confirming at the ambient address is rejected by the compatibility check.
        AsnEntity asn = new AsnEntity();
        asn.setWarehouseId(wh.getId());
        asn.setDepositor(dep);
        PutawayTaskEntity task = new PutawayTaskEntity();
        task.setSku(cold);
        task.setQty(new BigDecimal("10"));
        task.setFromLocation(locationCode(wh, "R09", "P01", "N1", "A"));
        task.setSuggestedLocation(suggestions.get(0).locationCode());
        // Simulate a receipt to satisfy the task relation.
        ReceiptEntity receipt = new ReceiptEntity();
        receipt.setAsn(asn);
        task.setReceipt(receipt);

        var finalTask = task;
        assertThatThrownBy(() -> putaway.confirm(finalTask, ambient.getCode(), "tester"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("does not fit this SKU");
    }

    @Test
    void capacityBlocksOversizedSuggestion() {
        WarehouseEntity wh = warehouse("WCP");
        LocationEntity small = location(wh, "RSD", "R01", "P01", "N1", "A", bd(50), bd(0.5), null, null);
        location(wh, "RSD", "R01", "P02", "N1", "A", bd(2000), bd(20), null, null);
        DepositorEntity dep = depositor("Depositor CP", "33333333000133");
        SkuEntity heavy = sku(dep, "CP-SKU-1", "BOX", false, false, null, null, "0.05");

        var suggestions = putaway.suggest(wh.getId(), dep.getId(), heavy, null, new BigDecimal("1000"));
        assertThat(suggestions.stream().map(PutawayService.Suggestion::locationCode))
                .doesNotContain(small.getCode());
        assertThat(suggestions).isNotEmpty();
    }

    private String locationCode(WarehouseEntity wh, String street, String building,
                                String level, String position) {
        return wh.getCode() + "-" + street + "-" + building + "-" + level + "-" + position;
    }

    @Autowired
    private PutawayTaskRepository tasksRepository;

    private static BigDecimal bd(double value) {
        return BigDecimal.valueOf(value);
    }
}
