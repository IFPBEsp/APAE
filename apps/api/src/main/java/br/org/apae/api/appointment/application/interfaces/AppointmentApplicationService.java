package br.org.apae.api.appointment.application.interfaces;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import br.org.apae.api.common.dto.appointment.request.appointment.CreateAppointmentDTO;
import br.org.apae.api.common.dto.appointment.request.appointment.UpdateAppointmentDTO;
import br.org.apae.api.common.dto.appointment.response.appointment.AppointmentCountsResponseDTO;
import br.org.apae.api.common.dto.appointment.response.appointment.AppointmentResponseDTO;
import br.org.apae.api.common.dto.appointment.response.appointment.GeneratedAppointmentResponseDTO;
import br.org.apae.api.common.dto.appointment.response.appointment.TodayAppointmentsResponseDTO;

public interface AppointmentApplicationService {
  void create(CreateAppointmentDTO dto);

  Page<AppointmentResponseDTO> findAll(Pageable pageable);

  Page<AppointmentResponseDTO> findAll(LocalDate date, LocalTime time, Pageable pageable);

  Page<AppointmentResponseDTO> findAllByDate(LocalDate date, Pageable pageable);

  Page<AppointmentResponseDTO> findAllByDateAndTime(LocalDate date, LocalTime time, Pageable pageable);

  AppointmentCountsResponseDTO getCounts();

  AppointmentResponseDTO findById(UUID id);

  AppointmentResponseDTO update(UUID appointmentId, UpdateAppointmentDTO dto);

  void delete(UUID id);

  GeneratedAppointmentResponseDTO reschedule(UUID generatedId, LocalDateTime newDateTime);

  GeneratedAppointmentResponseDTO markAsPerformed(UUID generatedId);

  GeneratedAppointmentResponseDTO cancel(UUID generatedId, String reason);

  Page<GeneratedAppointmentResponseDTO> listByPatient(
          UUID patientId, LocalDate start, LocalDate end, Pageable pageable);

  List<GeneratedAppointmentResponseDTO> generateAppointments(
          UUID appointmentId, LocalDate start, LocalDate end);

  Page<TodayAppointmentsResponseDTO> listAppointmentForToday(LocalDate date, Pageable pageable);

  TodayAppointmentsResponseDTO findGeneratedAppointmentById(UUID id);

  List<GeneratedAppointmentResponseDTO> listGeneratedByProfessional(UUID professionalId);

  void deactivateAndRemoveFutureAppointments(UUID patientId);

  boolean hasActiveAppointments(UUID patientId);
}
