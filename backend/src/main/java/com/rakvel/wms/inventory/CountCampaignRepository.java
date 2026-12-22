package com.rakvel.wms.inventory;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CountCampaignRepository extends JpaRepository<CountCampaignEntity, Long> {
    List<CountCampaignEntity> findAllByOrderByIdDesc();
}
