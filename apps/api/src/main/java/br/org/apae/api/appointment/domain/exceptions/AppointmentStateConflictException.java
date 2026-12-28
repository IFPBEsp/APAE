package br.org.apae.api.appointment.domain.exceptions;

public class AppointmentStateConflictException extends RuntimeException {
    public AppointmentStateConflictException(String message) {
        super(message);
    }
}
