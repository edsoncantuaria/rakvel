package com.rakvel.wms.settings;

import com.rakvel.wms.audit.AuditService;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** App settings: FEFO alert thresholds and integrations toggles. */
@Service
public class SettingsService {

    public static final String FEFO_THRESHOLDS = "fefo.alert.days";

    private final AppSettingRepository repository;
    private final AuditService audit;

    public SettingsService(AppSettingRepository repository, AuditService audit) {
        this.repository = repository;
        this.audit = audit;
    }

    public List<Integer> fefoThresholds() {
        return repository.findBySettingKey(FEFO_THRESHOLDS)
                .map(s -> java.util.Arrays.stream(s.getSettingValue().split(","))
                        .map(String::trim).filter(v -> v.matches("\\d+"))
                        .map(Integer::parseInt).sorted().toList())
                .orElse(List.of(30, 60, 90));
    }

    public Map<String, Object> all() {
        Map<String, Object> map = new LinkedHashMap<String, Object>();
        map.put(FEFO_THRESHOLDS, fefoThresholds());
        return map;
    }

    public Map<String, Object> update(String key, String value) {
        AppSettingEntity setting = repository.findBySettingKey(key).orElseGet(() -> {
            AppSettingEntity created = new AppSettingEntity();
            created.setSettingKey(key);
            return created;
        });
        String before = setting.getSettingValue();
        setting.setSettingValue(value);
        repository.save(setting);
        audit.record("update", "setting", key, Map.of("value", before == null ? "" : before),
                Map.of("value", value), null);
        return all();
    }
}
