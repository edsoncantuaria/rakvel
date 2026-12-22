package com.rakvel.wms.outbound;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AllocationRepository extends JpaRepository<AllocationEntity, Long> {
    List<AllocationEntity> findByWaveId(Long waveId);
    List<AllocationEntity> findByOrderItemId(Long orderItemId);
}
