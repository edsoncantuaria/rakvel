package com.rakvel.wms.integration;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WebhookDeliveryRepository extends JpaRepository<WebhookDeliveryEntity, Long> {
    List<WebhookDeliveryEntity> findTop100ByOrderByCreatedAtDesc();
    List<WebhookDeliveryEntity> findBySubscriptionIdOrderByCreatedAtDesc(Long subscriptionId);
    List<WebhookDeliveryEntity> findByStatus(WebhookDeliveryEntity.Status status);
}
