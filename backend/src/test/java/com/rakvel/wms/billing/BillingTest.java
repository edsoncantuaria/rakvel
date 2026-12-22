package com.rakvel.wms.billing;

import com.rakvel.wms.TestBase;
import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.master.*;
import com.rakvel.wms.outbound.OrderEntity;
import com.rakvel.wms.outbound.OrderItemEntity;
import com.rakvel.wms.outbound.OrderRepository;
import com.rakvel.wms.stock.OccupancyDailyEntity;
import com.rakvel.wms.stock.OccupancyDailyRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * 3PL billing: pallet-day storage from daily occupancy, picking lines/units,
 * VAS entries, monthly minimum, installments and partial payments.
 */
class BillingTest extends TestBase {

    @Autowired
    private BillingService billing;
    @Autowired
    private InvoiceService invoices;
    @Autowired
    private OccupancyDailyRepository occupancy;
    @Autowired
    private OrderRepository orders;
    @Autowired
    private ServiceEntryRepository serviceEntries;

    private static final Map<TariffLineEntity.Service, String> TARIFFS = Map.of(
            TariffLineEntity.Service.STORAGE_PALLET_DAY, "2.00",
            TariffLineEntity.Service.PICKING_LINE, "1.50",
            TariffLineEntity.Service.PICKING_UNIT, "0.10",
            TariffLineEntity.Service.HANDLING_VAS, "0.90");

    @Test
    void calculationShowsMemoryAndAppliesMonthlyMinimum() {
        WarehouseEntity wh = warehouse("WBL");
        DepositorEntity dep = depositor("Depositor BL", "21212121000112");
        contract(dep, new BigDecimal("100.00"), TARIFFS);
        SkuEntity sku = sku(dep, "BL-SKU", "PACK", false, false, null, null, "0.50");

        // Occupancy: 2 pallets for 10 days within the last month = 20 pallet-days → R$ 40.
        LocalDate start = LocalDate.now().minusDays(20);
        for (int i = 0; i < 10; i++) {
            OccupancyDailyEntity row = new OccupancyDailyEntity();
            row.setDay(start.plusDays(i));
            row.setWarehouseId(wh.getId());
            row.setDepositorId(dep.getId());
            row.setPallets(new BigDecimal("2.0000"));
            row.setVolumeM3(new BigDecimal("4.0000"));
            occupancy.save(row);
        }

        // One shipped order, 2 lines, 10 units total, shipped within the period.
        OrderEntity order = new OrderEntity();
        order.setNumber("ORD-BL-1");
        order.setWarehouseId(wh.getId());
        order.setDepositor(dep);
        order.setCarrierName("Carrier");
        order.setCreatedBy("test");
        order.setStatus(OrderEntity.OrderStatus.SHIPPED);
        // Ship in the middle of the period (UTC-safe).
        order.setShippedAt(java.time.Instant.now().minusSeconds(86400));
        OrderItemEntity item1 = new OrderItemEntity();
        item1.setOrder(order);
        item1.setSku(sku);
        item1.setQty(new BigDecimal("6"));
        item1.setPickedQty(new BigDecimal("6"));
        OrderItemEntity item2 = new OrderItemEntity();
        item2.setOrder(order);
        item2.setSku(sku);
        item2.setQty(new BigDecimal("4"));
        item2.setPickedQty(new BigDecimal("4"));
        order.getItems().add(item1);
        order.getItems().add(item2);
        orders.save(order);

        // VAS entry: 5 units × 0.90 = R$ 4.50.
        ServiceEntryEntity vas = new ServiceEntryEntity();
        vas.setDepositor(dep);
        vas.setDay(LocalDate.now().minusDays(5));
        vas.setDescription("Labeling (sample)");
        vas.setQty(new BigDecimal("5"));
        vas.setCreatedBy("test");
        serviceEntries.save(vas);

        var calc = billing.calculate(dep.getId(), start, LocalDate.now());
        // Expected: 20×2.00 = 40.00 + 2 lines×1.50 = 3.00 + 10 units×0.10 = 1.00 + 5×0.90 = 4.50 → 48.50
        assertThat(calc.subtotal()).isEqualByComparingTo(new BigDecimal("48.50"));
        // Below the minimum of 100 → difference 51.50 applied.
        assertThat(calc.minimumApplied()).isEqualByComparingTo(new BigDecimal("51.50"));
        assertThat(calc.total()).isEqualByComparingTo(new BigDecimal("100.00"));
        assertThat(calc.lines()).anySatisfy(l ->
                assertThat(l.service()).isEqualTo("MINIMUM"));
        // Memory of calculation is line by line and readable.
        assertThat(calc.lines()).allSatisfy(l -> assertThat(l.calcDetail()).isNotBlank());
        var minimumLine = calc.lines().stream().filter(l -> l.service().equals("MINIMUM")).findFirst().orElseThrow();
        assertThat(minimumLine.calcDetail()).contains("48.50").contains("100.00");
    }

