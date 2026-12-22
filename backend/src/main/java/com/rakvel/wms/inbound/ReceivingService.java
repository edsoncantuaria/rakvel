package com.rakvel.wms.inbound;

import com.rakvel.wms.auth.RakvelAuthFilter;
import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.common.Ids;
import com.rakvel.wms.integration.WebhookService;
import com.rakvel.wms.master.LocationEntity;
import com.rakvel.wms.master.LocationRepository;
import com.rakvel.wms.master.SkuEntity;
import com.rakvel.wms.master.SkuRepository;
import com.rakvel.wms.stock.StockService;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class ReceivingService {

    private final AsnRepository asns;
    private final ReceiptRepository receipts;
    private final ReceiptLineRepository receiptLines;
    private final DivergenceRepository divergences;
    private final PutawayTaskRepository putawayTasks;
    private final DockRepository docks;
    private final DockAppointmentRepository appointments;
    private final LocationRepository locations;
    private final SkuRepository skus;
    private final StockService stockService;
    private final PutawayService putawayService;
    private final WebhookService webhooks;

    public ReceivingService(AsnRepository asns, ReceiptRepository receipts,
                            ReceiptLineRepository receiptLines, DivergenceRepository divergences,
                            PutawayTaskRepository putawayTasks, DockRepository docks,
                            DockAppointmentRepository appointments, LocationRepository locations,
                            SkuRepository skus, StockService stockService,
                            PutawayService putawayService, WebhookService webhooks) {
        this.asns = asns;
        this.receipts = receipts;
        this.receiptLines = receiptLines;
        this.divergences = divergences;
        this.putawayTasks = putawayTasks;
        this.docks = docks;
        this.appointments = appointments;
        this.locations = locations;
        this.skus = skus;
        this.stockService = stockService;
        this.putawayService = putawayService;
        this.webhooks = webhooks;
    }

    // ------------------------------------------------------------------ appointments

    @Transactional
    public DockAppointmentEntity schedule(Long dockId, Instant startsAt, Instant endsAt,
                                          String carrierName, Long asnId) {
        if (!endsAt.isAfter(startsAt)) {
            throw ApiException.badRequest("invalid_window", "The window end must be after the start");
        }
        DockEntity dock = docks.findById(dockId)
                .orElseThrow(() -> ApiException.notFound("dock_not_found", "Dock not found"));
        List<DockAppointmentEntity> overlapping = appointments.findOverlapping(dockId, startsAt, endsAt);
        if (!overlapping.isEmpty()) {
            DockAppointmentEntity clash = overlapping.get(0);
            throw ApiException.conflict("dock_conflict",
                    "Dock " + dock.getCode() + " is already booked between "
                            + clash.getStartsAt() + " and " + clash.getEndsAt());
        }
        DockAppointmentEntity appointment = new DockAppointmentEntity();
        appointment.setDock(dock);
        appointment.setStartsAt(startsAt);
        appointment.setEndsAt(endsAt);
        appointment.setCarrierName(carrierName);
        appointment.setAsnId(asnId);
        appointments.save(appointment);
        return appointment;
    }

    // ------------------------------------------------------------------ receipt flow

    @Transactional
    public ReceiptEntity openReceipt(Long asnId, Long dockId, String stagingLocation) {
        AsnEntity asn = asns.findById(asnId)
                .orElseThrow(() -> ApiException.notFound("asn_not_found", "ASN not found"));
        if (asn.getStatus() == AsnEntity.AsnStatus.COMPLETED) {
            throw ApiException.conflict("asn_completed", "This ASN is already completed");
        }
        LocationEntity staging = locations.findByCode(stagingLocation)
                .orElseThrow(() -> ApiException.notFound("location_not_found",
                        "Staging address " + stagingLocation + " does not exist"));
        if (dockId != null) {
            docks.findById(dockId)
                    .orElseThrow(() -> ApiException.notFound("dock_not_found", "Dock not found"));
        }
        ReceiptEntity receipt = new ReceiptEntity();
        receipt.setAsn(asn);
        receipt.setDockId(dockId);
        receipt.setStagingLocation(stagingLocation);
        receipt.setStartedBy(actorOrSystem());
        receipts.save(receipt);
        asn.setStatus(AsnEntity.AsnStatus.RECEIVING);
        asns.save(asn);
        return receipt;
    }

    /** Actor for audit fields; falls back when no request context (jobs, tests). */
    static String actorOrSystem() {
        try {
            return RakvelAuthFilter.currentActor();
        } catch (Exception e) {
            return "system";
        }
    }

    /**
     * One scan during conference: reads the SKU (by code or EAN) and the
     * quantity; lot and expiry follow the SKU rules. Damaged units are
     * reported separately and go to quarantine.
     */
    @Transactional
    public Map<String, Object> scan(Long receiptId, String skuScan, BigDecimal qtyGood,
                                    BigDecimal qtyDamaged, String lotCode, LocalDate expiryDate,
                                    String reason) {
        ReceiptEntity receipt = receipts.findById(receiptId)
                .orElseThrow(() -> ApiException.notFound("receipt_not_found", "Receipt not found"));
        if (receipt.getStatus() == ReceiptEntity.Status.CLOSED) {
            throw ApiException.conflict("receipt_closed", "This receipt is already closed");
        }
        AsnEntity asn = receipt.getAsn();
        SkuEntity sku = resolveSku(asn, skuScan);
        AsnItemEntity item = asn.getItems().stream()
                .filter(i -> i.getSku().getId().equals(sku.getId()))
                .findFirst()
                .orElseThrow(() -> ApiException.badRequest("sku_not_in_asn",
                        "SKU " + sku.getCode() + " is not in ASN " + asn.getNumber()));
        if (qtyGood.compareTo(BigDecimal.ZERO) <= 0
                && (qtyDamaged == null || qtyDamaged.compareTo(BigDecimal.ZERO) <= 0)) {
            throw ApiException.badRequest("qty_required", "Read a quantity greater than zero");
        }
        if (sku.isLotControlled() && (lotCode == null || lotCode.isBlank())) {
            throw ApiException.badRequest("lot_required",
                    "SKU " + sku.getCode() + " requires the lot code");
        }
        if (sku.isExpiryControlled() && expiryDate == null) {
            throw ApiException.badRequest("expiry_required",
                    "SKU " + sku.getCode() + " requires the expiry date");
        }
        BigDecimal good = qtyGood == null ? BigDecimal.ZERO : qtyGood;
        BigDecimal damaged = qtyDamaged == null ? BigDecimal.ZERO : qtyDamaged;

        if (good.signum() > 0) {
            stockService.receive(asn.getWarehouseId(), asn.getDepositor().getId(), sku,
                    receipt.getStagingLocation(), lotCode, expiryDate, good,
                    asn.getNumber(), "Receipt at " + receipt.getStagingLocation());
            item.setReceivedQty(item.getReceivedQty().add(good));
            ReceiptLineEntity line = new ReceiptLineEntity();
            line.setReceipt(receipt);
            line.setAsnItem(item);
            line.setSku(sku);
            line.setLotCode(lotCode);
            line.setExpiryDate(expiryDate);
            line.setQtyGood(good);
            line.setScannedBy(actorOrSystem());
            receiptLines.save(line);
        }
        if (damaged.signum() > 0) {
            if (reason == null || reason.isBlank()) {
                throw ApiException.badRequest("reason_required",
                        "Damaged units require the divergence reason");
            }
            String quarantineLocation = quarantineAddressFor(asn.getWarehouseId());
            stockService.quarantine(asn.getWarehouseId(), asn.getDepositor().getId(), sku,
                    null, quarantineLocation, lotCode, expiryDate, damaged, reason);
            item.setReceivedQty(item.getReceivedQty().add(damaged));
            DivergenceEntity divergence = new DivergenceEntity();
            divergence.setReceipt(receipt);
            divergence.setAsnItem(item);
            divergence.setType(DivergenceEntity.Type.DAMAGE);
            divergence.setQty(damaged);
            divergence.setReason(reason);
            divergence.setQuarantine(true);
            divergences.save(divergence);
        }
        BigDecimal expected = item.getExpectedQty();
        if (item.getReceivedQty().compareTo(expected) > 0) {
            DivergenceEntity divergence = new DivergenceEntity();
            divergence.setReceipt(receipt);
            divergence.setAsnItem(item);
            divergence.setType(DivergenceEntity.Type.OVER);
            divergence.setQty(item.getReceivedQty().subtract(expected));
            divergence.setReason("Received above the ASN quantity");
            divergences.save(divergence);
        }
        if (item.getReceivedQty().compareTo(expected) >= 0) {
            item.setReceived(true);
        }
        return Map.of("ok", true, "sku", sku.getCode(),
                "received", item.getReceivedQty(), "expected", expected);
    }

    /** Closes the receipt: shortages become divergences; good lines become putaway tasks. */
    @Transactional
    public Map<String, Object> closeReceipt(Long receiptId) {
        ReceiptEntity receipt = receipts.findById(receiptId)
                .orElseThrow(() -> ApiException.notFound("receipt_not_found", "Receipt not found"));
        if (receipt.getStatus() == ReceiptEntity.Status.CLOSED) {
            throw ApiException.conflict("receipt_closed", "This receipt is already closed");
        }
        AsnEntity asn = receipt.getAsn();
        int shortages = 0;
        int tasksCreated = 0;
        for (AsnItemEntity item : asn.getItems()) {
            if (item.getReceivedQty().compareTo(item.getExpectedQty()) < 0) {
                DivergenceEntity divergence = new DivergenceEntity();
                divergence.setReceipt(receipt);
                divergence.setAsnItem(item);
                divergence.setType(DivergenceEntity.Type.SHORT);
                divergence.setQty(item.getExpectedQty().subtract(item.getReceivedQty()));
                divergence.setReason("Shortage against the ASN");
                divergence.setQuarantine(false);
                divergences.save(divergence);
                shortages++;
            }
            // One putaway task per lot received for this item (good units at staging).
            Map<String, BigDecimal> byLot = new LinkedHashMap<>();
            Map<String, LocalDate> lotExpiry = new LinkedHashMap<>();
            for (ReceiptLineEntity line : receiptLines.findByReceiptId(receipt.getId())) {
                if (!line.getAsnItem().getId().equals(item.getId())) continue;
                String lotKey = line.getLotCode() == null ? "" : line.getLotCode();
                byLot.merge(lotKey, line.getQtyGood(), BigDecimal::add);
                lotExpiry.putIfAbsent(lotKey, line.getExpiryDate());
            }
            for (Map.Entry<String, BigDecimal> entry : byLot.entrySet()) {
                List<PutawayService.Suggestion> suggestions = putawayService.suggest(
                        asn.getWarehouseId(), asn.getDepositor().getId(), item.getSku(),
                        entry.getKey().isEmpty() ? null : entry.getKey(), entry.getValue());
                if (suggestions.isEmpty()) {
                    throw ApiException.conflict("no_putaway_location",
                            "No free address compatible with SKU " + item.getSku().getCode()
                                    + " — create compatible addresses before closing the receipt");
                }
                PutawayTaskEntity task = new PutawayTaskEntity();
                task.setReceipt(receipt);
                task.setSku(item.getSku());
                task.setLotCode(entry.getKey().isEmpty() ? null : entry.getKey());
                task.setExpiryDate(lotExpiry.get(entry.getKey()));
                task.setQty(entry.getValue());
                task.setFromLocation(receipt.getStagingLocation());
                task.setSuggestedLocation(suggestions.get(0).locationCode());
                putawayTasks.save(task);
                tasksCreated++;
            }
        }
        receipt.setStatus(ReceiptEntity.Status.CLOSED);
        receipt.setFinishedAt(Instant.now());
        receipt.setFinishedBy(actorOrSystem());
        receipts.save(receipt);
        asn.setStatus(AsnEntity.AsnStatus.COMPLETED);
        asn.setCompletedAt(Instant.now());
        asns.save(asn);

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("asnNumber", asn.getNumber());
        payload.put("depositorId", asn.getDepositor().getId());
        payload.put("depositorName", asn.getDepositor().getName());
        payload.put("items", asn.getItems().stream().map(i -> Map.of(
                "sku", i.getSku().getCode(),
                "expected", i.getExpectedQty(),
                "received", i.getReceivedQty())).toList());
        webhooks.fire("asn.received", asn.getDepositor().getId(), payload);
        return Map.of("putawayTasks", tasksCreated, "shortages", shortages);
    }

    @Transactional
    public PutawayTaskEntity confirmPutaway(Long taskId, String confirmedLocation) {
        PutawayTaskEntity task = putawayTasks.findById(taskId)
                .orElseThrow(() -> ApiException.notFound("task_not_found", "Putaway task not found"));
        if (task.getStatus() == PutawayTaskEntity.Status.DONE) {
            throw ApiException.conflict("task_done", "This putaway task is already done");
        }
        PutawayTaskEntity done = putawayService.confirm(task, confirmedLocation,
                ReceivingService.actorOrSystem());
        return done;
    }

    private SkuEntity resolveSku(AsnEntity asn, String scan) {
        String value = scan.trim().toUpperCase();
        return asn.getItems().stream().map(AsnItemEntity::getSku)
                .filter(Objects::nonNull)
                .filter(s -> s.getCode().equalsIgnoreCase(value)
                        || (s.getEan() != null && s.getEan().equals(value)))
                .findFirst()
                .or(() -> skus.findByEan(value))
                .orElseThrow(() -> ApiException.notFound("sku_not_found",
                        "No SKU matches the read code " + scan));
    }

    private String quarantineAddressFor(Long warehouseId) {
        return locations.findUsable(warehouseId).stream()
                .filter(l -> l.getZone().getType() == com.rakvel.wms.master.ZoneEntity.ZoneType.QUARANTINE)
                .filter(l -> l.getStatus() != LocationEntity.LocStatus.BLOCKED)
                .map(LocationEntity::getCode)
                .findFirst()
                .orElseThrow(() -> ApiException.conflict("no_quarantine",
                        "No quarantine address available in this warehouse"));
    }

    public ReceiptEntity receipt(Long id) {
        return receipts.findById(id)
                .orElseThrow(() -> ApiException.notFound("receipt_not_found", "Receipt not found"));
    }
}
