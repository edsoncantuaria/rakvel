package com.rakvel.wms.outbound;

import com.rakvel.wms.TestBase;
import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.master.*;
import com.rakvel.wms.outbound.AllocationRepository;
import com.rakvel.wms.stock.LotBlockEntity;
import com.rakvel.wms.stock.StockEntity;
import com.rakvel.wms.stock.StockService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Allocation rules (FEFO/FIFO), lot blocking removing stock from allocation
 * and the serpentine pick route ordering.
 */
class WaveAllocationTest extends TestBase {

    @Autowired
    private WaveService waveService;
    @Autowired
    private PickTaskRepository pickTasks;
    @Autowired
    private StockService stockService;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private AllocationRepository allocations;

    private OrderEntity order(WarehouseEntity wh, DepositorEntity dep, SkuEntity sku, BigDecimal qty) {
        OrderEntity o = new OrderEntity();
        o.setNumber("ORD-W-" + System.nanoTime());
        o.setWarehouseId(wh.getId());
        o.setDepositor(dep);
        o.setCarrierName("Carrier A");
        o.setCreatedBy("test");
        OrderItemEntity item = new OrderItemEntity();
        item.setOrder(o);
        item.setSku(sku);
        item.setQty(qty);
        o.getItems().add(item);
        orders.save(o);
        return o;
    }

    @Test
    void fefoPicksEarliestExpiryFirstAndBlocksRecalledLots() {
        WarehouseEntity wh = warehouse("WF1");
        for (int b = 1; b <= 2; b++) {
            location(wh, "RSD", "R01", String.format("P%02d", b), "N1", "A", bd(1000), bd(2), null, null);
        }
        DepositorEntity dep = depositor("Depositor WF", "12121212000121");
        SkuEntity sku = sku(dep, "WF-SKU", "PACK", true, true, null, null, "0.01");

        // Lot near expiry (soonest) at P01, lot far at P02.
        putStock(wh, dep, sku, wh.getCode() + "-R01-P02-N1-A", "L-FAR",
                LocalDate.now().plusDays(180), new BigDecimal("80"), StockEntity.StockStatus.AVAILABLE);
        putStock(wh, dep, sku, wh.getCode() + "-R01-P01-N1-A", "L-NEAR",
                LocalDate.now().plusDays(20), new BigDecimal("50"), StockEntity.StockStatus.AVAILABLE);

        OrderEntity order = order(wh, dep, sku, new BigDecimal("60"));
        WaveEntity wave = waveService.createWave(wh.getId(), null, null, null, null, "FEFO", "tester");

        List<PickTaskEntity> tasks = pickTasks.findByWaveIdOrderByPickSequenceAsc(wave.getId());
        assertThat(tasks).hasSize(2);
        // First pick must come from the nearest-expiry lot (L-NEAR, 50 units)…
        assertThat(tasks.get(0).getLotCode()).isEqualTo("L-NEAR");
        assertThat(tasks.get(0).getQty()).isEqualByComparingTo(new BigDecimal("50"));
        // …then the remainder from L-FAR.
        assertThat(tasks.get(1).getLotCode()).isEqualTo("L-FAR");
        assertThat(tasks.get(1).getQty()).isEqualByComparingTo(new BigDecimal("10"));
        assertThat(order.getStatus()).isEqualTo(OrderEntity.OrderStatus.ALLOCATED);

        // Now block L-FAR (recall) and allocate again: blocked lot must be skipped.
        stockService.blockLot(sku.getId(), "L-FAR", "Recall test", "supervisor");
        OrderEntity order2 = order(wh, dep, sku, new BigDecimal("5"));
        long allocationsBefore = allocations.count();
        assertThatThrownBy(() -> waveService.createWave(wh.getId(), null, null, null, null, "FEFO", "tester"))
                .isInstanceOf(ApiException.class);
        // Nothing was allocated for the second order.
        assertThat(allocations.count()).isEqualTo(allocationsBefore);
    }

    @Test
    void fifoPicksEarliestReceiptFirstWhenNoExpiryControl() {
        WarehouseEntity wh = warehouse("WF2");
        location(wh, "RSD", "R01", "P01", "N1", "A", bd(1000), bd(2), null, null);
        location(wh, "RSD", "R01", "P02", "N1", "A", bd(1000), bd(2), null, null);
        DepositorEntity dep = depositor("Depositor F2", "13131313000132");
        SkuEntity sku = sku(dep, "F2-SKU", "PACK", false, false, null, null, "0.01");

        StockEntity older = putStock(wh, dep, sku, wh.getCode() + "-R01-P02-N1-A", null,
                null, new BigDecimal("40"), StockEntity.StockStatus.AVAILABLE);
        StockEntity newer = putStock(wh, dep, sku, wh.getCode() + "-R01-P01-N1-A", null,
                null, new BigDecimal("40"), StockEntity.StockStatus.AVAILABLE);
        // FIFO uses createdAt; make the P02 row explicitly older.
        newer.setCreatedAt(LocalDate.now().plusDays(1));
        older.setCreatedAt(LocalDate.now());
        stocks.save(older);
        stocks.save(newer);

        order(wh, dep, sku, new BigDecimal("10"));
        WaveEntity wave = waveService.createWave(wh.getId(), null, null, null, null, "FIFO", "tester");
        List<PickTaskEntity> tasks = pickTasks.findByWaveIdOrderByPickSequenceAsc(wave.getId());
        assertThat(tasks.get(0).getLocationCode()).isEqualTo(wh.getCode() + "-R01-P02-N1-A");
    }

