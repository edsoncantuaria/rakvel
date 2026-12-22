package com.rakvel.wms.dashboard;

import com.rakvel.wms.inbound.AsnEntity;
import com.rakvel.wms.inbound.AsnRepository;
import com.rakvel.wms.inbound.DockAppointmentEntity;
import com.rakvel.wms.inbound.DockAppointmentRepository;
import com.rakvel.wms.inbound.PutawayTaskEntity;
import com.rakvel.wms.inbound.PutawayTaskRepository;
import com.rakvel.wms.master.LocationEntity;
import com.rakvel.wms.master.LocationRepository;
import com.rakvel.wms.outbound.PickTaskEntity;
import com.rakvel.wms.outbound.PickTaskRepository;
import com.rakvel.wms.outbound.WaveEntity;
import com.rakvel.wms.outbound.WaveRepository;
import com.rakvel.wms.stock.StockService;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

/** Warehouse panel: occupancy map, docks of the day, queues, waves, expiries. */
@Service
public class DashboardService {

    private final LocationRepository locations;
    private final StockService stockService;
    private final DockAppointmentRepository appointments;
    private final AsnRepository asns;
    private final PutawayTaskRepository putawayTasks;
    private final WaveRepository waves;
    private final PickTaskRepository pickTasks;

    public DashboardService(LocationRepository locations, StockService stockService,
                            DockAppointmentRepository appointments, AsnRepository asns,
                            PutawayTaskRepository putawayTasks, WaveRepository waves,
                            PickTaskRepository pickTasks) {
        this.locations = locations;
        this.stockService = stockService;
        this.appointments = appointments;
        this.asns = asns;
        this.putawayTasks = putawayTasks;
        this.waves = waves;
        this.pickTasks = pickTasks;
    }

    public Map<String, Object> overview(Long warehouseId) {
        Map<String, Object> map = new LinkedHashMap<String, Object>();

        // Occupancy elevation: streets × (buildings × levels), colored by status.
        Map<String, Map<String, List<Map<String, Object>>>> elevation = new TreeMap<>();
        long free = 0;
        long occupied = 0;
        long blocked = 0;
        long inventory = 0;
        for (LocationEntity l : locations.findByWarehouseIdOrderById(warehouseId)) {
            String street = l.getStreet();
            elevation.computeIfAbsent(street, k -> new TreeMap<>());
            String building = l.getBuilding();
            elevation.get(street).computeIfAbsent(building, k -> new ArrayList<>());
            Map<String, Object> cell = new LinkedHashMap<String, Object>();
            cell.put("code", l.getCode());
            cell.put("level", l.getLevel());
            cell.put("position", l.getPosition());
            cell.put("status", l.getStatus().name());
            cell.put("zoneType", l.getZone().getType().name());
            elevation.get(street).get(building).add(cell);
            switch (l.getStatus()) {
                case FREE -> free++;
                case OCCUPIED -> occupied++;
                case BLOCKED -> blocked++;
                case INVENTORY -> inventory++;
            }
        }
        map.put("elevation", elevation);
        map.put("totals", Map.of("free", free, "occupied", occupied, "blocked", blocked,
                "inventory", inventory,
                "occupancyPct", free + occupied > 0
                        ? Math.round(occupied * 1000.0 / (free + occupied)) / 10.0 : 0));

        // Docks of the day.
        LocalDate today = LocalDate.now(ZoneId.of("UTC"));
        Instant dayStart = today.atStartOfDay(ZoneId.of("UTC")).toInstant();
        Instant dayEnd = today.plusDays(1).atStartOfDay(ZoneId.of("UTC")).toInstant();
        map.put("docksToday", appointments.findDay(dayStart, dayEnd).stream()
                .map(a -> Map.<String, Object>of("id", a.getId(), "dockCode", a.getDock().getCode(),
                        "carrierName", a.getCarrierName(), "startsAt", a.getStartsAt().toString(),
                        "endsAt", a.getEndsAt().toString(), "status", a.getStatus().name())).toList());

        // Queues.
        map.put("asnsReceiving", asns.findByStatus(AsnEntity.AsnStatus.RECEIVING).stream()
                .map(a -> Map.<String, Object>of("number", a.getNumber(),
                        "depositorName", a.getDepositor().getName(),
                        "items", a.getItems().size())).toList());
        map.put("putawayPending", putawayTasks
                .findByStatusOrderByCreatedAtAsc(PutawayTaskEntity.Status.PENDING).stream()
                .limit(10).map(t -> Map.<String, Object>of("id", t.getId(), "sku", t.getSku().getCode(),
                        "qty", t.getQty(), "suggestedLocation", t.getSuggestedLocation())).toList());
        map.put("putawayPendingCount", putawayTasks
                .findByStatusOrderByCreatedAtAsc(PutawayTaskEntity.Status.PENDING).size());

        // Waves in progress.
        map.put("waves", waves.findAllByOrderByIdDesc().stream()
                .filter(w -> w.getStatus() == WaveEntity.Status.RELEASED
                        || w.getStatus() == WaveEntity.Status.IN_PROGRESS)
                .limit(5).map(w -> {
                    List<PickTaskEntity> tasks = pickTasks.findByWaveIdOrderByPickSequenceAsc(w.getId());
                    long done = tasks.stream().filter(t -> t.getStatus() != PickTaskEntity.Status.PENDING).count();
                    return Map.<String, Object>of("code", w.getCode(), "status", w.getStatus().name(),
                            "pickTasks", tasks.size(), "picked", done);
                }).toList());

        // Expiring soon (FEFO thresholds).
        Map<String, List<Map<String, Object>>> alerts = stockService.fefoAlerts(List.of(30, 60, 90));
        map.put("expiring30", alerts.getOrDefault("30d", List.of()).stream().limit(10)
                .collect(Collectors.toList()));
        return map;
    }
}
