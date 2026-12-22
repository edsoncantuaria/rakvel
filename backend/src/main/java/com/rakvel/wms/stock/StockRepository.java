package com.rakvel.wms.stock;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface StockRepository extends JpaRepository<StockEntity, Long> {

    List<StockEntity> findBySkuId(Long skuId);

    List<StockEntity> findByLocationCodeAndQtyGreaterThan(String locationCode, BigDecimal qty);

    List<StockEntity> findByDepositorIdAndQtyGreaterThan(Long depositorId, BigDecimal qty);

    List<StockEntity> findBySkuIdAndStatus(Long skuId, StockEntity.StockStatus status);

    Optional<StockEntity> findFirstBySkuIdAndLocationCodeAndLotCodeAndStatus(
            Long skuId, String locationCode, String lotCode, StockEntity.StockStatus status);

    @Query("select s from StockEntity s where s.skuId = :skuId and s.qty > 0 order by " +
            "s.expiryDate asc nulls last")
    List<StockEntity> findForFefo(@Param("skuId") Long skuId);

    @Query("select s from StockEntity s where s.skuId = :skuId and s.qty > 0 " +
            "and s.status = com.rakvel.wms.stock.StockEntity.StockStatus.AVAILABLE order by s.createdAt asc")
    List<StockEntity> findForFifo(@Param("skuId") Long skuId);

    @Query("select s from StockEntity s where s.locationCode = :locationCode and s.qty > 0")
    List<StockEntity> findOccupants(@Param("locationCode") String locationCode);

    boolean existsBySkuId(Long skuId);
}
