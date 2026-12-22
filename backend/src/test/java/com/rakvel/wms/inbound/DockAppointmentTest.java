package com.rakvel.wms.inbound;

import com.rakvel.wms.TestBase;
import com.rakvel.wms.common.ApiException;
import com.rakvel.wms.master.WarehouseEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Dock scheduling: overlapping windows on the same dock conflict;
 * different docks or sequential windows are accepted.
 */
class DockAppointmentTest extends TestBase {

    @Autowired
    private ReceivingService receiving;

    @Test
    void overlappingWindowOnSameDockConflicts() {
        WarehouseEntity wh = warehouse("WD1");
        var dock = docks.findByWarehouseId(wh.getId()).get(0);
        Instant start = utc(3, 9);
        Instant end = utc(3, 11);

        receiving.schedule(dock.getId(), start, end, "Carrier One", null);

        // Overlapping window on the same dock → conflict.
        assertThatThrownBy(() -> receiving.schedule(dock.getId(), utc(3, 10), utc(3, 12), "Carrier Two", null))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("already booked");

        // Adjacent (non-overlapping) window is fine.
        assertThatCode(() -> receiving.schedule(dock.getId(), end, utc(3, 13), "Carrier Three", null))
                .doesNotThrowAnyException();

        // Same window on another dock is fine.
        var other = docks.findByWarehouseId(wh.getId()).get(1);
        assertThatCode(() -> receiving.schedule(other.getId(), start, end, "Carrier Four", null))
                .doesNotThrowAnyException();
    }

    @Test
    void invalidWindowRejected() {
        WarehouseEntity wh = warehouse("WD2");
        var dock = docks.findByWarehouseId(wh.getId()).get(0);
        assertThatThrownBy(() -> receiving.schedule(dock.getId(), utc(1, 10), utc(1, 9), "Carrier", null))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("after the start");
    }
}
