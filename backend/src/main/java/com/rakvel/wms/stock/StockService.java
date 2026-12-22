package com.rakvel.wms.stock;

import com.rakvel.wms.auth.RakvelAuthFilter;
import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.master.LocationEntity;
import com.rakvel.wms.master.LocationRepository;
import com.rakvel.wms.master.SkuEntity;
import com.rakvel.wms.master.SkuRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/**
 * All stock mutations go through this service so that the kardex, the daily
 * occupancy snapshot and location statuses stay consistent.
 */
@Service
public class StockService {

    private final StockRepository stocks;
    private final MovementRepository movements;
    private final LotBlockRepository lotBlocks;
    private final OccupancyDailyRepository occupancy;
    private final LocationRepository locations;
    private final SkuRepository skus;

    public StockService(StockRepository stocks, MovementRepository movements,
                        LotBlockRepository lotBlocks, OccupancyDailyRepository occupancy,
                        LocationRepository locations, SkuRepository skus) {
        this.stocks = stocks;
        this.movements = movements;
        this.lotBlocks = lotBlocks;
        this.occupancy = occupancy;
        this.locations = locations;
        this.skus = skus;
    }

    public SkuEntity sku(Long id) {
        return skus.findById(id).orElseThrow(() -> ApiException.notFound("sku_not_found", "SKU not found"));
    }

    /** Direct row write for services that compose their own stock logic (reservations). */
    @Transactional
    public StockEntity save(StockEntity stock) {
        return stocks.save(stock);
    }

    // ------------------------------------------------------------------ mutations

    /** Goods received into a staging/quarantine address. */
    @Transactional
    public MovementEntity receive(Long warehouseId, Long depositorId, SkuEntity sku,
                                  String locationCode, String lotCode, LocalDate expiryDate,
                                  BigDecimal qty, String reference, String note) {
        return move(warehouseId, depositorId, sku, locationCode, locationCode, lotCode, expiryDate,
                qty, MovementEntity.MovementType.RECEIPT, null, reference, note,
                StockEntity.StockStatus.QUARANTINE, null);
    }

    /** Directed putaway: confirm the suggested address and free the staging position. */
    @Transactional
    public MovementEntity putaway(Long warehouseId, Long depositorId, SkuEntity sku,
                                  String fromLocation, String toLocation, String lotCode,
                                  LocalDate expiryDate, BigDecimal qty, String reference) {
        return move(warehouseId, depositorId, sku, fromLocation, toLocation, lotCode, expiryDate,
                qty, MovementEntity.MovementType.PUTAWAY, null, reference, null,
                StockEntity.StockStatus.AVAILABLE, null);
    }

    @Transactional
    public MovementEntity transfer(Long warehouseId, Long depositorId, SkuEntity sku,
                                   String fromLocation, String toLocation, String lotCode,
                                   LocalDate expiryDate, BigDecimal qty, String note) {
        if (fromLocation.equalsIgnoreCase(toLocation)) {
            throw ApiException.badRequest("same_location", "Source and destination address are the same");
        }
        LocationEntity sourceLocation = locations.findByCode(fromLocation)
                .orElseThrow(() -> ApiException.notFound("location_not_found", "Source address not found"));
        Long effectiveWarehouse = warehouseId != null ? warehouseId : sourceLocation.getWarehouse().getId();
        StockEntity source = stocks.findFirstBySkuIdAndLocationCodeAndLotCodeAndStatus(
                        sku.getId(), fromLocation, lotCode, StockEntity.StockStatus.AVAILABLE)
                .orElseThrow(() -> ApiException.badRequest("stock_not_found",
                        "No available stock of this SKU and lot at the source address"));
        if (source.getQty().compareTo(qty) < 0) {
            throw ApiException.badRequest("insufficient_stock",
                    "Source address holds only " + source.getQty().stripTrailingZeros().toPlainString() + " "
                            + sku.getUnit());
        }
        LocationEntity destination = locations.findByCode(toLocation)
                .orElseThrow(() -> ApiException.notFound("location_not_found", "Destination address not found"));
        if (destination.getStatus() == LocationEntity.LocStatus.BLOCKED) {
            throw ApiException.badRequest("location_blocked", "Destination address is blocked");
        }
        return move(effectiveWarehouse, depositorId, sku, fromLocation, toLocation, lotCode, expiryDate,
                qty, MovementEntity.MovementType.TRANSFER, null, null, note,
                null, null);
    }

