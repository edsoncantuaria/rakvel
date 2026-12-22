package com.rakvel.wms.auth;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ApiKeyRepository extends JpaRepository<ApiKeyEntity, Long> {
    java.util.Optional<ApiKeyEntity> findByKeyHashAndActiveTrue(String keyHash);
}
