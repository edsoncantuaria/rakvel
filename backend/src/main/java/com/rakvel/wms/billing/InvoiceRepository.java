package com.rakvel.wms.billing;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<InvoiceEntity, Long> {
    Optional<InvoiceEntity> findByNumber(String number);
    List<InvoiceEntity> findAllByOrderByIdDesc();
    List<InvoiceEntity> findByDepositorIdOrderByIdDesc(Long depositorId);
    List<InvoiceEntity> findByStatus(InvoiceEntity.Status status);
}
