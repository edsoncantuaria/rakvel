package com.rakvel.wms.inbound;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface DockRepository extends JpaRepository<DockEntity, Long> {
    List<DockEntity> findByWarehouseId(Long warehouseId);

    @Query("select d from DockEntity d where d.warehouseId = :warehouseId and d.active = true " +
            "and d.receiving = true")
    List<DockEntity> findReceiving(@Param("warehouseId") Long warehouseId);
}
