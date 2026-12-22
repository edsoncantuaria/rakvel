package com.rakvel.wms.inventory;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CountTaskRepository extends JpaRepository<CountTaskEntity, Long> {
    List<CountTaskEntity> findByCampaignId(Long campaignId);
    List<CountTaskEntity> findByStatus(CountTaskEntity.Status status);
}
