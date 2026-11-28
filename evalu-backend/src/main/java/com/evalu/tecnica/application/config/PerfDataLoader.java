package com.evalu.tecnica.application.config;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Solo con el perfil {@code perf}: precarga un volumen alto de precintos y eventos con insercion por
 * lotes para medir el p95 con las tablas grandes. Los primeros {@code con-eventos} precintos reciben
 * {@code eventos-por-precinto} eventos (INSTALACION y VERIFICACION INTEGRO); el resto queda ASIGNADO
 * para que la medicion de escritura registre instalaciones nuevas. Seriales: PR + (30000000 + i) + digito.
 */
@Component
@Profile("perf")
public class PerfDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PerfDataLoader.class);
    private static final int LOTE = 5000;
    private static final long BASE_SERIAL = 30_000_000L;

    private final JdbcTemplate jdbc;
    private final int precintos;
    private final int conEventos;
    private final int eventosPorPrecinto;

    public PerfDataLoader(JdbcTemplate jdbc, @Value("${app.perf.precintos}") int precintos,
            @Value("${app.perf.con-eventos}") int conEventos,
            @Value("${app.perf.eventos-por-precinto}") int eventosPorPrecinto) {
        this.jdbc = jdbc;
        this.precintos = precintos;
        this.conEventos = Math.min(conEventos, precintos);
        this.eventosPorPrecinto = eventosPorPrecinto;
    }

    @Override
    public void run(ApplicationArguments args) {
        long inicio = System.currentTimeMillis();
        Long maxId = jdbc.queryForObject("select coalesce(max(id), 0) from precinto", Long.class);
        long primerId = maxId + 1;
        for (int desde = 0; desde < precintos; desde += LOTE) {
            insertarPrecintos(desde, Math.min(desde + LOTE, precintos));
        }
        long totalEventos = (long) conEventos * eventosPorPrecinto;
        for (int desde = 0; desde < conEventos; desde += LOTE) {
            insertarEventos(primerId, desde, Math.min(desde + LOTE, conEventos));
        }
        log.info("PerfDataLoader listo: {} precintos, {} eventos, {} ms", precintos, totalEventos,
                System.currentTimeMillis() - inicio);
    }

    public static String serial(long indice) {
        String base = String.format("%08d", BASE_SERIAL + indice);
        int suma = base.chars().map(c -> c - '0').sum();
        return "PR" + base + (suma % 10);
    }

    private void insertarPrecintos(int desde, int hasta) {
        jdbc.batchUpdate("insert into precinto (serial, cliente, fecha_asignacion) values (?, ?, ?)",
                new BatchPreparedStatementSetter() {
                    @Override
                    public void setValues(PreparedStatement ps, int i) throws SQLException {
                        ps.setString(1, serial(desde + i));
                        ps.setString(2, "Cliente de carga");
                        ps.setObject(3, LocalDate.of(2026, 10, 1));
                    }

                    @Override
                    public int getBatchSize() {
                        return hasta - desde;
                    }
                });
    }

    private void insertarEventos(long primerId, int desde, int hasta) {
        int porPrecinto = eventosPorPrecinto;
        OffsetDateTime base = OffsetDateTime.of(2026, 10, 2, 8, 0, 0, 0, ZoneOffset.UTC);
        jdbc.batchUpdate("""
                insert into evento_custodia (id_evento, precinto_id, tipo, fecha_hora_evento, llega_en, origen,
                  inspector, placa, contenedor, cedula_conductor, resultado, observacion)
                values (?, ?, ?, ?, ?, 'TAB-001', 'INS-PERF', 'ABC123', 'MSKU4821736', '1094482317', ?, null)
                """, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                int precinto = desde + i / porPrecinto;
                int orden = i % porPrecinto;
                OffsetDateTime hora = base.plusMinutes(precinto % 100_000L).plusHours(orden * 6L);
                ps.setObject(1, UUID.randomUUID());
                ps.setLong(2, primerId + precinto);
                ps.setString(3, orden == 0 ? "INSTALACION" : "VERIFICACION");
                ps.setObject(4, hora);
                ps.setObject(5, hora.plusMinutes(1));
                ps.setString(6, orden == 0 ? null : "INTEGRO");
            }

            @Override
            public int getBatchSize() {
                return (hasta - desde) * porPrecinto;
            }
        });
    }
}