    /** Inventory adjustment with mandatory reason; creates the kardex entry. */
    @Transactional
    public MovementEntity adjust(Long warehouseId, Long depositorId, SkuEntity sku,
                                 String locationCode, String lotCode, LocalDate expiryDate,
                                 BigDecimal diff, String reason, String reference) {
        if (reason == null || reason.isBlank()) {
            throw ApiException.badRequest("reason_required", "An adjustment reason is mandatory");
        }
        if (diff.signum() == 0) {
            throw ApiException.badRequest("no_difference", "The adjustment difference is zero");
        }
        MovementEntity.MovementType type = diff.signum() > 0
                ? MovementEntity.MovementType.ADJUST_IN
                : MovementEntity.MovementType.ADJUST_OUT;
        // In: stock appears at the address. Out: stock leaves the address.
        return move(warehouseId, depositorId, sku,
                diff.signum() > 0 ? null : locationCode,
                diff.signum() > 0 ? locationCode : null,
                lotCode, expiryDate, diff.abs(), type, null, reference, reason, null, null);
    }

    @Transactional
    public MovementEntity ship(Long warehouseId, Long depositorId, SkuEntity sku,
                               String locationCode, String lotCode, LocalDate expiryDate,
                               BigDecimal qty, Long orderId, String reference) {
        return move(warehouseId, depositorId, sku, locationCode, null, lotCode, expiryDate,
                qty, MovementEntity.MovementType.SHIP, orderId, reference, null,
                null, null);
    }

    @Transactional
    public MovementEntity quarantine(Long warehouseId, Long depositorId, SkuEntity sku,
                                     String fromLocation, String toLocation, String lotCode,
                                     LocalDate expiryDate, BigDecimal qty, String note) {
        return move(warehouseId, depositorId, sku, fromLocation, toLocation, lotCode, expiryDate,
                qty, MovementEntity.MovementType.QUARANTINE, null, null, note,
                StockEntity.StockStatus.QUARANTINE, null);
    }

    /**
     * Core stock mutation: reduces at source (when different), increases at
     * destination with the target status, records the kardex movement and
     * refreshes today's occupancy snapshot.
     */
    @Transactional
    public MovementEntity move(Long warehouseId, Long depositorId, SkuEntity sku,
                               String fromLocation, String toLocation, String lotCode,
                               LocalDate expiryDate, BigDecimal qty,
                               MovementEntity.MovementType type, Long orderId, String reference,
                               String note, StockEntity.StockStatus targetStatus,
                               String actorOverride) {
        if (qty.compareTo(BigDecimal.ZERO) <= 0) {
            throw ApiException.badRequest("qty_positive", "Quantity must be greater than zero");
        }
        boolean moves = fromLocation != null && toLocation != null && !fromLocation.equalsIgnoreCase(toLocation);
        boolean reduceOnly = type == MovementEntity.MovementType.SHIP
                || type == MovementEntity.MovementType.ADJUST_OUT;
        if ((moves || reduceOnly) && fromLocation != null) {
            StockEntity.StockStatus preferred = type == MovementEntity.MovementType.SHIP
                    ? StockEntity.StockStatus.RESERVED : null;
            reduceAt(fromLocation, sku, lotCode, qty, preferred);
        }
        if (toLocation != null) {
            increaseAt(warehouseId, depositorId, toLocation, sku, lotCode, expiryDate, qty, targetStatus);
        }
        String actor;
        try {
            actor = actorOverride != null ? actorOverride : RakvelAuthFilter.currentActor();
        } catch (Exception e) {
            actor = "system";
        }
        BigDecimal pallets = sku.getPalletFactor().multiply(qty).setScale(4, RoundingMode.HALF_UP);
        BigDecimal volume = sku.getUnitVolumeM3().multiply(qty).setScale(4, RoundingMode.HALF_UP);
        MovementEntity m = new MovementEntity();
        m.setWarehouseId(warehouseId);
        m.setDepositorId(depositorId);
        m.setSkuId(sku.getId());
        m.setLotCode(lotCode);
        m.setExpiryDate(expiryDate);
        m.setFromLocation(fromLocation);
        m.setToLocation(toLocation);
        m.setType(type);
        m.setQty(qty);
        m.setPallets(pallets);
        m.setVolumeM3(volume);
        m.setOrderId(orderId);
        m.setReference(reference);
        m.setActor(actor);
        m.setNote(note);
        movements.save(m);
        recomputeToday(warehouseId, depositorId);
        return m;
    }

