package com.rakvel.wms.inventory;

import com.rakvel.wms.auth.RakvelAuthFilter;
import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.common.Ids;
import com.rakvel.wms.master.SkuEntity;
import com.rakvel.wms.master.SkuRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/inventory")
public class InventoryController {

    public interface Dtos {
        record CampaignIn(@NotNull Long warehouseId, @NotNull CountCampaignEntity.ScopeType scopeType,
                          @NotBlank String scopeValue, @DecimalMin("0") BigDecimal tolerancePct) {}
        record CountIn(@NotNull BigDecimal countedQty) {}
        record AdjustIn(@NotBlank String reason) {}
    }

    private final CountService countService;
    private final CountCampaignRepository campaigns;
    private final CountTaskRepository tasks;
    private final AdjustmentRepository adjustments;
    private final SkuRepository skus;

    public InventoryController(CountService countService, CountCampaignRepository campaigns,
                               CountTaskRepository tasks, AdjustmentRepository adjustments,
                               SkuRepository skus) {
        this.countService = countService;
        this.campaigns = campaigns;
        this.tasks = tasks;
        this.adjustments = adjustments;
        this.skus = skus;
    }

    @GetMapping("/campaigns")
    public List<Map<String, Object>> listCampaigns() {
        return campaigns.findAllByOrderByIdDesc().stream().map(c -> {
            Map<String, Object> map = new LinkedHashMap<String, Object>();
            map.put("id", c.getId());
            map.put("code", c.getCode());
            map.put("warehouseId", c.getWarehouseId());
            map.put("scopeType", c.getScopeType().name());
            map.put("scopeValue", c.getScopeValue());
            map.put("tolerancePct", c.getTolerancePct());
            map.put("status", c.getStatus().name());
            map.put("createdAt", c.getCreatedAt().toString());
            List<CountTaskEntity> campaignTasks = tasks.findByCampaignId(c.getId());
            map.put("taskCount", campaignTasks.size());
            map.put("pending", campaignTasks.stream()
                    .filter(t -> t.getStatus() == CountTaskEntity.Status.PENDING
                            || t.getStatus() == CountTaskEntity.Status.RECOUNT).count());
            map.put("divergent", campaignTasks.stream()
                    .filter(t -> t.getStatus() == CountTaskEntity.Status.DIVERGENT).count());
            return map;
        }).toList();
    }

    @PostMapping("/campaigns")
    public Map<String, Object> createCampaign(@Valid @RequestBody Dtos.CampaignIn body) {
        String actor = RakvelAuthFilter.currentActor();
        CountCampaignEntity campaign = countService.create(body.warehouseId(), body.scopeType(),
                body.scopeValue(), body.tolerancePct(), actor);
        return Map.of("id", campaign.getId(), "code", campaign.getCode());
    }

    @GetMapping("/campaigns/{id}")
    public Map<String, Object> getCampaign(@PathVariable Long id,
                                           @RequestParam(defaultValue = "false") boolean blind) {
        CountCampaignEntity campaign = campaigns.findById(id)
                .orElseThrow(() -> ApiException.notFound("campaign_not_found", "Campaign not found"));
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("id", campaign.getId());
        map.put("code", campaign.getCode());
        map.put("scopeType", campaign.getScopeType().name());
        map.put("scopeValue", campaign.getScopeValue());
        map.put("status", campaign.getStatus().name());
        map.put("tolerancePct", campaign.getTolerancePct());
        map.put("tasks", tasks.findByCampaignId(id).stream().map(t -> {
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("id", t.getId());
            row.put("locationCode", t.getLocationCode());
            SkuEntity sku = skus.findById(t.getSkuId()).orElse(null);
            row.put("sku", sku == null ? "?" : sku.getCode());
            row.put("skuDescription", sku == null ? "" : sku.getDescription());
            row.put("lotCode", t.getLotCode());
            row.put("attempt", t.getAttempt());
            row.put("status", t.getStatus().name());
            row.put("countedQty", t.getCountedQty());
            // Blind count hides the system quantity until the task is counted or adjusted.
            row.put("systemQty", blind && t.getCountedQty() == null ? null : t.getSystemQty());
            return row;
        }).toList());
        return map;
    }

    @PostMapping("/count-tasks/{id}/count")
    public Map<String, Object> submitCount(@PathVariable Long id, @Valid @RequestBody Dtos.CountIn body) {
        CountTaskEntity task = countService.submitCount(id, body.countedQty(), RakvelAuthFilter.currentActor());
        return Map.of("id", task.getId(), "status", task.getStatus().name(),
                "attempt", task.getAttempt());
    }

    @PostMapping("/count-tasks/{id}/adjust")
    public Map<String, Object> adjust(@PathVariable Long id, @Valid @RequestBody Dtos.AdjustIn body) {
        countService.requireSupervisor();
        AdjustmentEntity adjustment = countService.approveAdjustment(id, body.reason(),
                RakvelAuthFilter.currentActor());
        return Map.of("id", adjustment.getId(), "diff", adjustment.getDiff());
    }

    @GetMapping("/adjustments")
    public List<Map<String, Object>> adjustments() {
        return adjustments.findAllByOrderByIdDesc().stream().limit(100).map(a -> {
            SkuEntity sku = skus.findById(a.getSkuId()).orElse(null);
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("id", a.getId());
            row.put("sku", sku == null ? "?" : sku.getCode());
            row.put("locationCode", a.getLocationCode());
            row.put("lotCode", a.getLotCode());
            row.put("systemQty", a.getSystemQty());
            row.put("countedQty", a.getCountedQty());
            row.put("diff", a.getDiff());
            row.put("reason", a.getReason());
            row.put("approvedBy", a.getApprovedBy());
            row.put("approvedAt", a.getApprovedAt().toString());
            return row;
        }).toList();
    }
}
