package com.rakvel.wms.outbound;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WaveRepository extends JpaRepository<WaveEntity, Long> {
    List<WaveEntity> findAllByOrderByIdDesc();
    List<WaveEntity> findByStatus(WaveEntity.Status status);
}
