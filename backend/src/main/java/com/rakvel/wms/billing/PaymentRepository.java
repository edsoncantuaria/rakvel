package com.rakvel.wms.billing;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaymentRepository extends JpaRepository<PaymentEntity, Long> {
    List<PaymentEntity> findByInvoiceIdOrderByIdDesc(Long invoiceId);
}
