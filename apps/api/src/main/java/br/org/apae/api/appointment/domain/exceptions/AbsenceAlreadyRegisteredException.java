package br.org.apae.api.appointment.domain.exceptions;

import java.util.UUID;

public class AbsenceAlreadyRegisteredException extends RuntimeException {
    private static final String MESSAGE = "Já existe uma falta registrada para o agendamento gerado de ID: ";

    public AbsenceAlreadyRegisteredException(UUID generatedAppointmentId) {
        super(MESSAGE + generatedAppointmentId);
    }
}
