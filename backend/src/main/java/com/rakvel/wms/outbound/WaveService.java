package com.rakvel.wms.outbound;

import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.common.Ids;
import com.rakvel.wms.master.LocationEntity;
import com.rakvel.wms.master.LocationRepository;
import com.rakvel.wms.master.WarehouseRepository;
import com.rakvel.wms.stock.StockEntity;
import com.rakvel.wms.stock.StockService;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Wave formation and allocation. Allocation rule: FEFO (earliest expiry first,
 * no expiry last) or FIFO (earliest receipt first). Reserved stock leaves the
 * AVAILABLE pool. Pick route is ordered in serpentine by street / building /
 * level (even streets walk buildings ascending, odd streets descending).
 */
@Service
public class WaveService {

    private final OrderRepository orders;
    private final WaveRepository waves;
    private final AllocationRepository allocations;
    private final PickTaskRepository pickTasks;
    private final ShipmentRepository shipments;
    private final LocationRepository locations;
    private final WarehouseRepository warehouses;
    private final StockService stockService;

    public WaveService(OrderRepository orders, WaveRepository waves, AllocationRepository allocations,
                       PickTaskRepository pickTasks, ShipmentRepository shipments,
                       LocationRepository locations, WarehouseRepository warehouses,
                       StockService stockService) {
        this.orders = orders;
        this.waves = waves;
        this.allocations = allocations;
        this.pickTasks = pickTasks;
        this.shipments = shipments;
        this.locations = locations;
        this.warehouses = warehouses;
        this.stockService = stockService;
    }

    /** Orders eligible for a wave at this warehouse: draft-status only. */
    public List<OrderEntity> eligible(Long warehouseId, String carrier, Instant windowFrom,
                                      Instant windowTo, String priority) {
        List<OrderEntity> list = orders.findByWarehouseIdAndStatus(warehouseId, OrderEntity.OrderStatus.DRAFT);
        return list.stream()
                .filter(o -> carrier == null || carrier.isBlank()
                        || o.getCarrierName().equalsIgnoreCase(carrier))
                .filter(o -> priority == null || priority.isBlank()
                        || o.getPriority().name().equalsIgnoreCase(priority))
                .filter(o -> {
                    if (windowFrom != null && o.getShipWindow() != null
                            && o.getShipWindow().isBefore(windowFrom)) return false;
                    if (windowTo != null && o.getShipWindow() != null
                            && o.getShipWindow().isAfter(windowTo)) return false;
                    return true;
                })
                .toList();
    }

    /** Creates the wave, allocates stock and generates the serpentine pick route. */
    @Transactional
    public WaveEntity createWave(Long warehouseId, String carrier, Instant windowFrom, Instant windowTo,
                                 String priority, String allocationRule, String createdBy) {
        List<OrderEntity> candidates = eligible(warehouseId, carrier, windowFrom, windowTo, priority);
        if (candidates.isEmpty()) {
            throw ApiException.conflict("no_orders", "No draft orders match these criteria");
        }
        WaveEntity wave = new WaveEntity();
        wave.setCode(Ids.padded("WAV-", waves.count() + 1, 5));
        wave.setWarehouseId(warehouseId);
        wave.setCarrierFilter(carrier);
        wave.setWindowFrom(windowFrom);
        wave.setWindowTo(windowTo);
        wave.setPriorityFilter(priority);
        wave.setAllocationRule("FIFO".equalsIgnoreCase(allocationRule) ? "FIFO" : "FEFO");
        wave.setCriteria(describeCriteria(carrier, windowFrom, windowTo, priority, wave.getAllocationRule(),
                candidates.size()));
        waves.save(wave);

        List<AllocationEntity> created = new ArrayList<>();
        StringBuilder allocationLog = new StringBuilder();
        for (OrderEntity order : candidates) {
            order.setStatus(OrderEntity.OrderStatus.ALLOCATED);
            orders.save(order);
            for (OrderItemEntity item : order.getItems()) {
                BigDecimal remaining = item.getQty();
                List<StockEntity> pool = "FIFO".equals(wave.getAllocationRule())
                        ? stockService.fifoCandidates(item.getSku().getId())
                        : stockService.fefoCandidates(item.getSku().getId());
                for (StockEntity s : pool) {
                    if (remaining.compareTo(BigDecimal.ZERO) <= 0) break;
                    if (!s.getDepositorId().equals(order.getDepositor().getId())) continue;
                    if (!s.getWarehouseId().equals(warehouseId)) continue;
                    if (s.getStatus() != StockEntity.StockStatus.AVAILABLE) continue;
                    if (stockService.isLotBlocked(s.getSkuId(), s.getLotCode())) continue;
                    BigDecimal take = s.getQty().min(remaining);
                    AllocationEntity allocation = new AllocationEntity();
                    allocation.setWave(wave);
                    allocation.setOrderItem(item);
                    allocation.setLocationCode(s.getLocationCode());
                    allocation.setLotCode(s.getLotCode());
                    allocation.setExpiryDate(s.getExpiryDate());
                    allocation.setQty(take);
                    allocations.save(allocation);
                    created.add(allocation);
                    remaining = remaining.subtract(take);
                    reserve(s, take);
                }
                if (remaining.compareTo(BigDecimal.ZERO) > 0) {
                    allocationLog.append("Short ").append(remaining.stripTrailingZeros().toPlainString())
                            .append(" of ").append(item.getSku().getCode())
                            .append(" for order ").append(order.getNumber()).append("; ");
                }
            }
        }
        if (created.isEmpty()) {
            throw ApiException.conflict("allocation_failed",
                    "No stock could be allocated" + (allocationLog.length() > 0
                            ? " — " + allocationLog : ""));
        }
        buildPickRoute(wave, created);
        wave.setStatus(WaveEntity.Status.RELEASED);
        wave.setReleasedAt(Instant.now());
        waves.save(wave);
        return wave;
    }

