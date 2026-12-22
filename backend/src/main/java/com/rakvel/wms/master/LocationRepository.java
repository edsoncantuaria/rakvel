package com.rakvel.wms.master;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface LocationRepository extends JpaRepository<LocationEntity, Long> {

    Optional<LocationEntity> findByCode(String code);

    List<LocationEntity> findByWarehouseIdOrderById(Long warehouseId);

    List<LocationEntity> findByWarehouseIdAndZoneId(Long warehouseId, Long zoneId);

    List<LocationEntity> findByZoneTypeAndStatus(com.rakvel.wms.master.ZoneEntity.ZoneType type,
                                                 LocationEntity.LocStatus status);

    @Query("select l from LocationEntity l where l.warehouse.id = :warehouseId " +
            "and l.status <> com.rakvel.wms.master.LocationEntity.LocStatus.BLOCKED")
    List<LocationEntity> findUsable(@Param("warehouseId") Long warehouseId);

    @Query("select l from LocationEntity l where lower(l.code) like lower(concat('%', :q, '%'))")
    List<LocationEntity> search(@Param("q") String q);

    long countByWarehouseId(Long warehouseId);

    long countByWarehouseIdAndStatus(Long warehouseId, LocationEntity.LocStatus status);
}