    private void reduceAt(String locationCode, SkuEntity sku, String lotCode, BigDecimal qty,
                          StockEntity.StockStatus preferredStatus) {
        List<StockEntity> candidates = stocks.findByLocationCodeAndQtyGreaterThan(locationCode, BigDecimal.ZERO)
                .stream().filter(s -> s.getSkuId().equals(sku.getId())
                        && Objects.equals(s.getLotCode(), lotCode))
                .sorted(Comparator
                        .comparing((StockEntity s) -> preferredStatus != null && s.getStatus() == preferredStatus ? 0 : 1)
                        .thenComparing(StockEntity::getId))
                .toList();
        BigDecimal remaining = qty;
        for (StockEntity s : candidates) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) break;
            BigDecimal take = s.getQty().min(remaining);
            s.setQty(s.getQty().subtract(take));
            s.setPallets(sku.getPalletFactor().multiply(s.getQty()).setScale(4, RoundingMode.HALF_UP));
            s.setVolumeM3(sku.getUnitVolumeM3().multiply(s.getQty()).setScale(4, RoundingMode.HALF_UP));
            stocks.save(s);
            remaining = remaining.subtract(take);
        }
        if (remaining.compareTo(BigDecimal.ZERO) > 0) {
            throw ApiException.badRequest("insufficient_stock",
                    "Not enough stock of this SKU and lot at " + locationCode);
        }
        refreshLocationStatus(locationCode);
    }

    private void increaseAt(Long warehouseId, Long depositorId, String locationCode, SkuEntity sku,
                            String lotCode, LocalDate expiryDate, BigDecimal qty,
                            StockEntity.StockStatus targetStatus) {
        LocationEntity location = locations.findByCode(locationCode)
                .orElseThrow(() -> ApiException.notFound("location_not_found",
                        "Address " + locationCode + " does not exist"));
        StockEntity.StockStatus baseStatus = targetStatus != null ? targetStatus
                : StockEntity.StockStatus.AVAILABLE;
        StockEntity.StockStatus status = (baseStatus == StockEntity.StockStatus.AVAILABLE
                && lotBlocks.existsBySkuIdAndLotCodeAndActiveTrue(sku.getId(), lotCode))
                ? StockEntity.StockStatus.BLOCKED : baseStatus;
        Optional<StockEntity> existing = stocks
                .findFirstBySkuIdAndLocationCodeAndLotCodeAndStatus(sku.getId(), locationCode, lotCode, status);
        StockEntity s = existing.orElseGet(() -> {
            StockEntity created = new StockEntity();
            created.setWarehouseId(warehouseId);
            created.setDepositorId(depositorId);
            created.setSkuId(sku.getId());
            created.setLocationCode(locationCode);
            created.setLotCode(lotCode);
            created.setExpiryDate(expiryDate);
            created.setStatus(status);
            created.setCreatedAt(LocalDate.now());
            return created;
        });
        s.setQty(s.getQty().add(qty));
        s.setPallets(sku.getPalletFactor().multiply(s.getQty()).setScale(4, RoundingMode.HALF_UP));
        s.setVolumeM3(sku.getUnitVolumeM3().multiply(s.getQty()).setScale(4, RoundingMode.HALF_UP));
        stocks.save(s);
        refreshLocationStatus(locationCode);
    }

    /** A location with any positive stock is occupied; empty ones return to free. */
    private void refreshLocationStatus(String locationCode) {
        locations.findByCode(locationCode).ifPresent(l -> {
            if (l.getStatus() == LocationEntity.LocStatus.BLOCKED
                    || l.getStatus() == LocationEntity.LocStatus.INVENTORY) {
                return;
            }
            boolean occupied = stocks.findByLocationCodeAndQtyGreaterThan(locationCode, BigDecimal.ZERO).size() > 0;
            l.setStatus(occupied ? LocationEntity.LocStatus.OCCUPIED : LocationEntity.LocStatus.FREE);
            locations.save(l);
        });
    }

    // ------------------------------------------------------------------ lot block (recall)

    @Transactional
    public LotBlockEntity blockLot(Long skuId, String lotCode, String reason, String actor) {
        if (reason == null || reason.isBlank()) {
            throw ApiException.badRequest("reason_required", "Blocking a lot requires a reason");
        }
        LotBlockEntity block = lotBlocks.findFirstBySkuIdAndLotCodeAndActiveTrueOrderByIdDesc(skuId, lotCode)
                .orElse(null);
        if (block != null) {
            throw ApiException.conflict("already_blocked", "This lot is already blocked");
        }
        block = new LotBlockEntity();
        block.setSkuId(skuId);
        block.setLotCode(lotCode);
        block.setReason(reason);
        block.setBlockedBy(actor);
        lotBlocks.save(block);
        SkuEntity sku = sku(skuId);
        List<StockEntity> lotStocks = stocks.findBySkuId(skuId).stream()
                .filter(s -> lotCode.equals(s.getLotCode()) && s.getQty().signum() > 0
                        && s.getStatus() == StockEntity.StockStatus.AVAILABLE)
                .toList();
        for (StockEntity s : lotStocks) {
            s.setStatus(StockEntity.StockStatus.BLOCKED);
            stocks.save(s);
            movements.save(kardex(sku, s, BigDecimal.ZERO, MovementEntity.MovementType.BLOCK,
                    "Lot blocked: " + reason, actor));
        }
        return block;
    }

    @Transactional
    public LotBlockEntity unblockLot(Long skuId, String lotCode, String actor) {
        LotBlockEntity block = lotBlocks.findFirstBySkuIdAndLotCodeAndActiveTrueOrderByIdDesc(skuId, lotCode)
                .orElseThrow(() -> ApiException.notFound("block_not_found", "This lot is not blocked"));
        block.setActive(false);
        block.setUnblockedAt(Instant.now());
        block.setUnblockedBy(actor);
        lotBlocks.save(block);
        SkuEntity sku = sku(skuId);
        stocks.findBySkuId(skuId).stream()
                .filter(s -> lotCode.equals(s.getLotCode()) && s.getStatus() == StockEntity.StockStatus.BLOCKED)
                .forEach(s -> {
                    s.setStatus(StockEntity.StockStatus.AVAILABLE);
                    stocks.save(s);
                    movements.save(kardex(sku, s, BigDecimal.ZERO, MovementEntity.MovementType.UNBLOCK,
                            "Lot unblocked", actor));
                });
        return block;
    }

    private MovementEntity kardex(SkuEntity sku, StockEntity s, BigDecimal qty,
                                  MovementEntity.MovementType type, String note, String actor) {
        MovementEntity m = new MovementEntity();
        m.setWarehouseId(s.getWarehouseId());
        m.setDepositorId(s.getDepositorId());
        m.setSkuId(sku.getId());
        m.setLotCode(s.getLotCode());
        m.setExpiryDate(s.getExpiryDate());
        m.setFromLocation(s.getLocationCode());
        m.setToLocation(s.getLocationCode());
        m.setType(type);
        m.setQty(qty);
        m.setPallets(BigDecimal.ZERO);
        m.setVolumeM3(BigDecimal.ZERO);
        m.setActor(actor);
        m.setNote(note);
        return m;
    }

    // ------------------------------------------------------------------ occupancy snapshot

    /** Recomputes today's occupancy row for a warehouse + depositor from current stock. */
    @Transactional
    public void recomputeToday(Long warehouseId, Long depositorId) {
        LocalDate today = LocalDate.now(ZoneId.of("UTC"));
        BigDecimal pallets = BigDecimal.ZERO;
        BigDecimal volume = BigDecimal.ZERO;
        for (StockEntity s : stocks.findByDepositorIdAndQtyGreaterThan(depositorId, BigDecimal.ZERO)) {
            if (s.getWarehouseId().equals(warehouseId)) {
                pallets = pallets.add(s.getPallets());
                volume = volume.add(s.getVolumeM3());
            }
        }
        OccupancyDailyEntity row = occupancy
                .findByDayAndWarehouseIdAndDepositorId(today, warehouseId, depositorId)
                .orElseGet(() -> {
                    OccupancyDailyEntity created = new OccupancyDailyEntity();
                    created.setDay(today);
                    created.setWarehouseId(warehouseId);
                    created.setDepositorId(depositorId);
                    return created;
                });
        row.setPallets(pallets.setScale(4, RoundingMode.HALF_UP));
        row.setVolumeM3(volume.setScale(4, RoundingMode.HALF_UP));
        occupancy.save(row);
    }

    // ------------------------------------------------------------------ queries

    public record BalanceView(Long skuId, String skuCode, String skuDescription, String depositorName,
                              String locationCode, String lotCode, LocalDate expiryDate, String status,
                              BigDecimal qty, String unit) {}

    public List<Map<String, Object>> balances(Long warehouseId, Long depositorId, Long skuId,
                                              String locationQuery, boolean depositorOnly) {
        List<StockEntity> list = stocks.findAll().stream()
                .filter(s -> s.getQty().signum() > 0)
                .filter(s -> warehouseId == null || s.getWarehouseId().equals(warehouseId))
                .filter(s -> depositorId == null || s.getDepositorId().equals(depositorId))
                .filter(s -> skuId == null || s.getSkuId().equals(skuId))
                .filter(s -> locationQuery == null || locationQuery.isBlank()
                        || s.getLocationCode().toLowerCase().contains(locationQuery.toLowerCase()))
                .toList();
        Map<Long, String> skuNames = new HashMap<>();
        Map<Long, String> depNames = new HashMap<>();
        for (StockEntity s : list) {
            SkuEntity sku = skus.findById(s.getSkuId()).orElse(null);
            if (sku != null) {
                skuNames.put(sku.getId(), sku.getCode() + " — " + sku.getDescription());
                depNames.put(sku.getId(), sku.getDepositor().getName());
            }
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (StockEntity s : list) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", s.getId());
            row.put("warehouseId", s.getWarehouseId());
            row.put("depositorId", s.getDepositorId());
            row.put("skuId", s.getSkuId());
            row.put("sku", skuNames.get(s.getSkuId()));
            row.put("depositorName", depNames.get(s.getSkuId()));
            row.put("locationCode", s.getLocationCode());
            row.put("lotCode", s.getLotCode());
            row.put("expiryDate", s.getExpiryDate() == null ? null : s.getExpiryDate().toString());
            row.put("status", s.getStatus().name());
            row.put("qty", s.getQty());
            row.put("pallets", s.getPallets());
            result.add(row);
        }
        if (depositorOnly) {
            // kept for signature symmetry; isolation applied by caller filters
        }
        return result;
    }

    public List<Map<String, Object>> blockedLots() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (LotBlockEntity b : lotBlocks.findByActiveTrue()) {
            SkuEntity sku = skus.findById(b.getSkuId()).orElse(null);
            if (sku == null) continue;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", b.getId());
            row.put("skuId", sku.getId());
            row.put("sku", sku.getCode() + " — " + sku.getDescription());
            row.put("depositorName", sku.getDepositor().getName());
            row.put("lotCode", b.getLotCode());
            row.put("reason", b.getReason());
            row.put("blockedBy", b.getBlockedBy());
            row.put("blockedAt", b.getBlockedAt().toString());
            rows.add(row);
        }
        return rows;
    }

    public List<MovementEntity> kardex(Long skuId) {
        return movements.findBySkuIdOrderByAtDesc(skuId);
    }

    public List<StockEntity> fefoCandidates(Long skuId) {
        return stocks.findForFefo(skuId);
    }

    public List<StockEntity> fifoCandidates(Long skuId) {
        return stocks.findForFifo(skuId);
    }

    public boolean isLotBlocked(Long skuId, String lotCode) {
        return lotCode != null && lotBlocks.existsBySkuIdAndLotCodeAndActiveTrue(skuId, lotCode);
    }

    /** FEFO expiry alerts: returns stock expiring within each configured threshold. */
    public Map<String, List<Map<String, Object>>> fefoAlerts(List<Integer> thresholds) {
        Map<String, List<Map<String, Object>>> result = new LinkedHashMap<>();
        LocalDate today = LocalDate.now(ZoneId.of("UTC"));
        for (Integer days : thresholds) {
            LocalDate limit = today.plusDays(days);
            List<Map<String, Object>> rows = new ArrayList<>();
            for (StockEntity s : stocks.findAll()) {
                if (s.getExpiryDate() == null || s.getQty().signum() <= 0
                        || s.getStatus() == StockEntity.StockStatus.BLOCKED
                        || s.getStatus() == StockEntity.StockStatus.QUARANTINE) continue;
                if (!s.getExpiryDate().isAfter(limit)) {
                    SkuEntity sku = skus.findById(s.getSkuId()).orElse(null);
                    if (sku == null) continue;
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("skuId", sku.getId());
                    row.put("sku", sku.getCode() + " — " + sku.getDescription());
                    row.put("depositorName", sku.getDepositor().getName());
                    row.put("locationCode", s.getLocationCode());
                    row.put("lotCode", s.getLotCode());
                    row.put("expiryDate", s.getExpiryDate().toString());
                    row.put("daysLeft", (int) java.time.temporal.ChronoUnit.DAYS.between(today, s.getExpiryDate()));
                    row.put("qty", s.getQty());
                    rows.add(row);
                }
            }
            result.put(days + "d", rows);
        }
        return result;
    }
}
