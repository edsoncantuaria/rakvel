package com.rakvel.wms.stock;

import com.rakvel.wms.auth.JwtService;
import com.rakvel.wms.auth.RakvelAuthFilter;
import com.rakvel.wms.auth.UserEntity;
import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.master.SkuEntity;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/stock")
public class StockController {

    public interface Dtos {
        record TransferRequest(@NotNull Long skuId, String lotCode, LocalDate expiryDate,
                               @NotBlank String fromLocation, @NotBlank String toLocation,
                               @NotNull @Positive BigDecimal qty, String note) {}
        record BlockRequest(@NotNull Long skuId, @NotBlank String lotCode, @NotBlank String reason) {}
        record UnblockRequest(@NotNull Long skuId, @NotBlank String lotCode) {}
    }

    private final StockService stock;

    public StockController(StockService stock) {
        this.stock = stock;
    }

    @GetMapping
    public List<Map<String, Object>> balances(
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) Long depositorId,
            @RequestParam(required = false) Long skuId,
            @RequestParam(required = false) String location) {
        JwtService.Principal principal = RakvelAuthFilter.current();
        Long effectiveDepositor = principal.role() == UserEntity.Role.DEPOSITOR
                ? principal.depositorId() : depositorId;
        return stock.balances(warehouseId, effectiveDepositor, skuId, location, false);
    }

    @GetMapping("/kardex")
    public List<Map<String, Object>> kardex(@RequestParam Long skuId) {
        SkuEntity sku = stock.sku(skuId);
        return stock.kardex(skuId).stream().map(m -> {
            Map<String, Object> row = new java.util.LinkedHashMap<String, Object>();
            row.put("id", m.getId());
            row.put("at", m.getAt().toString());
            row.put("type", m.getType().name());
            row.put("fromLocation", m.getFromLocation());
            row.put("toLocation", m.getToLocation());
            row.put("lotCode", m.getLotCode());
            row.put("expiryDate", m.getExpiryDate() == null ? null : m.getExpiryDate().toString());
            row.put("qty", m.getQty());
            row.put("reference", m.getReference());
            row.put("actor", m.getActor());
            row.put("note", m.getNote());
            row.put("skuCode", sku.getCode());
            return row;
        }).toList();
    }

    @PostMapping("/transfer")
    public Map<String, Object> transfer(@Valid @RequestBody Dtos.TransferRequest body) {
        SkuEntity sku = stock.sku(body.skuId());
        var movement = stock.transfer(null, sku.getDepositor().getId(), sku,
                body.fromLocation(), body.toLocation(), body.lotCode(), body.expiryDate(),
                body.qty(), body.note());
        return Map.of("movementId", movement.getId());
    }

    @PostMapping("/lots/block")
    public Map<String, Object> blockLot(@Valid @RequestBody Dtos.BlockRequest body) {
        requireSupervisor();
        String actor = RakvelAuthFilter.currentActor();
        LotBlockEntity block = stock.blockLot(body.skuId(), body.lotCode(), body.reason(), actor);
        return Map.of("id", block.getId(), "active", block.isActive());
    }

    @PostMapping("/lots/unblock")
    public Map<String, Object> unblockLot(@Valid @RequestBody Dtos.UnblockRequest body) {
        requireSupervisor();
        String actor = RakvelAuthFilter.currentActor();
        LotBlockEntity block = stock.unblockLot(body.skuId(), body.lotCode(), actor);
        return Map.of("id", block.getId(), "active", block.isActive());
    }

    @GetMapping("/lots/blocked")
    public List<Map<String, Object>> blockedLots() {
        return stock.blockedLots();
    }

    @GetMapping("/fefo-alerts")
    public Map<String, List<Map<String, Object>>> fefoAlerts(
            @RequestParam(defaultValue = "30,60,90") String days) {
        List<Integer> thresholds = java.util.Arrays.stream(days.split(","))
                .map(String::trim).filter(s -> s.matches("\\d+"))
                .map(Integer::parseInt).sorted().toList();
        return stock.fefoAlerts(thresholds);
    }

    private void requireSupervisor() {
        JwtService.Principal principal = RakvelAuthFilter.current();
        if (!principal.hasRole(UserEntity.Role.ADMIN, UserEntity.Role.SUPERVISOR)) {
            throw ApiException.forbidden("supervisor_required",
                    "Only supervisors or administrators can block or unblock lots");
        }
    }
}
