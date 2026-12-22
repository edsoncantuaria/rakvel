package com.rakvel.wms.master;

import com.rakvel.wms.audit.AuditService;
import com.rakvel.wms.auth.JwtService;
import com.rakvel.wms.auth.RakvelAuthFilter;
import com.rakvel.wms.auth.UserEntity;
import com.rakvel.wms.common.ApiException;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1")
public class MasterController {

    public interface Dtos {
        record WarehouseIn(@NotBlank @Size(max = 12) String code, @NotBlank String name,
                           String city, String address) {}
        record ZoneIn(@NotBlank String code, @NotBlank String name, ZoneEntity.ZoneType type) {}
        record LocationIn(@NotBlank String zoneCode, @NotBlank @Size(max = 40) String code,
                          LocationEntity.LocType type, BigDecimal maxWeightKg, BigDecimal maxVolumeM3,
                          BigDecimal tempMinC, BigDecimal tempMaxC) {}
        record LocationRangeIn(@NotBlank String zoneCode, @NotNull @Min(1) @Max(200) Integer streets,
                               @NotNull @Min(1) @Max(200) Integer buildings,
                               @NotNull @Min(1) @Max(20) Integer levels,
                               @NotBlank String positions,
                               LocationEntity.LocType type,
                               BigDecimal maxWeightKg, BigDecimal maxVolumeM3,
                               BigDecimal tempMinC, BigDecimal tempMaxC) {}
        record DepositorIn(@NotBlank String name, @NotBlank @Size(min = 11, max = 20) String taxId,
                           @Email String email, String phone, String address) {}
        record TariffIn(TariffLineEntity.Service service, @NotNull @DecimalMin("0.0001") BigDecimal price) {}
        record ContractIn(@NotNull LocalDate startsOn, @NotNull LocalDate endsOn,
                          @DecimalMin("0.00") BigDecimal monthlyMinimum,
                          @NotEmpty List<TariffIn> tariffLines) {}
        record SkuIn(@NotBlank String code, @NotBlank String description, String ean,
                     @NotBlank String unit, BigDecimal unitWeightKg, BigDecimal unitVolumeM3,
                     BigDecimal palletFactor, Boolean lotControlled, Boolean expiryControlled,
                     BigDecimal tempMinC, BigDecimal tempMaxC, Integer minStock) {}
    }

    private final WarehouseRepository warehouses;
    private final ZoneRepository zones;
    private final LocationRepository locations;
    private final DepositorRepository depositors;
    private final ContractRepository contracts;
    private final SkuRepository skus;
    private final AuditService audit;
    private final AbcService abcService;

    public MasterController(WarehouseRepository warehouses, ZoneRepository zones,
                            LocationRepository locations, DepositorRepository depositors,
                            ContractRepository contracts, SkuRepository skus,
                            AuditService audit, AbcService abcService) {
        this.warehouses = warehouses;
        this.zones = zones;
        this.locations = locations;
        this.depositors = depositors;
        this.contracts = contracts;
        this.skus = skus;
        this.audit = audit;
        this.abcService = abcService;
    }

    // ------------------------------------------------------------------ warehouses

    @GetMapping("/warehouses")
    public List<Map<String, Object>> listWarehouses() {
        return warehouses.findAll().stream().map(w -> {
            long total = locations.countByWarehouseId(w.getId());
            long occupied = locations.countByWarehouseIdAndStatus(w.getId(), LocationEntity.LocStatus.OCCUPIED);
            Map<String, Object> map = new LinkedHashMap<String, Object>();
            map.put("id", w.getId());
            map.put("code", w.getCode());
            map.put("name", w.getName());
            map.put("city", w.getCity());
            map.put("address", w.getAddress());
            map.put("active", w.isActive());
            map.put("locationCount", total);
            map.put("occupiedCount", occupied);
            return map;
        }).toList();
    }

