package com.rakvel.wms.inventory;

import com.rakvel.wms.TestBase;
import com.rakvel.wms.audit.AuditRepository;
import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.master.*;
import com.rakvel.wms.stock.StockEntity;
import com.rakvel.wms.stock.StockRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Cycle counting: blind count, automatic recount above tolerance,
 * supervisor-approved adjustment with mandatory reason and audit trail.
 */
class CountTest extends TestBase {

    @Autowired
    private CountService countService;
    @Autowired
    private CountTaskRepository tasks;
    @Autowired
    private StockRepository stocks;
    @Autowired
    private AuditRepository audits;

    @Test
    void blindCountDivergenceTriggersRecountAndAdjustmentNeedsApproval() {
        WarehouseEntity wh = warehouse("WC1");
        location(wh, "RSD", "R01", "P01", "N1", "A", bd(1000), bd(2), null, null);
        DepositorEntity dep = depositor("Depositor C1", "31313131000131");
        SkuEntity sku = sku(dep, "C1-SKU", "PACK", false, false, null, null, "0.01");
        putStock(wh, dep, sku, wh.getCode() + "-R01-P01-N1-A", null, null,
                new BigDecimal("100"), StockEntity.StockStatus.AVAILABLE);

        CountCampaignEntity campaign = countService.create(wh.getId(),
                CountCampaignEntity.ScopeType.LOCATION, wh.getCode() + "-R01-P01-N1-A",
                new BigDecimal("2"), "supervisor");
        var campaignTasks = tasks.findByCampaignId(campaign.getId());
        assertThat(campaignTasks).hasSize(1);
        CountTaskEntity task = campaignTasks.get(0);

        // Blind count within tolerance → COUNTED, no recount.
        var counted = countService.submitCount(task.getId(), new BigDecimal("101"), "counter-1");
        assertThat(counted.getStatus()).isEqualTo(CountTaskEntity.Status.COUNTED);

        // Divergent count on the same stock row (system 100): tolerance 2% → 98 counted diverges.
        CountTaskEntity second = new CountTaskEntity();
        second.setCampaign(campaign);
        second.setLocationCode(task.getLocationCode());
        second.setSkuId(task.getSkuId());
        second.setSystemQty(new BigDecimal("100"));
        tasks.save(second);
        var recount = countService.submitCount(second.getId(), new BigDecimal("90"), "counter-1");
        // Diff (10 > 2) and first attempt → automatic recount task.
        assertThat(recount.getId()).isNotEqualTo(second.getId());
        assertThat(recount.getAttempt()).isEqualTo(2);
        assertThat(second.getStatus()).isEqualTo(CountTaskEntity.Status.DIVERGENT);

        // The recount task is itself counted (still blind).
        var recountResult = countService.submitCount(recount.getId(), new BigDecimal("90"), "counter-2");
        assertThat(recountResult.getStatus()).isEqualTo(CountTaskEntity.Status.DIVERGENT);

        // Only supervisor can approve the adjustment; reason is mandatory.
        assertThatThrownBy(() -> countService.approveAdjustment(recount.getId(), " ", "supervisor"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("reason");

        var adjustment = countService.approveAdjustment(recount.getId(),
                "Breakage found while counting", "supervisor");
        assertThat(adjustment.getDiff()).isEqualByComparingTo(new BigDecimal("-10"));
        // Stock corrected at the address.
        var balances = stocks.findByLocationCodeAndQtyGreaterThan(recount.getLocationCode(), BigDecimal.ZERO)
                .stream().filter(s -> s.getSkuId().equals(sku.getId())).toList();
        assertThat(balances).anySatisfy(s -> assertThat(s.getQty()).isEqualByComparingTo(new BigDecimal("90")));
        // Audit trail recorded the adjustment.
        assertThat(audits.findAll().stream().anyMatch(a -> "adjust".equals(a.getAction()))).isTrue();
        assertThat(recount.getStatus()).isEqualTo(CountTaskEntity.Status.ADJUSTED);
    }

    @Test
    void countMatchingSystemQtyCannotBeAdjusted() {
        WarehouseEntity wh = warehouse("WC2");
        location(wh, "RSD", "R01", "P01", "N1", "A", bd(1000), bd(2), null, null);
        DepositorEntity dep = depositor("Depositor C2", "32323232000132");
        SkuEntity sku = sku(dep, "C2-SKU", "PACK", false, false, null, null, "0.01");
        putStock(wh, dep, sku, wh.getCode() + "-R01-P01-N1-A", null, null,
                new BigDecimal("50"), StockEntity.StockStatus.AVAILABLE);

        CountCampaignEntity campaign = countService.create(wh.getId(),
                CountCampaignEntity.ScopeType.LOCATION, wh.getCode() + "-R01-P01-N1-A",
                BigDecimal.ZERO, "supervisor");
        CountTaskEntity task = tasks.findByCampaignId(campaign.getId()).get(0);
        countService.submitCount(task.getId(), new BigDecimal("50"), "counter-1");
        assertThatThrownBy(() -> countService.approveAdjustment(task.getId(), "no diff", "supervisor"))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("nothing to adjust");
    }

    private static BigDecimal bd(double value) {
        return BigDecimal.valueOf(value);
    }
}
