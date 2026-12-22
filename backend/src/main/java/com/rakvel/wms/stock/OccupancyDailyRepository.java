package com.rakvel.wms.stock;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface OccupancyDailyRepository extends JpaRepository<OccupancyDailyEntity, Long> {

    Optional<OccupancyDailyEntity> findByDayAndWarehouseIdAndDepositorId(LocalDate day, Long warehouseId, Long depositorId);

    @Query("select o from OccupancyDailyEntity o where o.depositorId = :depositorId " +
            "and o.day between :start and :end")
    List<OccupancyDailyEntity> findRange(@Param("depositorId") Long depositorId,
                                         @Param("start") LocalDate start, @Param("end") LocalDate end);

    @Query("select coalesce(sum(o.pallets), 0) from OccupancyDailyEntity o where o.depositorId = :depositorId " +
            "and o.day between :start and :end")
    BigDecimal sumPallets(@Param("depositorId") Long depositorId,
                          @Param("start") LocalDate start, @Param("end") LocalDate end);

    @Query("select coalesce(sum(o.volumeM3), 0) from OccupancyDailyEntity o where o.depositorId = :depositorId " +
            "and o.day between :start and :end")
    BigDecimal sumVolume(@Param("depositorId") Long depositorId,
                         @Param("start") LocalDate start, @Param("end") LocalDate end);
}