    @PostMapping("/warehouses")
    public Map<String, Object> createWarehouse(@Valid @RequestBody Dtos.WarehouseIn body) {
        warehouses.findByCode(body.code()).ifPresent(w -> {
            throw ApiException.conflict("code_taken", "Warehouse code already exists");
        });
        WarehouseEntity w = new WarehouseEntity();
        w.setCode(body.code().toUpperCase());
        w.setName(body.name());
        w.setCity(body.city());
        w.setAddress(body.address());
        warehouses.save(w);
        audit.record("create", "warehouse", w.getId(), Map.of("code", w.getCode(), "name", w.getName()));
        return Map.of("id", w.getId(), "code", w.getCode());
    }

    // ------------------------------------------------------------------ zones

    @GetMapping("/warehouses/{whId}/zones")
    public List<Map<String, Object>> listZones(@PathVariable Long whId) {
        return zones.findByWarehouseIdOrderById(whId).stream().map(z -> Map.<String, Object>of(
                "id", z.getId(), "code", z.getCode(), "name", z.getName(), "type", z.getType().name())).toList();
    }

    @PostMapping("/warehouses/{whId}/zones")
    public Map<String, Object> createZone(@PathVariable Long whId, @Valid @RequestBody Dtos.ZoneIn body) {
        WarehouseEntity wh = warehouses.findById(whId)
                .orElseThrow(() -> ApiException.notFound("warehouse_not_found", "Warehouse not found"));
        zones.findByWarehouseIdAndCode(whId, body.code()).ifPresent(z -> {
            throw ApiException.conflict("code_taken", "Zone code already exists in this warehouse");
        });
        ZoneEntity z = new ZoneEntity();
        z.setWarehouse(wh);
        z.setCode(body.code().toUpperCase());
        z.setName(body.name());
        z.setType(body.type());
        zones.save(z);
        audit.record("create", "zone", z.getId(), Map.of("warehouse", wh.getCode(), "code", z.getCode()));
        return Map.of("id", z.getId());
    }

    // ------------------------------------------------------------------ locations

