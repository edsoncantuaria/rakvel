package com.rakvel.wms.billing;

import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.master.ContractEntity;
import com.rakvel.wms.master.ContractRepository;
import com.rakvel.wms.master.DepositorEntity;
import com.rakvel.wms.master.DepositorRepository;
import com.rakvel.wms.master.TariffLineEntity;
import com.rakvel.wms.outbound.OrderEntity;
import com.rakvel.wms.outbound.OrderRepository;
import com.rakvel.wms.stock.MovementEntity;
import com.rakvel.wms.stock.MovementRepository;
import com.rakvel.wms.stock.OccupancyDailyEntity;
import com.rakvel.wms.stock.OccupancyDailyRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 3PL billing calculation for a depositor + period, built from real data:
 * daily occupancy (pallet-day, m³-day), inbound moves (IN), outbound moves
 * (OUT lines/units), VAS entries, and the contract monthly minimum.
 */
@Service
public class BillingService {

    private final DepositorRepository depositors;
    private final ContractRepository contracts;
    private final OccupancyDailyRepository occupancy;
    private final MovementRepository movements;
    private final OrderRepository orders;
    private final ServiceEntryRepository serviceEntries;

    public BillingService(DepositorRepository depositors, ContractRepository contracts,
                          OccupancyDailyRepository occupancy, MovementRepository movements,
                          OrderRepository orders, ServiceEntryRepository serviceEntries) {
        this.depositors = depositors;
        this.contracts = contracts;
        this.occupancy = occupancy;
        this.movements = movements;
        this.orders = orders;
        this.serviceEntries = serviceEntries;
    }

    public record CalculationLine(String service, String description, BigDecimal qty,
                                  BigDecimal unitPrice, BigDecimal amount, String calcDetail) {}

    public record Calculation(DepositorEntity depositor, ContractEntity contract,
                              LocalDate periodStart, LocalDate periodEnd,
                              List<CalculationLine> lines, BigDecimal subtotal,
                              BigDecimal minimumApplied, BigDecimal total) {}

