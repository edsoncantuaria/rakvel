package com.rakvel.wms.outbound;

import com.rakvel.wms.auth.RakvelAuthFilter;
import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.stock.StockEntity;
import com.rakvel.wms.stock.StockService;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Picking: confirm each task by reading the address + SKU; short picks record
 * the reason and return the missing reservation.
 */
@Service
public class PickService {

    private final PickTaskRepository pickTasks;
    private final WaveRepository waves;
    private final OrderRepository orders;
    private final StockService stockService;

    public PickService(PickTaskRepository pickTasks, WaveRepository waves, OrderRepository orders,
                       StockService stockService) {
        this.pickTasks = pickTasks;
        this.waves = waves;
        this.orders = orders;
        this.stockService = stockService;
    }

    public List<PickTaskEntity> tasks(Long waveId) {
        return pickTasks.findByWaveIdOrderByPickSequenceAsc(waveId);
    }

    @Transactional
    public PickTaskEntity confirm(Long taskId, String readLocation, String readSku,
                                  BigDecimal pickedQty, String shortReason) {
        PickTaskEntity task = pickTasks.findById(taskId)
                .orElseThrow(() -> ApiException.notFound("task_not_found", "Pick task not found"));
        if (task.getStatus() != PickTaskEntity.Status.PENDING) {
            throw ApiException.conflict("task_done", "This pick task is already confirmed");
        }
        if (!task.getLocationCode().equalsIgnoreCase(readLocation == null ? "" : readLocation.trim())) {
            throw ApiException.badRequest("wrong_location",
                    "Read address " + readLocation + " does not match the task address " + task.getLocationCode());
        }
        AllocationEntity allocation = task.getAllocation();
        String skuCode = allocation.getOrderItem().getSku().getCode();
        if (readSku == null || !skuCode.equalsIgnoreCase(readSku.trim())) {
            throw ApiException.badRequest("wrong_sku",
                    "Read SKU " + readSku + " does not match the task SKU " + skuCode);
        }
        BigDecimal qty = pickedQty == null ? task.getQty() : pickedQty;
        if (qty.compareTo(task.getQty()) > 0) {
            throw ApiException.badRequest("over_pick", "Picked quantity exceeds the allocated quantity");
        }
        String actor = RakvelAuthFilter.currentActor();
        if (qty.compareTo(BigDecimal.ZERO) <= 0 || (shortReason != null && !shortReason.isBlank())) {
            if (shortReason == null || shortReason.isBlank()) {
                throw ApiException.badRequest("short_reason_required",
                        "Short picks require the reason");
            }
            returnShort(allocation, task.getQty().subtract(qty));
            task.setStatus(PickTaskEntity.Status.SHORT);
            task.setShortReason(shortReason);
            task.setPickedQty(qty);
            task.setPickedBy(actor);
            task.setPickedAt(Instant.now());
            allocation.setStatus(AllocationEntity.Status.SHORT);
            pickTasks.save(task);
            return task;
        }
        // Consume the reserved stock (SHIP removes it from the source address).
        OrderEntity order = allocation.getOrderItem().getOrder();
        stockService.ship(order.getWarehouseId(), order.getDepositor().getId(),
                allocation.getOrderItem().getSku(), task.getLocationCode(),
                allocation.getLotCode(), allocation.getExpiryDate(), qty,
                order.getId(), waveRef(task));
        task.setStatus(PickTaskEntity.Status.PICKED);
        task.setPickedQty(qty);
        task.setPickedBy(actor);
        task.setPickedAt(Instant.now());
        task.getAllocation().setStatus(AllocationEntity.Status.PICKED);
        task.getAllocation().getOrderItem().setPickedQty(
                task.getAllocation().getOrderItem().getPickedQty().add(qty));
        pickTasks.save(task);
        maybeCompletePicking(task.getWave());
        return task;
    }

    /** Short pick: reserved but not shipped stock goes back to AVAILABLE. */
    private void returnShort(AllocationEntity allocation, BigDecimal qty) {
        if (qty.compareTo(BigDecimal.ZERO) <= 0) return;
        List<StockEntity> reserved = stockService.fefoCandidates(allocation.getOrderItem().getSku().getId());
        // Reservations are stored as RESERVED rows at the allocation address.
        StockEntity target = reserved.stream()
                .filter(s -> s.getStatus() == StockEntity.StockStatus.RESERVED
                        && s.getLocationCode().equals(allocation.getLocationCode())
                        && Objects.equals(s.getLotCode(), allocation.getLotCode()))
                .findFirst()
                .orElseGet(() -> {
                    StockEntity created = new StockEntity();
                    created.setWarehouseId(allocation.getWave().getWarehouseId());
                    created.setDepositorId(allocation.getOrderItem().getOrder().getDepositor().getId());
                    created.setSkuId(allocation.getOrderItem().getSku().getId());
                    created.setLocationCode(allocation.getLocationCode());
                    created.setLotCode(allocation.getLotCode());
                    created.setExpiryDate(allocation.getExpiryDate());
                    created.setStatus(StockEntity.StockStatus.RESERVED);
                    created.setQty(BigDecimal.ZERO);
                    created.setCreatedAt(java.time.LocalDate.now());
                    return created;
                });
        target.setQty(target.getQty().subtract(qty));
        if (target.getQty().signum() <= 0) {
            stockService.save(target);
        } else {
            stockService.save(target);
            // released portion becomes available again at the same address
            StockEntity available = new StockEntity();
            available.setWarehouseId(target.getWarehouseId());
            available.setDepositorId(target.getDepositorId());
            available.setSkuId(target.getSkuId());
            available.setLocationCode(target.getLocationCode());
            available.setLotCode(target.getLotCode());
            available.setExpiryDate(target.getExpiryDate());
            available.setStatus(StockEntity.StockStatus.AVAILABLE);
            available.setQty(qty);
            available.setCreatedAt(java.time.LocalDate.now());
            var sku = stockService.sku(target.getSkuId());
            available.setPallets(sku.getPalletFactor().multiply(qty));
            available.setVolumeM3(sku.getUnitVolumeM3().multiply(qty));
            stockService.save(available);
        }
    }

    private String waveRef(PickTaskEntity task) {
        return task.getWave().getCode() + "/T" + task.getPickSequence();
    }

    private void maybeCompletePicking(WaveEntity wave) {
        List<PickTaskEntity> tasks = pickTasks.findByWaveIdOrderByPickSequenceAsc(wave.getId());
        boolean allDone = tasks.stream().allMatch(t -> t.getStatus() != PickTaskEntity.Status.PENDING);
        if (!allDone) {
            wave.setStatus(WaveEntity.Status.IN_PROGRESS);
            waves.save(wave);
            return;
        }
        wave.setStatus(WaveEntity.Status.DONE);
        wave.setDoneAt(Instant.now());
        waves.save(wave);
        List<Long> orderIds = tasks.stream()
                .map(t -> t.getAllocation().getOrderItem().getOrder().getId())
                .distinct().toList();
        for (Long orderId : orderIds) {
            orders.findById(orderId).ifPresent(o -> {
                o.setStatus(OrderEntity.OrderStatus.PICKED);
                orders.save(o);
            });
        }
    }
}
