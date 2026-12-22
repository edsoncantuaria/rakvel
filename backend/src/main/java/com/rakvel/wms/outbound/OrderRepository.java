package com.rakvel.wms.outbound;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<OrderEntity, Long> {
    Optional<OrderEntity> findByNumber(String number);
    List<OrderEntity> findAllByOrderByIdDesc();
    List<OrderEntity> findByDepositorIdOrderByIdDesc(Long depositorId);
    List<OrderEntity> findByStatus(OrderEntity.OrderStatus status);
    List<OrderEntity> findByWarehouseIdAndStatus(Long warehouseId, OrderEntity.OrderStatus status);
    long countByStatus(OrderEntity.OrderStatus status);
}
