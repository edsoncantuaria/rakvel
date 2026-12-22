package com.rakvel.wms.inbound;

import com.rakvel.wms.auth.JwtService;
import com.rakvel.wms.auth.RakvelAuthFilter;
import com.rakvel.wms.auth.UserEntity;
import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.common.Ids;
import com.rakvel.wms.master.DepositorEntity;
import com.rakvel.wms.master.DepositorRepository;
import com.rakvel.wms.master.SkuEntity;
import com.rakvel.wms.master.SkuRepository;
import com.rakvel.wms.master.WarehouseRepository;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1")
public class InboundController {

    public interface Dtos {
        record DockIn(@NotBlank String code, @NotBlank String name, Boolean receiving, Boolean shipping) {}
        record AppointmentIn(@NotNull Long dockId, @NotNull Instant startsAt, @NotNull Instant endsAt,
                             @NotBlank String carrierName, Long asnId) {}
        record AsnItemIn(@NotNull Long skuId, @NotNull BigDecimal expectedQty) {}
        record AsnIn(@NotNull Long warehouseId, @NotNull Long depositorId, @NotBlank String carrierName,
                     @NotNull Instant expectedAt, String reference, @NotEmpty List<AsnItemIn> items) {}
        record ReceiptOpenIn(@NotNull Long asnId, Long dockId, @NotBlank String stagingLocation) {}
        record ScanIn(@NotBlank String sku, @NotNull BigDecimal qtyGood, BigDecimal qtyDamaged,
                      String lotCode, LocalDate expiryDate, String reason) {}
        record PutawayConfirmIn(@NotBlank String location) {}
    }

    private final DockRepository docks;
    private final DockAppointmentRepository appointments;
    private final AsnRepository asns;
    private final ReceiptRepository receipts;
    private final ReceiptLineRepository receiptLines;
    private final DivergenceRepository divergences;
    private final PutawayTaskRepository putawayTasks;
    private final ReceivingService receiving;
    private final PutawayService putawayService;
    private final DepositorRepository depositors;
    private final SkuRepository skus;
    private final WarehouseRepository warehouses;

    public InboundController(DockRepository docks, DockAppointmentRepository appointments,
                             AsnRepository asns, ReceiptRepository receipts,
                             ReceiptLineRepository receiptLines, DivergenceRepository divergences,
                             PutawayTaskRepository putawayTasks, ReceivingService receiving,
                             PutawayService putawayService, DepositorRepository depositors,
                             SkuRepository skus, WarehouseRepository warehouses) {
        this.docks = docks;
        this.appointments = appointments;
        this.asns = asns;
        this.receipts = receipts;
        this.receiptLines = receiptLines;
        this.divergences = divergences;
        this.putawayTasks = putawayTasks;
        this.receiving = receiving;
        this.putawayService = putawayService;
        this.depositors = depositors;
        this.skus = skus;
        this.warehouses = warehouses;
    }

    // ------------------------------------------------------------------ docks + appointments

    @GetMapping("/warehouses/{whId}/docks")
    public List<Map<String, Object>> listDocks(@PathVariable Long whId) {
        return docks.findByWarehouseId(whId).stream().map(d -> Map.<String, Object>of(
                "id", d.getId(), "code", d.getCode(), "name", d.getName(),
                "receiving", d.isReceiving(), "shipping", d.isShipping(),
                "active", d.isActive())).toList();
    }

    @PostMapping("/warehouses/{whId}/docks")
    public Map<String, Object> createDock(@PathVariable Long whId, @Valid @RequestBody Dtos.DockIn body) {
        requireStaff();
        warehouses.findById(whId).orElseThrow(() ->
                ApiException.notFound("warehouse_not_found", "Warehouse not found"));
        DockEntity dock = new DockEntity();
        dock.setWarehouseId(whId);
        dock.setCode(body.code().toUpperCase());
        dock.setName(body.name());
        dock.setReceiving(body.receiving() == null || body.receiving());
        dock.setShipping(body.shipping() == null || body.shipping());
        docks.save(dock);
        return Map.of("id", dock.getId());
    }