    /** Moves qty from AVAILABLE to RESERVED at the same address/lot. */
    private void reserve(StockEntity source, BigDecimal qty) {
        if (source.getQty().compareTo(qty) == 0) {
            source.setStatus(StockEntity.StockStatus.RESERVED);
            return;
        }
        source.setQty(source.getQty().subtract(qty));
        // Split: reserved portion becomes a new stock row at the same address.
        StockEntity reserved = new StockEntity();
        reserved.setWarehouseId(source.getWarehouseId());
        reserved.setDepositorId(source.getDepositorId());
        reserved.setSkuId(source.getSkuId());
        reserved.setLocationCode(source.getLocationCode());
        reserved.setLotCode(source.getLotCode());
        reserved.setExpiryDate(source.getExpiryDate());
        reserved.setStatus(StockEntity.StockStatus.RESERVED);
        reserved.setQty(qty);
        reserved.setCreatedAt(source.getCreatedAt());
        // pallets/volume derived on demand by reporting queries; keep proportional
        var sku = stockService.sku(source.getSkuId());
        reserved.setPallets(sku.getPalletFactor().multiply(qty));
        reserved.setVolumeM3(sku.getUnitVolumeM3().multiply(qty));
        stockService.save(reserved);
    }

    /** Serpentine route: streets ascending, buildings alternate by street parity, levels ascending. */
    static int serpentineCompare(LocationEntity a, LocationEntity b) {
        int streetA = PutawayNumber.street(a.getStreet());
        int streetB = PutawayNumber.street(b.getStreet());
        if (streetA != streetB) return Integer.compare(streetA, streetB);
        int buildingA = PutawayNumber.building(a.getBuilding());
        int buildingB = PutawayNumber.building(b.getBuilding());
        boolean ascending = streetA % 2 == 1; // street 1 ascends, street 2 descends…
        int cmp = ascending ? Integer.compare(buildingA, buildingB) : Integer.compare(buildingB, buildingA);
        if (cmp != 0) return cmp;
        int levelCmp = Integer.compare(PutawayNumber.level(a.getLevel()), PutawayNumber.level(b.getLevel()));
        if (levelCmp != 0) return levelCmp;
        return a.getPosition().compareTo(b.getPosition());
    }

    private void buildPickRoute(WaveEntity wave, List<AllocationEntity> created) {
        List<AllocationEntity> ordered = new ArrayList<>(created);
        ordered.sort(Comparator.comparing(a -> a.getLocationCode()));
        List<AllocationEntity> sorted = new ArrayList<>(ordered);
        sorted.sort((a, b) -> {
            LocationEntity la = locations.findByCode(a.getLocationCode()).orElse(null);
            LocationEntity lb = locations.findByCode(b.getLocationCode()).orElse(null);
            if (la != null && lb != null) return serpentineCompare(la, lb);
            return a.getLocationCode().compareTo(b.getLocationCode());
        });
        int sequence = 1;
        for (AllocationEntity allocation : sorted) {
            PickTaskEntity task = new PickTaskEntity();
            task.setWave(wave);
            task.setAllocation(allocation);
            task.setPickSequence(sequence++);
            task.setLocationCode(allocation.getLocationCode());
            task.setLotCode(allocation.getLotCode());
            task.setQty(allocation.getQty());
            pickTasks.save(task);
        }
    }

    private String describeCriteria(String carrier, Instant from, Instant to, String priority,
                                    String rule, int orderCount) {
        List<String> parts = new ArrayList<>();
        parts.add(orderCount + " orders");
        if (carrier != null && !carrier.isBlank()) parts.add("carrier " + carrier);
        if (from != null && to != null) parts.add("window " + from + " → " + to);
        if (priority != null && !priority.isBlank()) parts.add("priority " + priority);
        parts.add(rule);
        return String.join(", ", parts);
    }
}

/** Numeric extraction helpers shared by the route ordering. */
final class PutawayNumber {
    private PutawayNumber() {
    }

    static int street(String value) {
        return digits(value, 9999);
    }

    static int building(String value) {
        return digits(value, 999);
    }

    static int level(String value) {
        return digits(value, 99);
    }

    private static int digits(String value, int fallback) {
        try {
            String d = value.replaceAll("\\D", "");
            return d.isEmpty() ? fallback : Integer.parseInt(d);
        } catch (Exception e) {
            return fallback;
        }
    }
}
