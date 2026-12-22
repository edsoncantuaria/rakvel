package com.rakvel.wms.master;

import com.rakvel.wms.stock.MovementEntity;
import com.rakvel.wms.stock.MovementRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ABC curve from shipped outbound volume per SKU:
 * A = first 80% of cumulative volume, B = next 15%, C = tail.
 */
@Service
public class AbcService {

    private final SkuRepository skus;
    private final MovementRepository movements;

    public AbcService(SkuRepository skus, MovementRepository movements) {
        this.skus = skus;
        this.movements = movements;
    }

    public Map<String, Long> recalculate() {
        Map<Long, BigDecimal> shippedBySku = new HashMap<>();
        for (MovementEntity m : movements.findByTypeAndAtBetween(
                MovementEntity.MovementType.SHIP,
                java.time.Instant.EPOCH, java.time.Instant.now())) {
            shippedBySku.merge(m.getSkuId(), m.getQty(), BigDecimal::add);
        }
        List<Map.Entry<Long, BigDecimal>> ranked = shippedBySku.entrySet().stream()
                .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                .toList();
        BigDecimal total = ranked.stream().map(Map.Entry::getValue)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, Long> counts = new HashMap<>();
        if (total.signum() == 0) {
            return counts;
        }
        BigDecimal cumulative = BigDecimal.ZERO;
        for (Map.Entry<Long, BigDecimal> entry : ranked) {
            cumulative = cumulative.add(entry.getValue());
            double ratio = cumulative.divide(total, 4, RoundingMode.HALF_UP).doubleValue();
            String klass = ratio <= 0.80 ? "A" : ratio <= 0.95 ? "B" : "C";
            SkuEntity sku = skus.findById(entry.getKey()).orElse(null);
            if (sku != null) {
                sku.setAbcClass(klass);
                skus.save(sku);
                counts.merge(klass, 1L, Long::sum);
            }
        }
        return counts;
    }
}
