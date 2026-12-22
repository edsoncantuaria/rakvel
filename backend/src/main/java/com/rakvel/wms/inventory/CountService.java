package com.rakvel.wms.inventory;

import com.rakvel.wms.audit.AuditService;
import com.rakvel.wms.auth.JwtService;
import com.rakvel.wms.auth.RakvelAuthFilter;
import com.rakvel.wms.auth.UserEntity;
import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.common.Ids;
import com.rakvel.wms.master.LocationEntity;
import com.rakvel.wms.master.LocationRepository;
import com.rakvel.wms.master.SkuEntity;
import com.rakvel.wms.master.SkuRepository;
import com.rakvel.wms.master.ZoneEntity;
import com.rakvel.wms.master.ZoneRepository;
import com.rakvel.wms.stock.StockEntity;
import com.rakvel.wms.stock.StockRepository;
import com.rakvel.wms.stock.StockService;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Cycle counting: campaigns by zone / address / ABC class, blind count,
 * automatic recount above tolerance, supervisor-approved adjustment with
 * mandatory reason and audit trail.
 */
@Service
public class CountService {

    private final CountCampaignRepository campaigns;
    private final CountTaskRepository tasks;
    private final AdjustmentRepository adjustments;
    private final LocationRepository locations;
    private final ZoneRepository zones;
    private final StockRepository stocks;
    private final SkuRepository skus;
    private final StockService stockService;
    private final AuditService audit;

    public CountService(CountCampaignRepository campaigns, CountTaskRepository tasks,
                        AdjustmentRepository adjustments, LocationRepository locations,
                        ZoneRepository zones, StockRepository stocks, SkuRepository skus,
                        StockService stockService, AuditService audit) {
        this.campaigns = campaigns;
        this.tasks = tasks;
        this.adjustments = adjustments;
        this.locations = locations;
        this.zones = zones;
        this.stocks = stocks;
        this.skus = skus;
        this.stockService = stockService;
        this.audit = audit;
    }

    @Transactional
    public CountCampaignEntity create(Long warehouseId, CountCampaignEntity.ScopeType scopeType,
                                      String scopeValue, BigDecimal tolerancePct, String createdBy) {
        CountCampaignEntity campaign = new CountCampaignEntity();
        campaign.setCode(Ids.padded("CNT-", campaigns.count() + 1, 5));
        campaign.setWarehouseId(warehouseId);
        campaign.setScopeType(scopeType);
        campaign.setScopeValue(scopeValue.toUpperCase());
        campaign.setTolerancePct(tolerancePct == null ? new BigDecimal("2") : tolerancePct);
        campaign.setCreatedBy(createdBy);
        campaigns.save(campaign);

        List<CountTaskEntity> generated = generateTasks(campaign);
        if (generated.isEmpty()) {
            throw ApiException.conflict("no_scope", "No counted stock matches this scope");
        }
        return campaign;
    }

    private List<CountTaskEntity> generateTasks(CountCampaignEntity campaign) {
        List<StockEntity> pool = switch (campaign.getScopeType()) {
            case ZONE -> {
                List<CountTaskEntity> none = List.of();
                ZoneEntity zone = zones.findByWarehouseIdAndCode(campaign.getWarehouseId(),
                                campaign.getScopeValue())
                        .orElseThrow(() -> ApiException.notFound("zone_not_found",
                                "Zone " + campaign.getScopeValue() + " not found"));
                yield stocks.findAll().stream()
                        .filter(s -> s.getQty().signum() > 0)
                        .filter(s -> s.getWarehouseId().equals(campaign.getWarehouseId()))
                        .filter(s -> locations.findByCode(s.getLocationCode())
                                .map(l -> l.getZone().getId().equals(zone.getId()))
                                .orElse(false))
                        .toList();
            }
            case LOCATION -> stocks.findAll().stream()
                    .filter(s -> s.getQty().signum() > 0)
                    .filter(s -> s.getLocationCode().equalsIgnoreCase(campaign.getScopeValue()))
                    .toList();
            case ABC -> stocks.findAll().stream()
                    .filter(s -> s.getQty().signum() > 0)
                    .filter(s -> s.getWarehouseId().equals(campaign.getWarehouseId()))
                    .filter(s -> skus.findById(s.getSkuId())
                            .map(sk -> campaign.getScopeValue().equals(sk.getAbcClass()))
                            .orElse(false))
                    .toList();
        };
        List<CountTaskEntity> created = new ArrayList<>();
        for (StockEntity s : pool) {
            CountTaskEntity task = new CountTaskEntity();
            task.setCampaign(campaign);
            task.setLocationCode(s.getLocationCode());
            task.setSkuId(s.getSkuId());
            task.setLotCode(s.getLotCode());
            task.setSystemQty(s.getQty());
            campaign.getTasks().add(task);
            tasks.save(task);
            created.add(task);
        }
        return created;
    }

