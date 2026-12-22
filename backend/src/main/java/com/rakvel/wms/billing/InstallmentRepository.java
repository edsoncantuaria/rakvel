package com.rakvel.wms.billing;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InstallmentRepository extends JpaRepository<InstallmentEntity, Long> {
    List<InstallmentEntity> findByInvoiceIdOrderByNumberAsc(Long invoiceId);
}
