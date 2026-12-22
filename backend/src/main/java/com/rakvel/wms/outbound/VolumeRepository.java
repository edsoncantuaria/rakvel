package com.rakvel.wms.outbound;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VolumeRepository extends JpaRepository<VolumeEntity, Long> {
    List<VolumeEntity> findByOrderId(Long orderId);
    Optional<VolumeEntity> findByCode(String code);
}
