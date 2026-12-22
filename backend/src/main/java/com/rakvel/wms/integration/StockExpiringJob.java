package com.rakvel.wms.integration;

import com.rakvel.wms.master.SkuEntity;
import com.rakvel.wms.master.SkuRepository;
import com.rakvel.wms.settings.SettingsService;
import com.rakvel.wms.stock.StockEntity;
import com.rakvel.wms.stock.StockRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Daily sweep that fires the stock.expiring webhook for stock expiring
 * within the first FEFO threshold, and logs the alert in the delivery log.
 */
@Component
public class StockExpiringJob {

    private final StockRepository stocks;
    private final SkuRepository skus;
    private final SettingsService settings;
    private final WebhookService webhooks;

    public StockExpiringJob(StockRepository stocks, SkuRepository skus, SettingsService settings,
                            WebhookService webhooks) {
        this.stocks = stocks;
        this.skus = skus;
        this.settings = settings;
        this.webhooks = webhooks;
    }

    @Scheduled(fixedDelay = 6 * 3600 * 1000L, initialDelay = 30_000)
    public void sweep() {
        List<Integer> thresholds = settings.fefoThresholds();
        if (thresholds.isEmpty()) return;
        int first = thresholds.get(0);
        LocalDate limit = LocalDate.now(ZoneId.of("UTC")).plusDays(first);
        LocalDate today = LocalDate.now(ZoneId.of("UTC"));
        Map<Long, List<Map<String, Object>>> byDepositor = new LinkedHashMap<>();
        for (StockEntity s : stocks.findAll()) {
            if (s.getExpiryDate() == null || s.getQty().signum() <= 0) continue;
            if (s.getStatus() == StockEntity.StockStatus.BLOCKED
                    || s.getStatus() == StockEntity.StockStatus.QUARANTINE) continue;
            if (!s.getExpiryDate().isAfter(limit)) {
                SkuEntity sku = skus.findById(s.getSkuId()).orElse(null);
                if (sku == null) continue;
                Map<String, Object> row = new LinkedHashMap<String, Object>();
                row.put("sku", sku.getCode());
                row.put("locationCode", s.getLocationCode());
                row.put("lotCode", s.getLotCode());
                row.put("expiryDate", s.getExpiryDate().toString());
                row.put("daysLeft", (int) java.time.temporal.ChronoUnit.DAYS.between(today, s.getExpiryDate()));
                row.put("qty", s.getQty());
                byDepositor.computeIfAbsent(s.getDepositorId(), k -> new java.util.ArrayList<>()).add(row);
            }
        }
        for (Map.Entry<Long, List<Map<String, Object>>> entry : byDepositor.entrySet()) {
            Map<String, Object> payload = new LinkedHashMap<String, Object>();
            payload.put("depositorId", entry.getKey());
            payload.put("thresholdDays", first);
            payload.put("stock", entry.getValue());
            webhooks.fire("stock.expiring", entry.getKey(), payload);
        }
    }
}
