package com.rakvel.wms.stock;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LotBlockRepository extends JpaRepository<LotBlockEntity, Long> {
    Optional<LotBlockEntity> findFirstBySkuIdAndLotCodeAndActiveTrueOrderByIdDesc(Long skuId, String lotCode);
    List<LotBlockEntity> findByActiveTrue();
    boolean existsBySkuIdAndLotCodeAndActiveTrue(Long skuId, String lotCode);
}
