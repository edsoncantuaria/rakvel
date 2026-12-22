package com.rakvel.wms.inbound;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AsnRepository extends JpaRepository<AsnEntity, Long> {
    List<AsnEntity> findAllByOrderByIdDesc();
    List<AsnEntity> findByStatus(com.rakvel.wms.inbound.AsnEntity.AsnStatus status);
    List<AsnEntity> findByDepositorIdOrderByIdDesc(Long depositorId);
    long countByStatus(com.rakvel.wms.inbound.AsnEntity.AsnStatus status);
}
