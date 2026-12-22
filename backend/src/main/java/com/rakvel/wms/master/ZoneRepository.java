package com.rakvel.wms.master;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ZoneRepository extends JpaRepository<ZoneEntity, Long> {
    List<ZoneEntity> findByWarehouseIdOrderById(Long warehouseId);
    Optional<ZoneEntity> findByWarehouseIdAndCode(Long warehouseId, String code);
}