    @Transactional
    public Calculation calculate(Long depositorId, LocalDate periodStart, LocalDate periodEnd) {
        DepositorEntity depositor = depositors.findById(depositorId)
                .orElseThrow(() -> ApiException.notFound("depositor_not_found", "Depositor not found"));
        ContractEntity contract = contracts.findByDepositorIdAndActiveTrue(depositorId)
                .orElseThrow(() -> ApiException.conflict("no_contract",
                        "This depositor has no active contract with tariff lines"));
        if (!periodEnd.isAfter(periodStart)) {
            throw ApiException.badRequest("invalid_period", "The period end must be after the start");
        }

        List<CalculationLine> lines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;

        // 1. Storage: sum of daily occupancy over the period.
        Optional<TariffLineEntity> palletDay = tariff(contract, TariffLineEntity.Service.STORAGE_PALLET_DAY);
        Optional<TariffLineEntity> m3Day = tariff(contract, TariffLineEntity.Service.STORAGE_M3_DAY);
        List<OccupancyDailyEntity> days = occupancy.findRange(depositorId, periodStart, periodEnd);
        if (palletDay.isPresent()) {
            BigDecimal pallets = days.stream().map(OccupancyDailyEntity::getPallets)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(4, RoundingMode.HALF_UP);
            BigDecimal amount = pallets.multiply(palletDay.get().getPrice())
                    .setScale(2, RoundingMode.HALF_UP);
            lines.add(new CalculationLine("STORAGE_PALLET_DAY",
                    "Pallet-day storage", pallets, palletDay.get().getPrice(), amount,
                    pallets.toPlainString() + " pallet-days × " + money(palletDay.get().getPrice())));
        }
        if (m3Day.isPresent()) {
            BigDecimal m3 = days.stream().map(OccupancyDailyEntity::getVolumeM3)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(4, RoundingMode.HALF_UP);
            BigDecimal amount = m3.multiply(m3Day.get().getPrice()).setScale(2, RoundingMode.HALF_UP);
            lines.add(new CalculationLine("STORAGE_M3_DAY",
                    "Cubic-meter-day storage", m3, m3Day.get().getPrice(), amount,
                    m3.toPlainString() + " m³-days × " + money(m3Day.get().getPrice())));
        }

        // 2. Receiving (IN) in the period.
        Instant start = periodStart.atStartOfDay(ZoneId.of("UTC")).toInstant();
        Instant end = periodEnd.plusDays(1).atStartOfDay(ZoneId.of("UTC")).toInstant();
        List<MovementEntity> receipts = movements.findByTypeAndAtBetween(
                MovementEntity.MovementType.RECEIPT, start, end);
        List<MovementEntity> periodReceipts = filterDepositor(receipts, depositorId);
        tariff(contract, TariffLineEntity.Service.RECEIVING_UNIT).ifPresent(t -> {
            BigDecimal units = periodReceipts.stream().map(MovementEntity::getQty)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (units.signum() > 0) {
                BigDecimal amount = units.multiply(t.getPrice()).setScale(2, RoundingMode.HALF_UP);
                lines.add(new CalculationLine("RECEIVING_UNIT", "Receiving per unit", units, t.getPrice(),
                        amount, units.toPlainString() + " units received × " + money(t.getPrice())));
            }
        });
        tariff(contract, TariffLineEntity.Service.RECEIVING_PALLET).ifPresent(t -> {
            BigDecimal pallets = periodReceipts.stream().map(MovementEntity::getPallets)
                    .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(4, RoundingMode.HALF_UP);
            if (pallets.signum() > 0) {
                BigDecimal amount = pallets.multiply(t.getPrice()).setScale(2, RoundingMode.HALF_UP);
                lines.add(new CalculationLine("RECEIVING_PALLET", "Receiving per pallet", pallets,
                        t.getPrice(), amount, pallets.toPlainString() + " pallets received × "
                        + money(t.getPrice())));
            }
        });

        // 3. Picking (OUT): shipped orders in the period, per line and per unit.
        List<OrderEntity> shipped = orders.findByStatus(OrderEntity.OrderStatus.SHIPPED).stream()
                .filter(o -> o.getDepositor().getId().equals(depositorId))
                .filter(o -> o.getShippedAt() != null
                        && !o.getShippedAt().isBefore(start) && o.getShippedAt().isBefore(end))
                .toList();
        tariff(contract, TariffLineEntity.Service.PICKING_LINE).ifPresent(t -> {
            BigDecimal linesCount = BigDecimal.valueOf(shipped.stream()
                    .mapToLong(o -> o.getItems().size()).sum());
            if (linesCount.signum() > 0) {
                BigDecimal amount = linesCount.multiply(t.getPrice()).setScale(2, RoundingMode.HALF_UP);
                lines.add(new CalculationLine("PICKING_LINE", "Picking per line", linesCount, t.getPrice(),
                        amount, linesCount.toPlainString() + " lines × " + money(t.getPrice())));
            }
        });
        tariff(contract, TariffLineEntity.Service.PICKING_UNIT).ifPresent(t -> {
            BigDecimal units = shipped.stream()
                    .flatMap(o -> o.getItems().stream())
                    .map(i -> i.getPickedQty().signum() > 0 ? i.getPickedQty() : i.getQty())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (units.signum() > 0) {
                BigDecimal amount = units.multiply(t.getPrice()).setScale(2, RoundingMode.HALF_UP);
                lines.add(new CalculationLine("PICKING_UNIT", "Picking per unit", units, t.getPrice(),
                        amount, units.toPlainString() + " units × " + money(t.getPrice())));
            }
        });

        // 4. VAS / handling entries not billed yet.
        List<ServiceEntryEntity> vas = serviceEntries
                .findByDepositorIdAndDayBetweenAndInvoiceIdIsNull(depositorId, periodStart, periodEnd);
        tariff(contract, TariffLineEntity.Service.HANDLING_VAS).ifPresent(t -> {
            for (ServiceEntryEntity entry : vas) {
                BigDecimal amount = entry.getQty().multiply(t.getPrice()).setScale(2, RoundingMode.HALF_UP);
                lines.add(new CalculationLine("HANDLING_VAS", "VAS: " + entry.getDescription(),
                        entry.getQty(), t.getPrice(), amount,
                        entry.getQty().toPlainString() + " units (" + entry.getDay() + ") × "
                                + money(t.getPrice())));
            }
        });

        for (CalculationLine line : lines) {
            subtotal = subtotal.add(line.amount());
        }

        // 5. Monthly minimum.
        BigDecimal minimumApplied = BigDecimal.ZERO;
        BigDecimal minimum = contract.getMonthlyMinimum() == null ? BigDecimal.ZERO : contract.getMonthlyMinimum();
        if (minimum.compareTo(subtotal) > 0) {
            minimumApplied = minimum.subtract(subtotal);
            lines.add(new CalculationLine("MINIMUM", "Contract monthly minimum",
                    BigDecimal.ONE, minimumApplied, minimumApplied,
                    "Services " + money(subtotal) + " < minimum " + money(minimum)
                            + " → difference " + money(minimumApplied)));
        }

        BigDecimal total = subtotal.add(minimumApplied).setScale(2, RoundingMode.HALF_UP);
        return new Calculation(depositor, contract, periodStart, periodEnd, lines, subtotal,
                minimumApplied, total);
    }

    private Optional<TariffLineEntity> tariff(ContractEntity contract, TariffLineEntity.Service service) {
        return contract.getTariffLines().stream()
                .filter(t -> t.getService() == service).findFirst();
    }

    private List<MovementEntity> filterDepositor(List<MovementEntity> list, Long depositorId) {
        return list.stream().filter(m -> m.getDepositorId().equals(depositorId)).toList();
    }

    static String money(BigDecimal value) {
        return "R$ " + value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
