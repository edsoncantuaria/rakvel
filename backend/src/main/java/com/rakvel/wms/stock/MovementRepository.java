package com.rakvel.wms.stock;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MovementRepository extends JpaRepository<MovementEntity, Long> {

    List<MovementEntity> findBySkuIdOrderByAtDesc(Long skuId);

    List<MovementEntity> findByTypeAndAtBetween(MovementEntity.MovementType type,
                                                java.time.Instant start, java.time.Instant end);

    @Query("select m from MovementEntity m where (:skuId is null or m.skuId = :skuId) " +
            "and (:type is null or m.type = :type) order by m.at desc")
    Page<MovementEntity> findFiltered(@Param("skuId") Long skuId,
                                      @Param("type") MovementEntity.MovementType type,
                                      Pageable pageable);
}