    @GetMapping("/warehouses/{whId}/locations")
    public Map<String, Object> listLocations(@PathVariable Long whId,
                                             @RequestParam(required = false) String q,
                                             @RequestParam(required = false) Long zoneId,
                                             @RequestParam(required = false) String status,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "50") int size) {
        List<LocationEntity> all = locations.findByWarehouseIdOrderById(whId);
        var stream = all.stream();
        if (q != null && !q.isBlank()) stream = stream.filter(l -> l.getCode().toLowerCase().contains(q.toLowerCase()));
        if (zoneId != null) stream = stream.filter(l -> l.getZone().getId().equals(zoneId));
        if (status != null && !status.isBlank()) {
            stream = stream.filter(l -> l.getStatus().name().equalsIgnoreCase(status));
        }
        List<LocationEntity> filtered = stream.toList();
        int from = Math.min(page * size, filtered.size());
        int to = Math.min(from + size, filtered.size());
        List<Map<String, Object>> content = filtered.subList(from, to).stream()
                .map(this::locationView).collect(Collectors.toList());
        return Map.of("content", content, "page", page, "totalElements", filtered.size(),
                "totalPages", (filtered.size() + size - 1) / size);
    }

    private Map<String, Object> locationView(LocationEntity l) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("id", l.getId());
        map.put("code", l.getCode());
        map.put("zone", l.getZone().getCode());
        map.put("zoneType", l.getZone().getType().name());
        map.put("zoneName", l.getZone().getName());
        map.put("warehouseCode", l.getWarehouse().getCode());
        map.put("street", l.getStreet());
        map.put("building", l.getBuilding());
        map.put("level", l.getLevel());
        map.put("position", l.getPosition());
        map.put("type", l.getType().name());
        map.put("status", l.getStatus().name());
        map.put("maxWeightKg", l.getMaxWeightKg());
        map.put("maxVolumeM3", l.getMaxVolumeM3());
        map.put("tempMinC", l.getTempMinC());
        map.put("tempMaxC", l.getTempMaxC());
        return map;
    }

    @PostMapping("/warehouses/{whId}/locations")
    public Map<String, Object> createLocation(@PathVariable Long whId, @Valid @RequestBody Dtos.LocationIn body) {
        WarehouseEntity wh = warehouses.findById(whId)
                .orElseThrow(() -> ApiException.notFound("warehouse_not_found", "Warehouse not found"));
        ZoneEntity zone = zones.findByWarehouseIdAndCode(whId, body.zoneCode())
                .orElseThrow(() -> ApiException.notFound("zone_not_found", "Zone not found"));
        String code = body.code().toUpperCase();
        locations.findByCode(code).ifPresent(l -> {
            throw ApiException.conflict("code_taken", "Location code already exists");
        });
        LocationEntity parts = parseLocationCode(code);
        LocationEntity l = new LocationEntity();
        l.setWarehouse(wh);
        l.setZone(zone);
        l.setCode(code);
        l.setStreet(parts.getStreet());
        l.setBuilding(parts.getBuilding());
        l.setLevel(parts.getLevel());
        l.setPosition(parts.getPosition());
        applyOptional(l, body.type(), body.maxWeightKg(), body.maxVolumeM3(), body.tempMinC(), body.tempMaxC());
        locations.save(l);
        audit.record("create", "location", l.getId(), Map.of("code", l.getCode()));
        return Map.of("id", l.getId(), "code", l.getCode());
    }

    /** Batch generation by range: SP1-R01..R03 × P01..P05 × N1..N4 × A,B. */
    @PostMapping("/warehouses/{whId}/locations/generate")
    public Map<String, Object> generateLocations(@PathVariable Long whId,
                                                 @Valid @RequestBody Dtos.LocationRangeIn body) {
        WarehouseEntity wh = warehouses.findById(whId)
                .orElseThrow(() -> ApiException.notFound("warehouse_not_found", "Warehouse not found"));
        ZoneEntity zone = zones.findByWarehouseIdAndCode(whId, body.zoneCode())
                .orElseThrow(() -> ApiException.notFound("zone_not_found", "Zone not found"));
        String prefix = wh.getCode().toUpperCase();
        List<String> positions = Arrays.stream(body.positions().toUpperCase().split("[,;]"))
                .map(String::trim).filter(s -> !s.isEmpty()).toList();
        if (positions.isEmpty()) {
            throw ApiException.badRequest("positions_required", "At least one position letter is required");
        }
        int created = 0;
        int skipped = 0;
        for (int s = 1; s <= body.streets(); s++) {
            for (int b = 1; b <= body.buildings(); b++) {
                for (int n = 1; n <= body.levels(); n++) {
                    for (String pos : positions) {
                        String code = String.format("%s-%s-R%02d-P%02d-N%d-%s",
                                prefix, zone.getCode(), s, b, n, pos);
                        if (locations.findByCode(code).isPresent()) {
                            skipped++;
                            continue;
                        }
                        LocationEntity l = new LocationEntity();
                        l.setWarehouse(wh);
                        l.setZone(zone);
                        l.setCode(code);
                        l.setStreet(String.format("R%02d", s));
                        l.setBuilding(String.format("P%02d", b));
                        l.setLevel(String.format("N%d", n));
                        l.setPosition(pos);
                        applyOptional(l, body.type(), body.maxWeightKg(), body.maxVolumeM3(),
                                body.tempMinC(), body.tempMaxC());
                        locations.save(l);
                        created++;
                    }
                }
            }
        }
        audit.record("generate", "location", whId, Map.of("created", created, "skipped", skipped));
        return Map.of("created", created, "skipped", skipped);
    }

    @PatchMapping("/locations/{id}")
    public Map<String, Object> updateLocation(@PathVariable Long id,
                                              @RequestBody Map<String, Object> body) {
        LocationEntity l = locations.findById(id)
                .orElseThrow(() -> ApiException.notFound("location_not_found", "Location not found"));
        String before = l.getStatus().name();
        if (body.containsKey("status")) {
            LocationEntity.LocStatus status = LocationEntity.LocStatus.valueOf(
                    String.valueOf(body.get("status")).toUpperCase());
            l.setStatus(status);
        }
        locations.save(l);
        audit.record("update", "location", l.getId(), Map.of("status", before),
                Map.of("status", l.getStatus().name()), l.getWarehouse().getId());
        return Map.of("id", l.getId(), "status", l.getStatus().name());
    }

    private void applyOptional(LocationEntity l, LocationEntity.LocType type, BigDecimal maxWeightKg,
                               BigDecimal maxVolumeM3, BigDecimal tempMinC, BigDecimal tempMaxC) {
        if (type != null) l.setType(type);
        if (maxWeightKg != null) l.setMaxWeightKg(maxWeightKg);
        if (maxVolumeM3 != null) l.setMaxVolumeM3(maxVolumeM3);
        l.setTempMinC(tempMinC);
        l.setTempMaxC(tempMaxC);
    }

    static LocationEntity parseStructure(String code) {
        return parseLocationCode(code);
    }

    private static LocationEntity parseLocationCode(String code) {
        String[] parts = code.split("-");
        boolean shortForm = parts.length == 5;
        boolean zonedForm = parts.length == 6;
        if ((!shortForm && !zonedForm)
                || !parts[parts.length - 4].matches("R\\d+")
                || !parts[parts.length - 3].matches("P\\d+")
                || !parts[parts.length - 2].matches("N\\d+")) {
            throw ApiException.badRequest("invalid_location_code",
                    "Address must follow the pattern WH-ZONE-R03-P02-N1-A (street, building, level, position)");
        }
        int offset = parts.length - 5;
        LocationEntity skeleton = new LocationEntity();
        skeleton.setStreet(parts[1 + offset]);
        skeleton.setBuilding(parts[2 + offset]);
        skeleton.setLevel(parts[3 + offset]);
        skeleton.setPosition(parts[4 + offset]);
        return skeleton;
    }

    // ------------------------------------------------------------------ depositors + contracts

    @GetMapping("/depositors")
    public List<Map<String, Object>> listDepositors() {
        JwtService.Principal principal = RakvelAuthFilter.current();
        if (principal.role() == UserEntity.Role.DEPOSITOR) {
            return depositors.findById(principal.depositorId()).map(d -> List.of(depositorView(d)))
                    .orElse(List.of());
        }
        return depositors.findAll().stream().map(this::depositorView).toList();
    }

    private Map<String, Object> depositorView(DepositorEntity d) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("id", d.getId());
        map.put("name", d.getName());
        map.put("taxId", d.getTaxId());
        map.put("email", d.getEmail());
        map.put("phone", d.getPhone());
        map.put("address", d.getAddress());
        map.put("active", d.isActive());
        map.put("createdAt", d.getCreatedAt().toString());
        contracts.findByDepositorIdAndActiveTrue(d.getId()).ifPresent(c -> map.put("contract", contractView(c)));
        return map;
    }

    private Map<String, Object> contractView(ContractEntity c) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("id", c.getId());
        map.put("number", c.getNumber());
        map.put("startsOn", c.getStartsOn().toString());
        map.put("endsOn", c.getEndsOn().toString());
        map.put("monthlyMinimum", c.getMonthlyMinimum());
        map.put("active", c.isActive());
        map.put("tariffLines", c.getTariffLines().stream().map(t -> Map.<String, Object>of(
                "id", t.getId(), "service", t.getService().name(), "price", t.getPrice())).toList());
        return map;
    }

    @PostMapping("/depositors")
    public Map<String, Object> createDepositor(@Valid @RequestBody Dtos.DepositorIn body) {
        depositors.findByTaxId(body.taxId()).ifPresent(d -> {
            throw ApiException.conflict("taxid_taken", "A depositor with this tax ID already exists");
        });
        DepositorEntity d = new DepositorEntity();
        d.setName(body.name());
        d.setTaxId(body.taxId());
        d.setEmail(body.email());
        d.setPhone(body.phone());
        d.setAddress(body.address());
        depositors.save(d);
        audit.record("create", "depositor", d.getId(), Map.of("name", d.getName()));
        return Map.of("id", d.getId());
    }

    @PatchMapping("/depositors/{id}")
    public Map<String, Object> updateDepositor(@PathVariable Long id,
                                               @RequestBody Map<String, Object> body) {
        DepositorEntity d = depositors.findById(id)
                .orElseThrow(() -> ApiException.notFound("depositor_not_found", "Depositor not found"));
        if (body.containsKey("name")) d.setName(String.valueOf(body.get("name")));
        if (body.containsKey("email")) d.setEmail(String.valueOf(body.get("email")));
        if (body.containsKey("phone")) d.setPhone(String.valueOf(body.get("phone")));
        if (body.containsKey("address")) d.setAddress(String.valueOf(body.get("address")));
        if (body.containsKey("active")) d.setActive(Boolean.parseBoolean(String.valueOf(body.get("active"))));
        depositors.save(d);
        audit.record("update", "depositor", d.getId(), Map.of("name", d.getName(), "active", d.isActive()));
        return Map.of("id", d.getId());
    }

    @PostMapping("/depositors/{id}/contract")
    public Map<String, Object> createContract(@PathVariable Long id, @Valid @RequestBody Dtos.ContractIn body) {
        DepositorEntity d = depositors.findById(id)
                .orElseThrow(() -> ApiException.notFound("depositor_not_found", "Depositor not found"));
        if (!body.endsOn().isAfter(body.startsOn())) {
            throw ApiException.badRequest("invalid_period", "Contract end must be after start");
        }
        contracts.findByDepositorIdAndActiveTrue(id).ifPresent(c -> {
            throw ApiException.conflict("contract_active", "This depositor already has an active contract");
        });
        ContractEntity c = new ContractEntity();
        c.setDepositor(d);
        c.setNumber("CTR-" + d.getId() + "-" + body.startsOn().getYear());
        c.setStartsOn(body.startsOn());
        c.setEndsOn(body.endsOn());
        c.setMonthlyMinimum(body.monthlyMinimum() == null ? BigDecimal.ZERO : body.monthlyMinimum());
        for (Dtos.TariffIn t : body.tariffLines()) {
            TariffLineEntity line = new TariffLineEntity();
            line.setContract(c);
            line.setService(t.service());
            line.setPrice(t.price());
            c.getTariffLines().add(line);
        }
        contracts.save(c);
        audit.record("create", "contract", c.getId(), Map.of("depositor", d.getName(), "number", c.getNumber()));
        return Map.of("id", c.getId(), "number", c.getNumber());
    }

    // ------------------------------------------------------------------ SKUs

    @GetMapping("/skus")
    public List<Map<String, Object>> listSkus(@RequestParam(required = false) Long depositorId,
                                              @RequestParam(required = false) String q) {
        JwtService.Principal principal = RakvelAuthFilter.current();
        List<SkuEntity> list;
        if (principal.role() == UserEntity.Role.DEPOSITOR) {
            list = principal.depositorId() == null ? List.of()
                    : skus.findByDepositorId(principal.depositorId());
        } else if (depositorId != null) {
            list = skus.findByDepositorId(depositorId);
        } else {
            list = skus.findAll();
        }
        if (q != null && !q.isBlank()) {
            String needle = q.toLowerCase();
            list = list.stream().filter(s ->
                    s.getCode().toLowerCase().contains(needle)
                            || s.getDescription().toLowerCase().contains(needle)
                            || (s.getEan() != null && s.getEan().contains(needle))).toList();
        }
        return list.stream().limit(500).map(this::skuView).toList();
    }

    private Map<String, Object> skuView(SkuEntity s) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put("id", s.getId());
        map.put("depositorId", s.getDepositor().getId());
        map.put("depositorName", s.getDepositor().getName());
        map.put("code", s.getCode());
        map.put("description", s.getDescription());
        map.put("ean", s.getEan());
        map.put("unit", s.getUnit());
        map.put("unitWeightKg", s.getUnitWeightKg());
        map.put("unitVolumeM3", s.getUnitVolumeM3());
        map.put("palletFactor", s.getPalletFactor());
        map.put("lotControlled", s.isLotControlled());
        map.put("expiryControlled", s.isExpiryControlled());
        map.put("tempMinC", s.getThermalRange().getTempMinC());
        map.put("tempMaxC", s.getThermalRange().getTempMaxC());
        map.put("minStock", s.getMinStock());
        map.put("abcClass", s.getAbcClass());
        return map;
    }

    @PostMapping("/skus")
    public Map<String, Object> createSku(@Valid @RequestBody Dtos.SkuIn body,
                                         @RequestParam(required = false) Long depositorId) {
        JwtService.Principal principal = RakvelAuthFilter.current();
        Long depId;
        if (principal.role() == UserEntity.Role.DEPOSITOR) {
            depId = principal.depositorId();
        } else if (depositorId != null) {
            depId = depositorId;
        } else {
            throw ApiException.badRequest("depositor_required", "Select the depositor for this SKU");
        }
        DepositorEntity dep = depositors.findById(depId)
                .orElseThrow(() -> ApiException.notFound("depositor_not_found", "Depositor not found"));
        skus.findByDepositorIdAndCode(depId, body.code()).ifPresent(s -> {
            throw ApiException.conflict("code_taken", "SKU code already exists for this depositor");
        });
        if (body.ean() != null && !body.ean().isBlank()) {
            EanValidator.requireValid(body.ean(), "EAN/GTIN");
            skus.findByEan(body.ean()).ifPresent(s -> {
                throw ApiException.conflict("ean_taken", "EAN/GTIN already registered");
            });
        }
        SkuEntity s = new SkuEntity();
        s.setDepositor(dep);
        s.setCode(body.code().toUpperCase());
        s.setDescription(body.description());
        s.setEan(body.ean());
        s.setUnit(body.unit());
        if (body.unitWeightKg() != null) s.setUnitWeightKg(body.unitWeightKg());
        if (body.unitVolumeM3() != null) s.setUnitVolumeM3(body.unitVolumeM3());
        if (body.palletFactor() != null) s.setPalletFactor(body.palletFactor());
        if (body.lotControlled() != null) s.setLotControlled(body.lotControlled());
        if (body.expiryControlled() != null) s.setExpiryControlled(body.expiryControlled());
        s.getThermalRange().setTempMinC(body.tempMinC());
        s.getThermalRange().setTempMaxC(body.tempMaxC());
        if (body.minStock() != null) s.setMinStock(body.minStock());
        skus.save(s);
        audit.record("create", "sku", s.getId(), Map.of("depositor", dep.getName(), "code", s.getCode()));
        return Map.of("id", s.getId(), "code", s.getCode());
    }

    @PatchMapping("/skus/{id}")
    public Map<String, Object> updateSku(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        SkuEntity s = skus.findById(id)
                .orElseThrow(() -> ApiException.notFound("sku_not_found", "SKU not found"));
        if (body.containsKey("description")) s.setDescription(String.valueOf(body.get("description")));
        if (body.containsKey("ean")) {
            String ean = String.valueOf(body.get("ean"));
            if (!ean.isBlank()) EanValidator.requireValid(ean, "EAN/GTIN");
            s.setEan(ean.isBlank() ? null : ean);
        }
        if (body.containsKey("minStock")) s.setMinStock(Integer.parseInt(String.valueOf(body.get("minStock"))));
        if (body.containsKey("palletFactor")) s.setPalletFactor(new BigDecimal(String.valueOf(body.get("palletFactor"))));
        if (body.containsKey("lotControlled")) s.setLotControlled(Boolean.parseBoolean(String.valueOf(body.get("lotControlled"))));
        if (body.containsKey("expiryControlled")) s.setExpiryControlled(Boolean.parseBoolean(String.valueOf(body.get("expiryControlled"))));
        skus.save(s);
        audit.record("update", "sku", s.getId(), Map.of("code", s.getCode()));
        return Map.of("id", s.getId());
    }

    /** Recalculates the ABC curve from shipped outbound volume per SKU. */
    @PostMapping("/skus/abc/recalculate")
    public Map<String, Object> recalculateAbc() {
        Map<String, Long> updated = abcService.recalculate();
        audit.record("recalculate", "sku_abc", "batch", updated);
        return Map.of("updated", updated.size());
    }
}
