package com.evalu.tecnica.infrastructure.adapter.postgres.repository;

import com.evalu.tecnica.infrastructure.adapter.postgres.entity.PrecintoJpa;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PrecintoRepository extends JpaRepository<PrecintoJpa, Long> {

    Optional<PrecintoJpa> findBySerial(String serial);

    /** Bloquea la fila del precinto hasta el fin de la transaccion: serializa envios de la misma cadena. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PrecintoJpa p where p.serial = :serial")
    Optional<PrecintoJpa> findBySerialForUpdate(@Param("serial") String serial);
}
