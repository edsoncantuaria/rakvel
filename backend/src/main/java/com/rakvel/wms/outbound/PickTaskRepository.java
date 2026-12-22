package com.rakvel.wms.outbound;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PickTaskRepository extends JpaRepository<PickTaskEntity, Long> {
    List<PickTaskEntity> findByWaveIdOrderByPickSequenceAsc(Long waveId);
    List<PickTaskEntity> findByStatus(PickTaskEntity.Status status);
}
