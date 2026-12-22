package com.rakvel.wms.inbound;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PutawayTaskRepository extends JpaRepository<PutawayTaskEntity, Long> {
    List<PutawayTaskEntity> findByStatusOrderByCreatedAtAsc(PutawayTaskEntity.Status status);
    List<PutawayTaskEntity> findByReceiptId(Long receiptId);
}
