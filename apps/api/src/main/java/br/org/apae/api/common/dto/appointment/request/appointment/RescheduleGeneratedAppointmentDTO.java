package br.org.apae.api.common.dto.appointment.request.appointment;

import java.time.LocalDateTime;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotNull;

public record RescheduleGeneratedAppointmentDTO(
        @NotNull(message = "A nova data e hora são obrigatórias")
        @FutureOrPresent(message = "A nova data do agendamento não pode ser no passado")
        LocalDateTime newDateTime
) {}
