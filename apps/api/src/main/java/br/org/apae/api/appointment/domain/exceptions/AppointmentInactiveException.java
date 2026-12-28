package br.org.apae.api.appointment.domain.exceptions;

public class AppointmentInactiveException extends RuntimeException {
  private static final String MESSAGE = "Apenas agendamentos ativos podem ser editados.";

  public AppointmentInactiveException() {
    super(MESSAGE);
  }
}
