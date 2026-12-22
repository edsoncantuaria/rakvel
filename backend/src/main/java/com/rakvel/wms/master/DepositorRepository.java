package com.rakvel.wms.master;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DepositorRepository extends JpaRepository<DepositorEntity, Long> {
    List<DepositorEntity> findByActiveTrueOrderByName();
    java.util.Optional<DepositorEntity> findByTaxId(String taxId);
}
