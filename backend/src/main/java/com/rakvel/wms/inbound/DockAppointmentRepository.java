package com.rakvel.wms.inbound;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface DockAppointmentRepository extends JpaRepository<DockAppointmentEntity, Long> {

    @Query("select a from DockAppointmentEntity a where a.dock.id = :dockId " +
            "and a.status <> com.rakvel.wms.inbound.DockAppointmentEntity.Status.CANCELED " +
            "and a.startsAt < :end and a.endsAt > :start")
    List<DockAppointmentEntity> findOverlapping(@Param("dockId") Long dockId,
                                                @Param("start") Instant start, @Param("end") Instant end);

    @Query("select a from DockAppointmentEntity a where a.startsAt between :start and :end " +
            "and a.status <> com.rakvel.wms.inbound.DockAppointmentEntity.Status.CANCELED " +
            "order by a.startsAt")
    List<DockAppointmentEntity> findDay(@Param("start") Instant start, @Param("end") Instant end);

    List<DockAppointmentEntity> findAllByOrderByStartsAtAsc();

    List<DockAppointmentEntity> findByAsnId(Long asnId);
}
