package com.rakvel.wms.outbound;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ShipmentRepository extends JpaRepository<ShipmentEntity, Long> {
    List<ShipmentEntity> findAllByOrderByIdDesc();
    List<ShipmentEntity> findByStatus(ShipmentEntity.Status status);
    List<ShipmentEntity> findByDockIdAndStatus(Long dockId, ShipmentEntity.Status status);
    List<ShipmentEntity> findByManifestCode(String manifestCode);
}
