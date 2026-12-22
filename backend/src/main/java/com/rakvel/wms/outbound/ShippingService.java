package com.rakvel.wms.outbound;

import com.rakvel.wms.auth.RakvelAuthFilter;
import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.common.Code128;
import com.rakvel.wms.common.Ids;
import com.rakvel.wms.integration.WebhookService;
import com.rakvel.wms.master.WarehouseEntity;
import com.rakvel.wms.master.WarehouseRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Packing (volume assembly + Code 128 label) and shipping (manifest + dispatch
 * that decrements stock and closes the order).
 */
@Service
public class ShippingService {

    private final OrderRepository orders;
    private final VolumeRepository volumes;
    private final ShipmentRepository shipments;
    private final PickTaskRepository pickTasks;
    private final WarehouseRepository warehouses;
    private final WebhookService webhooks;

    public ShippingService(OrderRepository orders, VolumeRepository volumes, ShipmentRepository shipments,
                           PickTaskRepository pickTasks, WarehouseRepository warehouses,
                           WebhookService webhooks) {
        this.orders = orders;
        this.volumes = volumes;
        this.shipments = shipments;
        this.pickTasks = pickTasks;
        this.warehouses = warehouses;
        this.webhooks = webhooks;
    }

    @Transactional
    public VolumeEntity createVolume(Long orderId, BigDecimal weightKg, BigDecimal lengthCm,
                                     BigDecimal widthCm, BigDecimal heightCm) {
        OrderEntity order = orders.findById(orderId)
                .orElseThrow(() -> ApiException.notFound("order_not_found", "Order not found"));
        if (order.getStatus() != OrderEntity.OrderStatus.PICKED
                && order.getStatus() != OrderEntity.OrderStatus.PACKING) {
            throw ApiException.conflict("order_not_pickable",
                    "Order must be picked before packing (current: " + order.getStatus() + ")");
        }
        VolumeEntity volume = new VolumeEntity();
        volume.setOrder(order);
        volume.setCode(Ids.padded("VOL-", volumes.count() + 1, 6));
        volume.setWeightKg(weightKg);
        volume.setLengthCm(lengthCm);
        volume.setWidthCm(widthCm);
        volume.setHeightCm(heightCm);
        volumes.save(volume);
        order.setStatus(OrderEntity.OrderStatus.PACKING);
        orders.save(order);
        return volume;
    }

    public Map<String, Object> label(Long volumeId) {
        VolumeEntity volume = volumes.findById(volumeId)
                .orElseThrow(() -> ApiException.notFound("volume_not_found", "Volume not found"));
        OrderEntity order = volume.getOrder();
        WarehouseEntity warehouse = warehouses.findById(order.getWarehouseId()).orElse(null);
        String title = warehouse != null ? warehouse.getName() : "Rakvel";
        String addressLine = order.getDepositor().getName() + " · " + order.getNumber();
        Map<String, Object> label = new LinkedHashMap<String, Object>();
        label.put("code", volume.getCode());
        label.put("svg", Code128.svg(volume.getCode(), 90, "#15181C"));
        label.put("zpl", Code128.zpl(volume.getCode(), title, addressLine));
        label.put("title", title);
        label.put("addressLine", addressLine);
        label.put("weightKg", volume.getWeightKg());
        label.put("dimensions", volume.getLengthCm() + "×" + volume.getWidthCm() + "×"
                + volume.getHeightCm() + " cm");
        return label;
    }

    @Transactional
    public ShipmentEntity ready(Long orderId, Long dockId) {
        OrderEntity order = orders.findById(orderId)
                .orElseThrow(() -> ApiException.notFound("order_not_found", "Order not found"));
        if (order.getStatus() != OrderEntity.OrderStatus.PACKING) {
            throw ApiException.conflict("order_not_packing",
                    "Finish packing before sending the order to expedition (current: " + order.getStatus() + ")");
        }
        List<VolumeEntity> orderVolumes = volumes.findByOrderId(orderId);
        if (orderVolumes.isEmpty()) {
            throw ApiException.conflict("no_volumes", "Assemble at least one volume before expedition");
        }
        ShipmentEntity shipment = new ShipmentEntity();
        shipment.setOrder(order);
        shipment.setManifestCode(Ids.padded("MAN-", shipments.count() + 1, 5));
        shipment.setDockId(dockId);
        shipment.setCarrierName(order.getCarrierName());
        shipment.setStatus(ShipmentEntity.Status.READY);
        shipment.setReadyAt(Instant.now());
        shipments.save(shipment);
        order.setStatus(OrderEntity.OrderStatus.READY);
        orders.save(order);
        return shipment;
    }

    /** Dispatch: closes the order, decrements nothing further (picked stock already left). */
    @Transactional
    public ShipmentEntity dispatch(Long shipmentId) {
        ShipmentEntity shipment = shipments.findById(shipmentId)
                .orElseThrow(() -> ApiException.notFound("shipment_not_found", "Shipment not found"));
        if (shipment.getStatus() == ShipmentEntity.Status.DISPATCHED) {
            throw ApiException.conflict("already_dispatched", "This shipment already left the dock");
        }
        OrderEntity order = shipment.getOrder();
        shipment.setStatus(ShipmentEntity.Status.DISPATCHED);
        shipment.setDispatchedAt(Instant.now());
        shipment.setDispatchedBy(RakvelAuthFilter.currentActor());
        shipments.save(shipment);
        order.setStatus(OrderEntity.OrderStatus.SHIPPED);
        order.setShippedAt(Instant.now());
        orders.save(order);

        Map<String, Object> payload = new LinkedHashMap<String, Object>();
        payload.put("orderNumber", order.getNumber());
        payload.put("depositorId", order.getDepositor().getId());
        payload.put("depositorName", order.getDepositor().getName());
        payload.put("carrier", order.getCarrierName());
        payload.put("manifestCode", shipment.getManifestCode());
        payload.put("volumes", volumes.findByOrderId(order.getId()).stream()
                .map(VolumeEntity::getCode).toList());
        webhooks.fire("order.shipped", order.getDepositor().getId(), payload);
        return shipment;
    }

    /** Manifest lines for the loading checklist at the dock. */
    public List<Map<String, Object>> manifest(String manifestCode) {
        List<ShipmentEntity> list = shipments.findByManifestCode(manifestCode);
        if (list.isEmpty()) {
            throw ApiException.notFound("manifest_not_found", "Manifest not found");
        }
        return list.stream().map(s -> {
            OrderEntity order = s.getOrder();
            Map<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("shipmentId", s.getId());
            row.put("orderNumber", order.getNumber());
            row.put("depositorName", order.getDepositor().getName());
            row.put("carrier", s.getCarrierName());
            row.put("status", s.getStatus().name());
            row.put("volumes", volumes.findByOrderId(order.getId()).stream().map(v -> {
                Map<String, Object> vol = new LinkedHashMap<String, Object>();
                vol.put("code", v.getCode());
                vol.put("weightKg", v.getWeightKg());
                vol.put("dimensions", v.getLengthCm() + "×" + v.getWidthCm() + "×" + v.getHeightCm());
                return vol;
            }).toList());
            row.put("volumeCount", volumes.findByOrderId(order.getId()).size());
            row.put("totalWeightKg", volumes.findByOrderId(order.getId()).stream()
                    .map(VolumeEntity::getWeightKg)
                    .reduce(BigDecimal.ZERO, BigDecimal::add));
            return row;
        }).toList();
    }
}
