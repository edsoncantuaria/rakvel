package com.rakvel.wms.inventory;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AdjustmentRepository extends JpaRepository<AdjustmentEntity, Long> {
    List<AdjustmentEntity> findAllByOrderByIdDesc();
}
