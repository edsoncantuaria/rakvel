package com.rakvel.wms.inbound;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReceiptRepository extends JpaRepository<ReceiptEntity, Long> {
    List<ReceiptEntity> findByStatus(ReceiptEntity.Status status);
    List<ReceiptEntity> findAllByOrderByIdDesc();
}
