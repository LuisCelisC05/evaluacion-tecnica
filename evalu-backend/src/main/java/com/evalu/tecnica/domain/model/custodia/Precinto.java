package com.evalu.tecnica.domain.model.custodia;

import com.evalu.tecnica.domain.model.custodia.vob.Serial;
import java.time.LocalDate;

public record Precinto(Long id, Serial serial, String cliente, LocalDate fechaAsignacion) {
}
