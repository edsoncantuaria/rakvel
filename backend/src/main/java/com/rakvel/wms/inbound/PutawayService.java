package com.rakvel.wms.inbound;

import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.master.LocationEntity;
import com.rakvel.wms.master.LocationRepository;
import com.rakvel.wms.master.SkuEntity;
import com.rakvel.wms.stock.StockRepository;
import com.rakvel.wms.stock.StockService;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Directed putaway: suggests a free address compatible with the SKU
 * (zone, thermal range, weight/volume capacity), preferring positions
 * already holding the same SKU/lot nearby, then the shortest picking walk.
 */
@Service
public class PutawayService {

    public record Suggestion(String locationCode, String zoneCode, String reason, int rank) {}

    private final LocationRepository locations;
    private final StockRepository stocks;
    private final StockService stockService;

    public PutawayService(LocationRepository locations, StockRepository stocks, StockService stockService) {
        this.locations = locations;
        this.stocks = stocks;
        this.stockService = stockService;
    }

    public List<Suggestion> suggest(Long warehouseId, Long depositorId, SkuEntity sku,
                                    String lotCode, BigDecimal qty) {
        BigDecimal neededWeight = sku.getUnitWeightKg().multiply(qty);
        BigDecimal neededVolume = sku.getUnitVolumeM3().multiply(qty);
        List<Suggestion> result = new ArrayList<>();

        // Same SKU already stored nearby: extend the existing lane first.
        List<String> sameSkuStreets = stocks.findBySkuId(sku.getId()).stream()
                .filter(s -> s.getQty().signum() > 0)
                .map(s -> streetOf(s.getLocationCode()))
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        for (LocationEntity l : locations.findUsable(warehouseId)) {
            if (l.getStatus() != LocationEntity.LocStatus.FREE) continue;
            if (!storageZone(l.getZone().getType())) continue;
            if (!thermalCompatible(l, sku)) continue;
            if (l.getMaxWeightKg().compareTo(neededWeight) < 0) continue;
            if (l.getMaxVolumeM3().compareTo(neededVolume) < 0) continue;
            int rank = rankOf(l, sameSkuStreets);
            String reason = reasonFor(l, sku, sameSkuStreets.contains(streetOf(l.getCode())));
            result.add(new Suggestion(l.getCode(), l.getZone().getCode(), reason, rank));
        }
        result.sort(Comparator.comparingInt(Suggestion::rank)
                .thenComparing(Suggestion::locationCode));
        return result;
    }

    private int rankOf(LocationEntity l, List<String> sameSkuStreets) {
        int rank = 0;
        if (sameSkuStreets.contains(streetOf(l.getCode()))) rank -= 1000;
        // Serpentine-friendly order: street, building, level (lower level first).
        rank += levelNumber(l.getLevel());
        rank += buildingNumber(l.getBuilding()) * 100;
        rank += streetNumber(l.getStreet()) * 10000;
        return rank;
    }

    private String reasonFor(LocationEntity l, SkuEntity sku, boolean sameStreet) {
        StringBuilder sb = new StringBuilder();
        if (sameStreet) sb.append("Same street as existing stock of this SKU; ");
        if (l.getTempMaxC() != null || l.getTempMinC() != null) {
            sb.append("Thermal range compatible; ");
        }
        sb.append(switch (l.getZone().getType()) {
            case PICKING -> "Picking zone";
            case RESERVE -> "Reserve zone";
            default -> l.getZone().getName();
        });
        return sb.toString();
    }

    private boolean storageZone(com.rakvel.wms.master.ZoneEntity.ZoneType type) {
        return type == com.rakvel.wms.master.ZoneEntity.ZoneType.PICKING
                || type == com.rakvel.wms.master.ZoneEntity.ZoneType.RESERVE
                || type == com.rakvel.wms.master.ZoneEntity.ZoneType.COLD;
    }

    private boolean thermalCompatible(LocationEntity l, SkuEntity sku) {
        boolean skuRanged = sku.getThermalRange().getTempMinC() != null
                || sku.getThermalRange().getTempMaxC() != null;
        boolean locRanged = l.getTempMinC() != null || l.getTempMaxC() != null;
        if (!skuRanged) {
            // Ambient SKU: only ambient positions (no thermal constraint).
            return !locRanged;
        }
        // Ranged SKU: needs a position whose range covers the product range.
        if (!locRanged) return false;
        BigDecimal skuMin = sku.getThermalRange().getTempMinC();
        BigDecimal skuMax = sku.getThermalRange().getTempMaxC();
        if (skuMin != null) {
            if (l.getTempMinC() == null || l.getTempMinC().compareTo(skuMin) > 0) return false;
        }
        if (skuMax != null) {
            if (l.getTempMaxC() == null || l.getTempMaxC().compareTo(skuMax) < 0) return false;
        }
        return true;
    }

    static String streetOf(String code) {
        String[] parts = code.split("-");
        if (parts.length == 5) return parts[1];
        if (parts.length == 6) return parts[2];
        return null;
    }

    static int streetNumber(String street) {
        try {
            return Integer.parseInt(street.replaceAll("\\D", ""));
        } catch (Exception e) {
            return 9999;
        }
    }

    static int buildingNumber(String building) {
        try {
            return Integer.parseInt(building.replaceAll("\\D", ""));
        } catch (Exception e) {
            return 9999;
        }
    }

    static int levelNumber(String level) {
        try {
            return Integer.parseInt(level.replaceAll("\\D", ""));
        } catch (Exception e) {
            return 99;
        }
    }

    /** Confirms the address read by the operator (must exist and be compatible). */
    @Transactional
    public PutawayTaskEntity confirm(PutawayTaskEntity task, String confirmedLocation, String actor) {
        LocationEntity location = locations.findByCode(confirmedLocation)
                .orElseThrow(() -> ApiException.notFound("location_not_found",
                        "Address " + confirmedLocation + " does not exist"));
        if (location.getStatus() == LocationEntity.LocStatus.BLOCKED) {
            throw ApiException.badRequest("location_blocked", "Address " + confirmedLocation + " is blocked");
        }
        List<Suggestion> compatible = suggest(task.getReceipt().getAsn().getWarehouseId(),
                task.getReceipt().getAsn().getDepositor().getId(), task.getSku(),
                task.getLotCode(), task.getQty());
        boolean ok = compatible.stream().anyMatch(s -> s.locationCode().equalsIgnoreCase(confirmedLocation));
        if (!ok) {
            throw ApiException.badRequest("location_incompatible",
                    "Address " + confirmedLocation + " does not fit this SKU (zone, thermal range or capacity)");
        }
        stockService.putaway(task.getReceipt().getAsn().getWarehouseId(),
                task.getReceipt().getAsn().getDepositor().getId(), task.getSku(),
                task.getFromLocation(), confirmedLocation, task.getLotCode(),
                task.getExpiryDate(), task.getQty(), task.getReceipt().getAsn().getNumber());
        task.setConfirmedLocation(confirmedLocation);
        task.setStatus(PutawayTaskEntity.Status.DONE);
        task.setDoneAt(java.time.Instant.now());
        task.setDoneBy(actor);
        return task;
    }
}
