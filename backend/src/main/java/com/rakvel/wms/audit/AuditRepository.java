package com.rakvel.wms.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditRepository extends JpaRepository<AuditEntry, Long> {
    Page<AuditEntry> findAllByOrderByAtDesc(Pageable pageable);

    @Query("select a from AuditEntry a where lower(a.entity) like lower(concat('%', :q, '%')) " +
            "or lower(a.actor) like lower(concat('%', :q, '%')) " +
            "or lower(a.entityId) like lower(concat('%', :q, '%')) " +
            "or lower(a.action) like lower(concat('%', :q, '%')) order by a.at desc")
    Page<AuditEntry> search(@Param("q") String q, Pageable pageable);
}
