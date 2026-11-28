package com.evalu.tecnica.infrastructure.adapter.postgres.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/** La cedula y la observacion quedan fuera de {@code toString()} para que no lleguen a registros. */
@Entity
@Table(name = "evento_custodia",
        uniqueConstraints = @UniqueConstraint(name = "uk_evento_id_evento", columnNames = "id_evento"),
        indexes = @Index(name = "idx_evento_cadena", columnList = "precinto_id, fecha_hora_evento, llega_en"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@ToString(exclude = {"cedulaConductor", "observacion", "precinto"})
public class EventoCustodiaJpa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "id_evento", nullable = false)
    private UUID idEvento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "precinto_id", nullable = false)
    private PrecintoJpa precinto;

    @Column(name = "tipo", nullable = false, length = 12)
    private String tipo;

    @Column(name = "fecha_hora_evento", nullable = false)
    private Instant fechaHoraEvento;

    @Column(name = "llega_en", nullable = false)
    private Instant llegaEn;

    @Column(name = "origen", nullable = false, length = 20)
    private String origen;

    @Column(name = "inspector", nullable = false, length = 30)
    private String inspector;

    @Column(name = "placa", nullable = false, length = 6)
    private String placa;

    @Column(name = "contenedor", nullable = false, length = 11)
    private String contenedor;

    @Column(name = "cedula_conductor", nullable = false, length = 10)
    private String cedulaConductor;

    @Column(name = "resultado", length = 10)
    private String resultado;

    @Column(name = "observacion", length = 500)
    private String observacion;
}