    /** Blind count: the counter only sends location + counted quantity. */
    @Transactional
    public CountTaskEntity submitCount(Long taskId, BigDecimal countedQty, String counter) {
        CountTaskEntity task = tasks.findById(taskId)
                .orElseThrow(() -> ApiException.notFound("task_not_found", "Count task not found"));
        if (task.getStatus() == CountTaskEntity.Status.ADJUSTED) {
            throw ApiException.conflict("task_adjusted", "This task is already adjusted");
        }
        if (countedQty == null || countedQty.signum() < 0) {
            throw ApiException.badRequest("qty_invalid", "Count a quantity greater than or equal to zero");
        }
        task.setCountedQty(countedQty);
        task.setCountedBy(counter);
        task.setCountedAt(Instant.now());
        BigDecimal diff = countedQty.subtract(task.getSystemQty()).abs();
        BigDecimal tolerance = task.getSystemQty().multiply(task.getCampaign().getTolerancePct()
                .divide(new BigDecimal("100"), 6, RoundingMode.HALF_UP));
        boolean divergent = diff.compareTo(tolerance) > 0 && diff.signum() > 0;
        if (divergent && task.getAttempt() < 2) {
            // Automatic recount: same address/SKU counted again, system qty hidden again.
            CountTaskEntity recount = new CountTaskEntity();
            recount.setCampaign(task.getCampaign());
            recount.setLocationCode(task.getLocationCode());
            recount.setSkuId(task.getSkuId());
            recount.setLotCode(task.getLotCode());
            recount.setSystemQty(task.getSystemQty());
            recount.setAttempt(task.getAttempt() + 1);
            recount.setStatus(CountTaskEntity.Status.RECOUNT);
            tasks.save(recount);
            task.setStatus(CountTaskEntity.Status.DIVERGENT);
            tasks.save(task);
            return recount;
        }
        task.setStatus(divergent ? CountTaskEntity.Status.DIVERGENT : CountTaskEntity.Status.COUNTED);
        tasks.save(task);
        return task;
    }

    @Transactional
    public AdjustmentEntity approveAdjustment(Long taskId, String reason, String approver) {
        if (reason == null || reason.isBlank()) {
            throw ApiException.badRequest("reason_required", "The adjustment reason is mandatory");
        }
        CountTaskEntity task = tasks.findById(taskId)
                .orElseThrow(() -> ApiException.notFound("task_not_found", "Count task not found"));
        if (task.getStatus() != CountTaskEntity.Status.DIVERGENT && task.getStatus() != CountTaskEntity.Status.RECOUNT
                && task.getStatus() != CountTaskEntity.Status.COUNTED) {
            throw ApiException.conflict("task_not_divergent", "Only counted tasks can be adjusted");
        }
        if (task.getCountedQty() == null) {
            throw ApiException.conflict("not_counted", "Submit a count before adjusting");
        }
        BigDecimal diff = task.getCountedQty().subtract(task.getSystemQty());
        if (diff.signum() == 0) {
            task.setStatus(CountTaskEntity.Status.COUNTED);
            tasks.save(task);
            throw ApiException.conflict("no_difference", "The count matches the system; nothing to adjust");
        }
        SkuEntity sku = skus.findById(task.getSkuId())
                .orElseThrow(() -> ApiException.notFound("sku_not_found", "SKU not found"));
        LocationEntity location = locations.findByCode(task.getLocationCode())
                .orElseThrow(() -> ApiException.notFound("location_not_found", "Address not found"));
        String actor = approver != null ? approver : RakvelAuthFilter.currentActor();
        Long warehouseId = task.getCampaign().getWarehouseId();
        Long depositorId = sku.getDepositor().getId();
        stockService.adjust(warehouseId, depositorId, sku, task.getLocationCode(),
                task.getLotCode(), null, diff, reason, task.getCampaign().getCode());
        // Force the location back out of INVENTORY status after the count.
        location.setStatus(stocks.findByLocationCodeAndQtyGreaterThan(task.getLocationCode(), BigDecimal.ZERO).size() > 0
                ? LocationEntity.LocStatus.OCCUPIED : LocationEntity.LocStatus.FREE);
        locations.save(location);
        task.setStatus(CountTaskEntity.Status.ADJUSTED);
        tasks.save(task);
        AdjustmentEntity adjustment = new AdjustmentEntity();
        adjustment.setTask(task);
        adjustment.setSkuId(task.getSkuId());
        adjustment.setLotCode(task.getLotCode());
        adjustment.setLocationCode(task.getLocationCode());
        adjustment.setSystemQty(task.getSystemQty());
        adjustment.setCountedQty(task.getCountedQty());
        adjustment.setDiff(diff);
        adjustment.setReason(reason);
        adjustment.setApprovedBy(actor);
        adjustments.save(adjustment);
        audit.record("adjust", "stock", task.getLocationCode() + "/" + sku.getCode(),
                Map.of("system", task.getSystemQty(), "counted", task.getCountedQty()),
                Map.of("diff", diff, "reason", reason), warehouseId);
        return adjustment;
    }

    public void requireSupervisor() {
        JwtService.Principal principal = RakvelAuthFilter.current();
        if (!principal.hasRole(UserEntity.Role.ADMIN, UserEntity.Role.SUPERVISOR)) {
            throw ApiException.forbidden("supervisor_required",
                    "Adjustments need a supervisor or administrator");
        }
    }

    @SuppressWarnings("unused")
    private static boolean sameKey(StockEntity s, CountTaskEntity t) {
        return Objects.equals(s.getLotCode(), t.getLotCode());
    }
}
