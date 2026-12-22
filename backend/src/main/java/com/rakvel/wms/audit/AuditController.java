package com.rakvel.wms.audit;

import org.springframework.data.domain.Page;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/audit")
public class AuditController {

    private final AuditService service;

    public AuditController(AuditService service) {
        this.service = service;
    }

    @GetMapping
    public Map<String, Object> list(@RequestParam(required = false) String q,
                                    @RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "20") int size) {
        Page<AuditEntry> result = service.search(q, page, size);
        List<Map<String, Object>> items = result.getContent().stream().map(a -> Map.<String, Object>of(
                "id", a.getId(), "at", a.getAt().toString(), "actor", a.getActor(),
                "action", a.getAction(), "entity", a.getEntity(), "entityId", a.getEntityId(),
                "before", a.getBeforeState() == null ? "" : a.getBeforeState(),
                "after", a.getAfterState() == null ? "" : a.getAfterState())).toList();
        return Map.of("content", items, "page", result.getNumber(), "totalPages", result.getTotalPages(),
                "totalElements", result.getTotalElements());
    }
}
