package com.rakvel.wms.master;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface SkuRepository extends JpaRepository<SkuEntity, Long> {

    Optional<SkuEntity> findByDepositorIdAndCode(Long depositorId, String code);

    Optional<SkuEntity> findByEan(String ean);

    List<SkuEntity> findByDepositorId(Long depositorId);

    @Query("select s from SkuEntity s where lower(s.code) like lower(concat('%', :q, '%')) " +
            "or lower(s.description) like lower(concat('%', :q, '%')) " +
            "or lower(coalesce(s.ean,'')) like lower(concat('%', :q, '%'))")
    List<SkuEntity> search(@Param("q") String q);
}
