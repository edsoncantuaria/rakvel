package com.rakvel.wms.outbound;

import com.rakvel.wms.auth.JwtService;
import com.rakvel.wms.auth.RakvelAuthFilter;
import com.rakvel.wms.auth.UserEntity;
import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.common.Ids;
import com.rakvel.wms.master.DepositorEntity;
import com.rakvel.wms.master.DepositorRepository;
import com.rakvel.wms.master.SkuEntity;
import com.rakvel.wms.master.SkuRepository;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1")
public class OutboundController {

    public interface Dtos {
        record OrderItemIn(@NotNull Long skuId, @NotNull BigDecimal qty) {}
        record OrderIn(@NotNull Long warehouseId, Long depositorId, @NotBlank String carrierName,
                       String priority, Instant shipWindow, String notes, @NotEmpty List<OrderItemIn> items) {}
        record WaveIn(@NotNull Long warehouseId, String carrier, Instant windowFrom, Instant windowTo,
                      String priority, String allocationRule) {}
        record PickConfirmIn(@NotBlank String location, String sku, BigDecimal qty, String shortReason) {}
        record VolumeIn(@NotNull BigDecimal weightKg, @NotNull BigDecimal lengthCm,
                        @NotNull BigDecimal widthCm, @NotNull BigDecimal heightCm) {}
        record ReadyIn(Long dockId) {}
    }

    private final OrderRepository orders;
    private final WaveRepository waves;
    private final AllocationRepository allocations;
    private final PickTaskRepository pickTasks;
    private final VolumeRepository volumes;
    private final ShipmentRepository shipments;
    private final WaveService waveService;
    private final PickService pickService;
    private final ShippingService shippingService;
    private final DepositorRepository depositors;
    private final SkuRepository skus;

    public OutboundController(OrderRepository orders, WaveRepository waves,
                              AllocationRepository allocations, PickTaskRepository pickTasks,
                              VolumeRepository volumes, ShipmentRepository shipments,
                              WaveService waveService, PickService pickService,
                              ShippingService shippingService, DepositorRepository depositors,
                              SkuRepository skus) {
        this.orders = orders;
        this.waves = waves;
        this.allocations = allocations;
        this.pickTasks = pickTasks;
        this.volumes = volumes;
        this.shipments = shipments;
        this.waveService = waveService;
        this.pickService = pickService;
        this.shippingService = shippingService;
        this.depositors = depositors;
        this.skus = skus;
    }

    // ------------------------------------------------------------------ orders

    @GetMapping("/orders")
    public List<Map<String, Object>> listOrders(@RequestParam(required = false) String status,
                                                @RequestParam(required = false) Long depositorId,
                                                @RequestParam(required = false) Long warehouseId) {
        JwtService.Principal principal = RakvelAuthFilter.current();
        List<OrderEntity> list;
        if (principal.role() == UserEntity.Role.DEPOSITOR) {
            list = principal.depositorId() == null ? List.of()
                    : orders.findByDepositorIdOrderByIdDesc(principal.depositorId());
        } else if (status != null && !status.isBlank()) {
            list = orders.findByStatus(OrderEntity.OrderStatus.valueOf(status.toUpperCase()));
        } else {
            list = orders.findAllByOrderByIdDesc();
        }
        if (depositorId != null) {
            list = list.stream().filter(o -> o.getDepositor().getId().equals(depositorId)).toList();
        }
        if (warehouseId != null) {
            list = list.stream().filter(o -> Objects.equals(o.getWarehouseId(), warehouseId)).toList();
        }
        return list.stream().limit(200).map(this::orderView).toList();
    }

