package com.rakvel.wms.audit;

import com.rakvel.wms.auth.RakvelAuthFilter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class AuditService {

    private final AuditRepository repository;

    public AuditService(AuditRepository repository) {
        this.repository = repository;
    }

    public void record(String action, String entity, Object entityId,
                       Object before, Object after, Long warehouseId) {
        AuditEntry entry = new AuditEntry();
        entry.setAction(action);
        entry.setEntity(entity);
        entry.setEntityId(String.valueOf(entityId));
        entry.setBeforeState(truncate(before));
        entry.setAfterState(truncate(after));
        entry.setWarehouseId(warehouseId);
        try {
            entry.setActor(RakvelAuthFilter.currentActor());
        } catch (Exception e) {
            entry.setActor("system");
        }
        repository.save(entry);
    }

    public void record(String action, String entity, Object entityId, Object after) {
        record(action, entity, entityId, null, after, null);
    }

    private String truncate(Object state) {
        if (state == null) return null;
        String s = state instanceof Map<?, ?> m ? m.toString() : state.toString();
        return s.length() > 2000 ? s.substring(0, 2000) : s;
    }

    public Page<AuditEntry> search(String query, int page, int size) {
        PageRequest request = PageRequest.of(Math.max(0, page), Math.min(100, Math.max(1, size)));
        if (query == null || query.isBlank()) {
            return repository.findAllByOrderByAtDesc(request);
        }
        return repository.search(query, request);
    }
}
