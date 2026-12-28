package br.org.apae.api.common.dto.appointment.response.appointment;

public record AppointmentCountsResponseDTO(
  long total,
  long active,
  long inactive
) {}
