package com.rakvel.wms.inbound;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReceiptLineRepository extends JpaRepository<ReceiptLineEntity, Long> {
    List<ReceiptLineEntity> findByReceiptId(Long receiptId);
}
