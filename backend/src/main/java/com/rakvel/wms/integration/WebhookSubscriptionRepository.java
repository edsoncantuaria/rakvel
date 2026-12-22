package com.rakvel.wms.integration;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface WebhookSubscriptionRepository extends JpaRepository<WebhookSubscriptionEntity, Long> {
    List<WebhookSubscriptionEntity> findByActiveTrue();

    @Query("select s from WebhookSubscriptionEntity s where s.active = true " +
            "and (:depositorId is null or s.depositorId is null or s.depositorId = :depositorId)")
    List<WebhookSubscriptionEntity> findActive(@Param("depositorId") Long depositorId);
}