    @GetMapping("/appointments")
    public List<Map<String, Object>> listAppointments(@RequestParam(required = false) String day) {
        List<DockAppointmentEntity> list;
        if (day != null && !day.isBlank()) {
            LocalDate d = LocalDate.parse(day);
            Instant start = d.atStartOfDay(java.time.ZoneId.of("UTC")).toInstant();
            Instant end = d.plusDays(1).atStartOfDay(java.time.ZoneId.of("UTC")).toInstant();
            list = appointments.findDay(start, end);
        } else {
            list = appointments.findAllByOrderByStartsAtAsc();
        }
        return list.stream().map(this::appointmentView).toList();
    }

    private Map<String, Object> appointmentView(DockAppointmentEntity a) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("id", a.getId());
        map.put("dockId", a.getDock().getId());
        map.put("dockCode", a.getDock().getCode());
        map.put("carrierName", a.getCarrierName());
        map.put("startsAt", a.getStartsAt().toString());
        map.put("endsAt", a.getEndsAt().toString());
        map.put("status", a.getStatus().name());
        map.put("asnId", a.getAsnId());
        return map;
    }

    @PostMapping("/appointments")
    public Map<String, Object> createAppointment(@Valid @RequestBody Dtos.AppointmentIn body) {
        requireStaff();
        DockAppointmentEntity appointment = receiving.schedule(body.dockId(), body.startsAt(),
                body.endsAt(), body.carrierName(), body.asnId());
        return Map.of("id", appointment.getId());
    }

    @PatchMapping("/appointments/{id}")
    public Map<String, Object> updateAppointment(@PathVariable Long id,
                                                 @RequestBody Map<String, Object> body) {
        requireStaff();
        DockAppointmentEntity appointment = appointments.findById(id)
                .orElseThrow(() -> ApiException.notFound("appointment_not_found", "Appointment not found"));
        if (body.containsKey("status")) {
            DockAppointmentEntity.Status status = DockAppointmentEntity.Status.valueOf(
                    String.valueOf(body.get("status")).toUpperCase());
            appointment.setStatus(status);
        }
        appointments.save(appointment);
        return Map.of("id", appointment.getId(), "status", appointment.getStatus().name());
    }

    // ------------------------------------------------------------------ ASN

    @GetMapping("/asns")
    public List<Map<String, Object>> listAsns(@RequestParam(required = false) String status,
                                              @RequestParam(required = false) Long depositorId) {
        JwtService.Principal principal = RakvelAuthFilter.current();
        List<AsnEntity> list;
        if (principal.role() == UserEntity.Role.DEPOSITOR) {
            list = principal.depositorId() == null ? List.of()
                    : asns.findByDepositorIdOrderByIdDesc(principal.depositorId());
        } else if (status != null && !status.isBlank()) {
            list = asns.findByStatus(AsnEntity.AsnStatus.valueOf(status.toUpperCase()));
        } else {
            list = asns.findAllByOrderByIdDesc();
        }
        if (depositorId != null) {
            list = list.stream().filter(a -> a.getDepositor().getId().equals(depositorId)).toList();
        }
        return list.stream().limit(200).map(this::asnView).toList();
    }

    private Map<String, Object> asnView(AsnEntity a) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("id", a.getId());
        map.put("number", a.getNumber());
        map.put("warehouseId", a.getWarehouseId());
        map.put("depositorId", a.getDepositor().getId());
        map.put("depositorName", a.getDepositor().getName());
        map.put("carrierName", a.getCarrierName());
        map.put("expectedAt", a.getExpectedAt().toString());
        map.put("status", a.getStatus().name());
        map.put("reference", a.getReference());
        map.put("items", a.getItems().stream().map(i -> {
            Map<String, Object> item = new LinkedHashMap<String, Object>();
            item.put("id", i.getId());
            item.put("skuId", i.getSku().getId());
            item.put("sku", i.getSku().getCode());
            item.put("description", i.getSku().getDescription());
            item.put("expectedQty", i.getExpectedQty());
            item.put("receivedQty", i.getReceivedQty());
            item.put("received", i.isReceived());
            return item;
        }).collect(Collectors.toList()));
        receipts.findAll().stream()
                .filter(r -> r.getAsn().getId().equals(a.getId()))
                .findFirst()
                .ifPresent(r -> map.put("receiptId", r.getId()));
        return map;
    }

    @PostMapping("/asns")
    public Map<String, Object> createAsn(@Valid @RequestBody Dtos.AsnIn body) {
        Long depositorId = resolveDepositor(body.depositorId());
        DepositorEntity depositor = depositors.findById(depositorId)
                .orElseThrow(() -> ApiException.notFound("depositor_not_found", "Depositor not found"));
        AsnEntity asn = new AsnEntity();
        asn.setNumber(Ids.padded("ASN-", asns.count() + 1, 6));
        asn.setWarehouseId(body.warehouseId());
        asn.setDepositor(depositor);
        asn.setCarrierName(body.carrierName());
        asn.setExpectedAt(body.expectedAt());
        asn.setReference(body.reference());
        for (Dtos.AsnItemIn item : body.items()) {
            SkuEntity sku = skus.findById(item.skuId())
                    .orElseThrow(() -> ApiException.notFound("sku_not_found", "SKU not found: " + item.skuId()));
            if (!sku.getDepositor().getId().equals(depositorId)) {
                throw ApiException.badRequest("sku_wrong_depositor",
                        "SKU " + sku.getCode() + " does not belong to this depositor");
            }
            AsnItemEntity asnItem = new AsnItemEntity();
            asnItem.setAsn(asn);
            asnItem.setSku(sku);
            asnItem.setExpectedQty(item.expectedQty());
            asn.getItems().add(asnItem);
        }
        asns.save(asn);
        return Map.of("id", asn.getId(), "number", asn.getNumber());
    }

    @PatchMapping("/asns/{id}")
    public Map<String, Object> updateAsn(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        AsnEntity asn = asns.findById(id)
                .orElseThrow(() -> ApiException.notFound("asn_not_found", "ASN not found"));
        if (body.containsKey("status")) {
            AsnEntity.AsnStatus status = AsnEntity.AsnStatus.valueOf(
                    String.valueOf(body.get("status")).toUpperCase());
            if (status == AsnEntity.AsnStatus.CANCELED && asn.getStatus() == AsnEntity.AsnStatus.COMPLETED) {
                throw ApiException.conflict("already_completed", "Completed ASN cannot be canceled");
            }
            asn.setStatus(status);
        }
        if (body.containsKey("expectedAt")) {
            asn.setExpectedAt(Instant.parse(String.valueOf(body.get("expectedAt"))));
        }
        asns.save(asn);
        return Map.of("id", asn.getId(), "status", asn.getStatus().name());
    }

    // ------------------------------------------------------------------ receipt (conference)

    @PostMapping("/receipts")
    public Map<String, Object> openReceipt(@Valid @RequestBody Dtos.ReceiptOpenIn body) {
        ReceiptEntity receipt = receiving.openReceipt(body.asnId(), body.dockId(), body.stagingLocation());
        return Map.of("id", receipt.getId(), "status", receipt.getStatus().name());
    }

    @GetMapping("/receipts/{id}")
    public Map<String, Object> getReceipt(@PathVariable Long id) {
        ReceiptEntity receipt = receiving.receipt(id);
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("id", receipt.getId());
        map.put("asnNumber", receipt.getAsn().getNumber());
        map.put("asnId", receipt.getAsn().getId());
        map.put("stagingLocation", receipt.getStagingLocation());
        map.put("status", receipt.getStatus().name());
        map.put("startedBy", receipt.getStartedBy());
        map.put("startedAt", receipt.getStartedAt().toString());
        map.put("lines", receiptLines.findByReceiptId(id).stream().map(l -> Map.<String, Object>of(
                "id", l.getId(), "sku", l.getSku().getCode(), "lotCode", l.getLotCode() == null ? "" : l.getLotCode(),
                "expiryDate", l.getExpiryDate() == null ? "" : l.getExpiryDate().toString(),
                "qtyGood", l.getQtyGood(), "qtyDamaged", l.getQtyDamaged())).toList());
        map.put("divergences", divergences.findByReceiptId(id).stream().map(d -> Map.<String, Object>of(
                "id", d.getId(), "type", d.getType().name(), "qty", d.getQty(),
                "reason", d.getReason(), "quarantine", d.isQuarantine())).toList());
        return map;
    }

    @PostMapping("/receipts/{id}/scan")
    public Map<String, Object> scan(@PathVariable Long id, @Valid @RequestBody Dtos.ScanIn body) {
        return receiving.scan(id, body.sku(), body.qtyGood(), body.qtyDamaged(),
                body.lotCode(), body.expiryDate(), body.reason());
    }

    @PostMapping("/receipts/{id}/close")
    public Map<String, Object> closeReceipt(@PathVariable Long id) {
        return receiving.closeReceipt(id);
    }

    // ------------------------------------------------------------------ putaway

    @GetMapping("/putaway/tasks")
    public List<Map<String, Object>> putawayTasks(@RequestParam(required = false) String status) {
        List<PutawayTaskEntity> list;
        if (status != null && !status.isBlank()) {
            list = putawayTasks.findByStatusOrderByCreatedAtAsc(PutawayTaskEntity.Status.valueOf(status.toUpperCase()));
        } else {
            list = putawayTasks.findByStatusOrderByCreatedAtAsc(PutawayTaskEntity.Status.PENDING);
        }
        return list.stream().map(this::putawayView).toList();
    }

    @GetMapping("/putaway/tasks/{id}/suggestions")
    public List<Map<String, Object>> putawaySuggestions(@PathVariable Long id) {
        PutawayTaskEntity task = putawayTasks.findById(id)
                .orElseThrow(() -> ApiException.notFound("task_not_found", "Putaway task not found"));
        return suggestions(task);
    }

    @PostMapping("/putaway/tasks/{id}/confirm")
    public Map<String, Object> confirmPutaway(@PathVariable Long id,
                                              @Valid @RequestBody Dtos.PutawayConfirmIn body) {
        PutawayTaskEntity task = receiving.confirmPutaway(id, body.location().toUpperCase());
        return Map.of("id", task.getId(), "status", task.getStatus().name(),
                "confirmedLocation", task.getConfirmedLocation());
    }

    /** Endpoint to preview suggestions for a SKU before receiving. */
    @GetMapping("/putaway/suggest")
    public List<Map<String, Object>> suggest(@RequestParam Long warehouseId, @RequestParam Long depositorId,
                                             @RequestParam Long skuId,
                                             @RequestParam(required = false) String lotCode,
                                             @RequestParam BigDecimal qty) {
        SkuEntity sku = skus.findById(skuId)
                .orElseThrow(() -> ApiException.notFound("sku_not_found", "SKU not found"));
        return putawayService.suggest(warehouseId, depositorId, sku, lotCode, qty).stream()
                .map(s -> Map.<String, Object>of("locationCode", s.locationCode(), "zoneCode", s.zoneCode(),
                        "reason", s.reason())).toList();
    }

    private List<Map<String, Object>> suggestions(PutawayTaskEntity task) {
        return putawayService.suggest(task.getReceipt().getAsn().getWarehouseId(),
                        task.getReceipt().getAsn().getDepositor().getId(), task.getSku(),
                        task.getLotCode(), task.getQty()).stream()
                .limit(5)
                .map(s -> Map.<String, Object>of("locationCode", s.locationCode(), "zoneCode", s.zoneCode(),
                        "reason", s.reason())).toList();
    }

    private Map<String, Object> putawayView(PutawayTaskEntity t) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("id", t.getId());
        map.put("asnNumber", t.getReceipt().getAsn().getNumber());
        map.put("sku", t.getSku().getCode());
        map.put("skuDescription", t.getSku().getDescription());
        map.put("lotCode", t.getLotCode());
        map.put("expiryDate", t.getExpiryDate() == null ? null : t.getExpiryDate().toString());
        map.put("qty", t.getQty());
        map.put("fromLocation", t.getFromLocation());
        map.put("suggestedLocation", t.getSuggestedLocation());
        map.put("confirmedLocation", t.getConfirmedLocation());
        map.put("status", t.getStatus().name());
        return map;
    }

    private Long resolveDepositor(Long requested) {
        JwtService.Principal principal = RakvelAuthFilter.current();
        if (principal.apiKey() || principal.role() == UserEntity.Role.DEPOSITOR) {
            return principal.depositorId();
        }
        if (requested == null) {
            throw ApiException.badRequest("depositor_required", "Select the depositor");
        }
        return requested;
    }

    private void requireStaff() {
        JwtService.Principal principal = RakvelAuthFilter.current();
        if (principal.apiKey() || principal.role() == UserEntity.Role.DEPOSITOR
                || principal.role() == UserEntity.Role.FINANCE) {
            throw ApiException.forbidden("staff_required", "Operation staff only");
        }
    }
}