    @Test
    void pickRouteWalksSerpentineByStreetBuildingLevel() {
        WarehouseEntity wh = warehouse("WF3");
        // Street R01 (odd → buildings ascending), street R02 (even → descending).
        for (int b = 1; b <= 3; b++) {
            for (int n = 1; n <= 2; n++) {
                location(wh, "RSD", "R01", String.format("P%02d", b), "N" + n, "A", bd(1000), bd(2), null, null);
                location(wh, "RSD", "R02", String.format("P%02d", b), "N" + n, "A", bd(1000), bd(2), null, null);
            }
        }
        DepositorEntity dep = depositor("Depositor F3", "14141414000143");
        SkuEntity sku = sku(dep, "F3-SKU", "PACK", false, false, null, null, "0.01");

        // Spread stock over six addresses in an intentionally shuffled order.
        putStock(wh, dep, sku, wh.getCode() + "-R02-P01-N1-A", null, null, bd(10), StockEntity.StockStatus.AVAILABLE);
        putStock(wh, dep, sku, wh.getCode() + "-R01-P03-N2-A", null, null, bd(10), StockEntity.StockStatus.AVAILABLE);
        putStock(wh, dep, sku, wh.getCode() + "-R01-P01-N1-A", null, null, bd(10), StockEntity.StockStatus.AVAILABLE);
        putStock(wh, dep, sku, wh.getCode() + "-R02-P03-N2-A", null, null, bd(10), StockEntity.StockStatus.AVAILABLE);
        putStock(wh, dep, sku, wh.getCode() + "-R01-P02-N1-A", null, null, bd(10), StockEntity.StockStatus.AVAILABLE);
        putStock(wh, dep, sku, wh.getCode() + "-R02-P02-N1-A", null, null, bd(10), StockEntity.StockStatus.AVAILABLE);

        order(wh, dep, sku, new BigDecimal("60"));
        WaveEntity wave = waveService.createWave(wh.getId(), null, null, null, null, "FEFO", "tester");
        List<PickTaskEntity> tasks = pickTasks.findByWaveIdOrderByPickSequenceAsc(wave.getId());
        assertThat(tasks).hasSize(6);
        List<String> route = tasks.stream().map(PickTaskEntity::getLocationCode).toList();
        // Street R01 ascending P01 → P03 (level 1 before 2), then street R02 descending P03 → P01.
        assertThat(route).containsExactly(
                wh.getCode() + "-R01-P01-N1-A",
                wh.getCode() + "-R01-P02-N1-A",
                wh.getCode() + "-R01-P03-N2-A",
                wh.getCode() + "-R02-P03-N2-A",
                wh.getCode() + "-R02-P02-N1-A",
                wh.getCode() + "-R02-P01-N1-A");
    }

    @Test
    void blockLotRequiresReasonAndUnblockRestores() {
        WarehouseEntity wh = warehouse("WF4");
        location(wh, "RSD", "R01", "P01", "N1", "A", bd(1000), bd(2), null, null);
        DepositorEntity dep = depositor("Depositor F4", "15151515000154");
        SkuEntity sku = sku(dep, "F4-SKU", "PACK", true, false, null, null, "0.01");
        putStock(wh, dep, sku, wh.getCode() + "-R01-P01-N1-A", "L-9", null, bd(30), StockEntity.StockStatus.AVAILABLE);

        assertThatThrownBy(() -> stockService.blockLot(sku.getId(), "L-9", "  ", "supervisor"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("reason");

        LotBlockEntity block = stockService.blockLot(sku.getId(), "L-9", "Quality hold", "supervisor");
        assertThat(block.isActive()).isTrue();
        var balances = stocks.findBySkuId(sku.getId());
        assertThat(balances).allSatisfy(s -> {
            if ("L-9".equals(s.getLotCode())) {
                assertThat(s.getStatus()).isEqualTo(StockEntity.StockStatus.BLOCKED);
            }
        });

        stockService.unblockLot(sku.getId(), "L-9", "supervisor");
        assertThat(stocks.findBySkuId(sku.getId()))
                .allSatisfy(s -> assertThat(s.getStatus()).isEqualTo(StockEntity.StockStatus.AVAILABLE));
    }

    private static BigDecimal bd(double value) {
        return BigDecimal.valueOf(value);
    }
}