    @Test
    void noMinimumWhenServicesExceedTheFloor() {
        WarehouseEntity wh = warehouse("WB2");
        DepositorEntity dep = depositor("Depositor B2", "22222222000111");
        contract(dep, new BigDecimal("10.00"), TARIFFS);
        LocalDate start = LocalDate.now().minusDays(15);
        for (int i = 0; i < 12; i++) {
            OccupancyDailyEntity row = new OccupancyDailyEntity();
            row.setDay(start.plusDays(i));
            row.setWarehouseId(wh.getId());
            row.setDepositorId(dep.getId());
            row.setPallets(new BigDecimal("10.0000")); // 120 pallet-days × 2.00 = 240.00
            row.setVolumeM3(BigDecimal.ZERO);
            occupancy.save(row);
        }
        var calc = billing.calculate(dep.getId(), start, LocalDate.now());
        assertThat(calc.subtotal()).isEqualByComparingTo(new BigDecimal("240.00"));
        assertThat(calc.minimumApplied()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(calc.total()).isEqualByComparingTo(new BigDecimal("240.00"));
    }

    @Test
    void calculateWithoutContractConflicts() {
        WarehouseEntity wh = warehouse("WB3");
        DepositorEntity dep = depositor("Depositor B3", "23232323000113");
        assertThatThrownBy(() -> billing.calculate(dep.getId(), LocalDate.now().minusDays(1), LocalDate.now()))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("no active contract");
    }

    @Test
    void invoiceSplitsInstallmentsAndAcceptsPartialPayments() {
        WarehouseEntity wh = warehouse("WB4");
        DepositorEntity dep = depositor("Depositor B4", "24242424000114");
        contract(dep, new BigDecimal("120.00"), TARIFFS);
        LocalDate start = LocalDate.now().minusDays(10);
        for (int i = 0; i < 10; i++) {
            OccupancyDailyEntity row = new OccupancyDailyEntity();
            row.setDay(start.plusDays(i));
            row.setWarehouseId(wh.getId());
            row.setDepositorId(dep.getId());
            row.setPallets(new BigDecimal("10.0000")); // 100 × 2.00 = 200
            row.setVolumeM3(BigDecimal.ZERO);
            occupancy.save(row);
        }

        InvoiceEntity invoice = invoices.issue(dep.getId(), start, LocalDate.now(), 3, "tester");
        assertThat(invoice.getTotal()).isEqualByComparingTo(new BigDecimal("200.00"));
        var installments = invoices.installments(invoice.getId());
        assertThat(installments).hasSize(3);
        // 200/3 → 66.66, 66.66, 66.68 (last absorbs rounding).
        assertThat(installments.get(0).getAmount()).isEqualByComparingTo(new BigDecimal("66.66"));
        assertThat(installments.get(2).getAmount()).isEqualByComparingTo(new BigDecimal("66.68"));
        assertThat(installments.stream().map(InstallmentEntity::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo(new BigDecimal("200.00"));

        // Partial payment: 50 → first installment partially paid (66.66 due).
        var afterPartial = invoices.registerPayment(invoice.getId(), new BigDecimal("50.00"),
                "PIX", "manual", null, "partial", "tester");
        assertThat((BigDecimal) afterPartial.get("outstanding")).isEqualByComparingTo(new BigDecimal("150.00"));
        var installments2 = invoices.installments(invoice.getId());
        assertThat(installments2.get(0).getStatus()).isEqualTo(InstallmentEntity.Status.PARTIAL);
        assertThat(installments2.get(1).getStatus()).isEqualTo(InstallmentEntity.Status.PENDING);
        assertThat(installments2.get(0).getPaidTotal()).isEqualByComparingTo(new BigDecimal("50.00"));

        // Overpayment rejected.
        assertThatThrownBy(() -> invoices.registerPayment(invoice.getId(), new BigDecimal("999.00"),
                "PIX", "manual", null, null, "tester"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("outstanding");

        // Second partial completes the invoice.
        invoices.registerPayment(invoice.getId(), new BigDecimal("150.00"), "TRANSFER",
                "manual", null, "balance", "tester");
        InvoiceEntity reloaded = invoices.invoice(invoice.getId());
        assertThat(reloaded.getPaidTotal()).isEqualByComparingTo(new BigDecimal("200.00"));
        assertThat(invoices.installments(invoice.getId()))
                .allSatisfy(i -> assertThat(i.getStatus()).isEqualTo(InstallmentEntity.Status.PAID));

        // Canceling preserves the paid history.
        invoices.cancel(invoice.getId(), "tester");
        assertThat(invoices.invoice(invoice.getId()).getStatus()).isEqualTo(InvoiceEntity.Status.CANCELED);
        assertThat(invoices.payments(invoice.getId())).hasSize(2);
    }

    @Test
    void issueRequiresPositiveTotalAndValidInstallmentRange() {
        WarehouseEntity wh = warehouse("WB5");
        DepositorEntity dep = depositor("Depositor B5", "25252525000115");
        contract(dep, BigDecimal.ZERO, new LinkedHashMap<>(Map.of(
                TariffLineEntity.Service.STORAGE_PALLET_DAY, "1.00")));
        LocalDate start = LocalDate.now().minusDays(3);
        assertThatThrownBy(() -> invoices.issue(dep.getId(), start, LocalDate.now(), 1, "tester"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("zero");

        for (int i = 0; i < 2; i++) {
            OccupancyDailyEntity row = new OccupancyDailyEntity();
            row.setDay(start.plusDays(i));
            row.setWarehouseId(wh.getId());
            row.setDepositorId(dep.getId());
            row.setPallets(new BigDecimal("50.0000"));
            row.setVolumeM3(BigDecimal.ZERO);
            occupancy.save(row);
        }
        assertThatThrownBy(() -> invoices.issue(dep.getId(), start, LocalDate.now(), 13, "tester"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("1 to 12");
    }
}