    private Map<String, Object> orderView(OrderEntity o) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("id", o.getId());
        map.put("number", o.getNumber());
        map.put("warehouseId", o.getWarehouseId());
        map.put("depositorId", o.getDepositor().getId());
        map.put("depositorName", o.getDepositor().getName());
        map.put("carrierName", o.getCarrierName());
        map.put("priority", o.getPriority().name());
        map.put("shipWindow", o.getShipWindow() == null ? null : o.getShipWindow().toString());
        map.put("status", o.getStatus().name());
        map.put("notes", o.getNotes());
        map.put("createdAt", o.getCreatedAt().toString());
        map.put("shippedAt", o.getShippedAt() == null ? null : o.getShippedAt().toString());
        map.put("items", o.getItems().stream().map(i -> {
            Map<String, Object> item = new LinkedHashMap<String, Object>();
            item.put("id", i.getId());
            item.put("skuId", i.getSku().getId());
            item.put("sku", i.getSku().getCode());
            item.put("description", i.getSku().getDescription());
            item.put("qty", i.getQty());
            item.put("pickedQty", i.getPickedQty());
            return item;
        }).collect(Collectors.toList()));
        return map;
    }

    @PostMapping("/orders")
    @Transactional
    public Map<String, Object> createOrder(@Valid @RequestBody Dtos.OrderIn body) {
        Long depositorId = RakvelAuthFilter.current().apiKey()
                ? RakvelAuthFilter.current().depositorId()
                : (RakvelAuthFilter.current().role() == UserEntity.Role.DEPOSITOR
                        ? RakvelAuthFilter.current().depositorId() : body.depositorId());
        if (depositorId == null) {
            throw ApiException.badRequest("depositor_required", "Select the depositor for this order");
        }
        DepositorEntity depositor = depositors.findById(depositorId)
                .orElseThrow(() -> ApiException.notFound("depositor_not_found", "Depositor not found"));
        OrderEntity order = new OrderEntity();
        order.setNumber(Ids.padded("ORD-", orders.count() + 1, 6));
        order.setWarehouseId(body.warehouseId());
        order.setDepositor(depositor);
        order.setCarrierName(body.carrierName());
        order.setShipWindow(body.shipWindow());
        order.setNotes(body.notes());
        order.setCreatedBy(RakvelAuthFilter.currentActor());
        if (body.priority() != null && !body.priority().isBlank()) {
            order.setPriority(OrderEntity.Priority.valueOf(body.priority().toUpperCase()));
        }
        for (Dtos.OrderItemIn item : body.items()) {
            SkuEntity sku = skus.findById(item.skuId())
                    .orElseThrow(() -> ApiException.notFound("sku_not_found", "SKU not found: " + item.skuId()));
            if (!sku.getDepositor().getId().equals(depositorId)) {
                throw ApiException.badRequest("sku_wrong_depositor",
                        "SKU " + sku.getCode() + " does not belong to this depositor");
            }
            OrderItemEntity orderItem = new OrderItemEntity();
            orderItem.setOrder(order);
            orderItem.setSku(sku);
            orderItem.setQty(item.qty());
            order.getItems().add(orderItem);
        }
        orders.save(order);
        return Map.of("id", order.getId(), "number", order.getNumber());
    }

    @PatchMapping("/orders/{id}")
    public Map<String, Object> updateOrder(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        OrderEntity order = orders.findById(id)
                .orElseThrow(() -> ApiException.notFound("order_not_found", "Order not found"));
        if (body.containsKey("status")) {
            String value = String.valueOf(body.get("status")).toUpperCase();
            if (value.equals("CANCELED")) {
                if (order.getStatus() == OrderEntity.OrderStatus.SHIPPED) {
                    throw ApiException.conflict("already_shipped", "Shipped orders cannot be canceled");
                }
                if (order.getStatus() == OrderEntity.OrderStatus.ALLOCATED
                        || order.getStatus() == OrderEntity.OrderStatus.IN_PICKING
                        || order.getStatus() == OrderEntity.OrderStatus.PICKED) {
                    throw ApiException.conflict("in_wave",
                            "Order is in a wave; release it from the wave before canceling");
                }
            }
            order.setStatus(OrderEntity.OrderStatus.valueOf(value));
        }
        if (body.containsKey("priority")) {
            order.setPriority(OrderEntity.Priority.valueOf(
                    String.valueOf(body.get("priority")).toUpperCase()));
        }
        orders.save(order);
        return Map.of("id", order.getId(), "status", order.getStatus().name());
    }

    // ------------------------------------------------------------------ waves

    @GetMapping("/waves")
    public List<Map<String, Object>> listWaves() {
        return waves.findAllByOrderByIdDesc().stream().limit(100).map(w -> {
            Map<String, Object> map = new LinkedHashMap<String, Object>();
            map.put("id", w.getId());
            map.put("code", w.getCode());
            map.put("warehouseId", w.getWarehouseId());
            map.put("criteria", w.getCriteria());
            map.put("status", w.getStatus().name());
            map.put("allocationRule", w.getAllocationRule());
            map.put("createdAt", w.getCreatedAt().toString());
            List<PickTaskEntity> tasks = pickTasks.findByWaveIdOrderByPickSequenceAsc(w.getId());
            map.put("pickTasks", tasks.size());
            map.put("picked", tasks.stream().filter(t -> t.getStatus() != PickTaskEntity.Status.PENDING).count());
            return map;
        }).toList();
    }

    @PostMapping("/waves")
    public Map<String, Object> createWave(@Valid @RequestBody Dtos.WaveIn body) {
        WaveEntity wave = waveService.createWave(body.warehouseId(), body.carrier(), body.windowFrom(),
                body.windowTo(), body.priority(), body.allocationRule(), RakvelAuthFilter.currentActor());
        return Map.of("id", wave.getId(), "code", wave.getCode(), "criteria", wave.getCriteria());
    }

    @GetMapping("/waves/{id}")
    public Map<String, Object> getWave(@PathVariable Long id) {
        WaveEntity wave = waves.findById(id)
                .orElseThrow(() -> ApiException.notFound("wave_not_found", "Wave not found"));
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("id", wave.getId());
        map.put("code", wave.getCode());
        map.put("warehouseId", wave.getWarehouseId());
        map.put("criteria", wave.getCriteria());
        map.put("status", wave.getStatus().name());
        map.put("allocationRule", wave.getAllocationRule());
        List<PickTaskEntity> tasks = pickTasks.findByWaveIdOrderByPickSequenceAsc(id);
        map.put("pickTasks", tasks.stream().map(t -> {
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("id", t.getId());
            row.put("sequence", t.getPickSequence());
            row.put("locationCode", t.getLocationCode());
            row.put("sku", t.getAllocation().getOrderItem().getSku().getCode());
            row.put("skuDescription", t.getAllocation().getOrderItem().getSku().getDescription());
            row.put("lotCode", t.getLotCode());
            row.put("qty", t.getQty());
            row.put("orderNumber", t.getAllocation().getOrderItem().getOrder().getNumber());
            row.put("status", t.getStatus().name());
            return row;
        }).toList());
        return map;
    }

    // ------------------------------------------------------------------ picking

    @PostMapping("/pick-tasks/{id}/confirm")
    public Map<String, Object> confirmPick(@PathVariable Long id,
                                           @Valid @RequestBody Dtos.PickConfirmIn body) {
        PickTaskEntity task = pickService.confirm(id, body.location(), body.sku(), body.qty(),
                body.shortReason());
        return Map.of("id", task.getId(), "status", task.getStatus().name());
    }

    // ------------------------------------------------------------------ packing + shipping

    @GetMapping("/orders/{id}/volumes")
    public List<Map<String, Object>> volumes(@PathVariable Long id) {
        orders.findById(id).orElseThrow(() -> ApiException.notFound("order_not_found", "Order not found"));
        return volumes.findByOrderId(id).stream().map(v -> {
            Map<String, Object> map = new LinkedHashMap<String, Object>();
            map.put("id", v.getId());
            map.put("code", v.getCode());
            map.put("weightKg", v.getWeightKg());
            map.put("lengthCm", v.getLengthCm());
            map.put("widthCm", v.getWidthCm());
            map.put("heightCm", v.getHeightCm());
            return map;
        }).collect(Collectors.toList());
    }

    @PostMapping("/orders/{id}/volumes")
    public Map<String, Object> createVolume(@PathVariable Long id, @Valid @RequestBody Dtos.VolumeIn body) {
        VolumeEntity volume = shippingService.createVolume(id, body.weightKg(), body.lengthCm(),
                body.widthCm(), body.heightCm());
        return Map.of("id", volume.getId(), "code", volume.getCode());
    }

    @GetMapping("/volumes/{id}/label")
    public Map<String, Object> label(@PathVariable Long id) {
        return shippingService.label(id);
    }

    @PostMapping("/orders/{id}/ready")
    public Map<String, Object> ready(@PathVariable Long id, @RequestBody(required = false) Dtos.ReadyIn body) {
        ShipmentEntity shipment = shippingService.ready(id, body == null ? null : body.dockId());
        return Map.of("id", shipment.getId(), "manifestCode", shipment.getManifestCode(),
                "status", shipment.getStatus().name());
    }

    @PostMapping("/shipments/{id}/dispatch")
    public Map<String, Object> dispatch(@PathVariable Long id) {
        ShipmentEntity shipment = shippingService.dispatch(id);
        return Map.of("id", shipment.getId(), "status", shipment.getStatus().name());
    }

    @GetMapping("/shipments")
    public List<Map<String, Object>> shipments() {
        return shipments.findAllByOrderByIdDesc().stream().limit(100).map(s -> Map.<String, Object>of(
                "id", s.getId(), "orderNumber", s.getOrder().getNumber(),
                "manifestCode", s.getManifestCode(), "carrierName", s.getCarrierName(),
                "status", s.getStatus().name(),
                "dispatchedAt", s.getDispatchedAt() == null ? "" : s.getDispatchedAt().toString())).toList();
    }

    @GetMapping("/manifests/{code}")
    public List<Map<String, Object>> manifest(@PathVariable String code) {
        return shippingService.manifest(code);
    }
}
