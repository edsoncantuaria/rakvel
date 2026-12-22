package com.rakvel.wms.inbound;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DivergenceRepository extends JpaRepository<DivergenceEntity, Long> {
    List<DivergenceEntity> findByReceiptId(Long receiptId);
}
