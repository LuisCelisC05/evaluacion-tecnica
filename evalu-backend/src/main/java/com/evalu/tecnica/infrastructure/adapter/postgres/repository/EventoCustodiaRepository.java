package com.evalu.tecnica.infrastructure.adapter.postgres.repository;

import com.evalu.tecnica.infrastructure.adapter.postgres.entity.EventoCustodiaJpa;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventoCustodiaRepository extends JpaRepository<EventoCustodiaJpa, Long> {

    @Query("select e from EventoCustodiaJpa e join fetch e.precinto where e.idEvento = :idEvento")
    Optional<EventoCustodiaJpa> findByIdEvento(@Param("idEvento") UUID idEvento);

    @Query("""
            select e from EventoCustodiaJpa e join fetch e.precinto p
            where p.serial = :serial
            order by e.fechaHoraEvento, e.llegaEn, e.id
            """)
    List<EventoCustodiaJpa> findCadenaBySerial(@Param("serial") String serial);
}
