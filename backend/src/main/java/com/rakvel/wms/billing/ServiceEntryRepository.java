package com.rakvel.wms.billing;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface ServiceEntryRepository extends JpaRepository<ServiceEntryEntity, Long> {
    List<ServiceEntryEntity> findByDepositorIdAndDayBetweenAndInvoiceIdIsNull(
            Long depositorId, LocalDate start, LocalDate end);
    List<ServiceEntryEntity> findAllByOrderByIdDesc();
}
