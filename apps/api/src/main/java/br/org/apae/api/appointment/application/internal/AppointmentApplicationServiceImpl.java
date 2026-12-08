package br.org.apae.api.appointment.application.internal;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Year;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import br.org.apae.api.common.dto.appointment.request.appointment.UpdateAppointmentDTO;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import br.org.apae.api.appointment.application.interfaces.AppointmentApplicationService;
import br.org.apae.api.appointment.domain.exceptions.AnnualRegistrationNotFound;
import br.org.apae.api.appointment.domain.exceptions.AppointmentAlreadyCancelledException;
import br.org.apae.api.appointment.domain.exceptions.AppointmentConflictException;
import br.org.apae.api.appointment.domain.exceptions.AppointmentInactiveException;
import br.org.apae.api.appointment.domain.exceptions.AppointmentNotFoundException;
import br.org.apae.api.appointment.domain.exceptions.AppointmentStateConflictException;
import br.org.apae.api.appointment.domain.exceptions.ProfessionalUnavailableException;
import br.org.apae.api.appointment.domain.model.Absence;
import br.org.apae.api.appointment.domain.model.Appointment;
import br.org.apae.api.appointment.domain.model.GeneratedAppointment;
import br.org.apae.api.appointment.domain.repository.AbsenceRepository;
import br.org.apae.api.appointment.domain.repository.AppointmentRepository;
import br.org.apae.api.appointment.domain.repository.GeneratedAppointmentRepository;
import br.org.apae.api.appointment.mapper.AppointmentMapper;
import br.org.apae.api.common.dto.address.AddressResponseDTO;
import br.org.apae.api.common.dto.appointment.request.appointment.CreateAppointmentDTO;
import br.org.apae.api.common.dto.appointment.response.appointment.AppointmentCountsResponseDTO;
import br.org.apae.api.common.dto.appointment.response.appointment.AppointmentResponseDTO;
import br.org.apae.api.common.dto.appointment.response.appointment.GeneratedAppointmentResponseDTO;
import br.org.apae.api.common.dto.appointment.response.appointment.TodayAppointmentsResponseDTO;
import br.org.apae.api.common.dto.patient.response.guardian.GuardianResponseDTO;
import br.org.apae.api.common.dto.patient.response.patient.PatientResponseDTO;
import br.org.apae.api.patient.application.mappers.ParentMapper;
import br.org.apae.api.patient.domain.model.AnnualRegistry;
import br.org.apae.api.patient.domain.model.Guardian;
import br.org.apae.api.patient.domain.model.Parent;
import br.org.apae.api.patient.domain.model.Patient;
import br.org.apae.api.patient.domain.repository.AnnualRegistryRepository;
import br.org.apae.api.patient.domain.repository.GuardianRepository;
import br.org.apae.api.patient.domain.repository.ParentRepository;
import br.org.apae.api.patient.domain.repository.PatientRepository;
import br.org.apae.api.professional.domain.exceptions.HealthProfessionalNotFoundException;
import br.org.apae.api.professional.domain.model.HealthProfessional;
import br.org.apae.api.professional.domain.model.enums.Day;
import br.org.apae.api.professional.domain.model.enums.Shift;
import br.org.apae.api.professional.domain.repository.HealthProfessionalRepository;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;

@Service
@Transactional
public class AppointmentApplicationServiceImpl implements AppointmentApplicationService {

    private static final String PATIENT_NOT_FOUND = "Paciente não encontrado para o agendamento ";
    private static final String RESPONSIBLE_NOT_FOUND = "Responsável não encontrado para o paciente ";
    private static final List<Integer> VALID_FREQUENCIES = List.of(7, 14, 30);
    private static final String INVALID_FREQUENCY_MESSAGE =
            "A nova frequência deve ser 7 (semanal), 14 (quinzenal) ou 30 (mensal).";
    private final AppointmentRepository appointmentRepo;
    private final GeneratedAppointmentRepository generatedRepo;
    private final AnnualRegistryRepository registryRepo;
    private final HealthProfessionalRepository professionalRepo;
    private final AbsenceRepository absenceRepo;
    private final PatientRepository patientRepo;
    private final GuardianRepository guardianRepo;
    private final ParentRepository parentRepo;
    private final AppointmentMapper mapper;
    private final ParentMapper parentMapper;
    private final Clock clock;

    public AppointmentApplicationServiceImpl(
            AppointmentRepository appointmentRepo,
            GeneratedAppointmentRepository generatedRepo,
            AnnualRegistryRepository registryRepo,
            HealthProfessionalRepository professionalRepo,
            AbsenceRepository absenceRepo,
            PatientRepository patientRepo,
            GuardianRepository guardianRepo,
            ParentRepository parentRepo,
            AppointmentMapper mapper,
            Clock clock) {
        this.appointmentRepo = appointmentRepo;
        this.generatedRepo = generatedRepo;
        this.registryRepo = registryRepo;
        this.professionalRepo = professionalRepo;
        this.absenceRepo = absenceRepo;
        this.patientRepo = patientRepo;
        this.guardianRepo = guardianRepo;
        this.parentRepo = parentRepo;
        this.mapper = mapper;
        this.parentMapper = new ParentMapper();
        this.clock = clock;
    }

    @Override
    public void create(CreateAppointmentDTO dto) {
        validateFrequency(dto.frequencyDays());
        LocalDate today = LocalDate.now(clock);
        LocalTime now = LocalTime.now(clock);

        if (dto.initialDate().isBefore(today)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A data do agendamento não pode ser no passado.");
        }
        if (dto.initialDate().isEqual(today) && dto.hour().isBefore(now)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "O horário selecionado já passou.");
        }

        patientRepo.findById(dto.patientId())
                .filter(patient -> !patient.isPatient())
                .ifPresent(patient -> {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Esta pessoa está cadastrada apenas como aluno e não pode ser agendada. "
                                    + "Edite o cadastro e marque \"Paciente\" para agendar.");
                });

        AnnualRegistry annualRegistry = this.registryRepo
                .findByPatientIdAndYear(dto.patientId(), Year.now(clock).getValue())
                .orElseThrow(AnnualRegistrationNotFound::new);

        HealthProfessional professional = this.professionalRepo
                .findById(dto.professionalId())
                .orElseThrow(HealthProfessionalNotFoundException::new);

        validateProfessionalAvailability(professional, dto.initialDate(), dto.hour());

        LocalTime exactTime = dto.hour().truncatedTo(ChronoUnit.MINUTES);
        LocalDate start = dto.initialDate();
        LocalDate end = start.plusYears(1);

        List<LocalDateTime> projectedDates = calculateRecurrence(start, dto.frequencyDays(), exactTime, start, end);
        validateNoDuplicateAppointments(dto.patientId(), dto.professionalId(), projectedDates, null);

        boolean isTimeSlotTaken = appointmentRepo.existsByProfessionalIdAndInitialDateAndHourAndIsActiveTrue(
                professional.getId(), dto.initialDate(), exactTime);

        if (isTimeSlotTaken) {
            throw new AppointmentConflictException();
        }

        Appointment appointment = mapper.toEntity(dto, professional, annualRegistry);

        try {
            appointmentRepo.save(appointment);
        } catch (DataIntegrityViolationException ex) {
            throw new AppointmentConflictException();
        }

        generateAppointments(appointment.getId(), start, end);
    }

    @Override
    public Page<AppointmentResponseDTO> findAll(Pageable pageable) {
        return this.appointmentRepo.findAll(pageable).map(appointment -> {
            Patient patient = patientRepo.findByIdIncludingDeleted(appointment.getAnnualRegistration().getPatientId())
                    .orElseThrow(() -> new EntityNotFoundException(
                            PATIENT_NOT_FOUND + appointment.getId()));

            Guardian guardian = guardianRepo
                    .findByPatientId(patient.getId())
                    .orElseThrow(() -> new EntityNotFoundException(
                            RESPONSIBLE_NOT_FOUND + patient.getId()));

            List<Parent> pais = parentRepo.findAllByPatientId(patient.getId());
            AddressResponseDTO adto = new AddressResponseDTO(patient.getAddress());

            PatientResponseDTO pdto = new PatientResponseDTO(
                    patient, adto,
                    new GuardianResponseDTO(guardian, adto),
                    pais.stream().map(parentMapper::toResponseDTO).toList(),
                    null);

            return mapper.toResponse(appointment, pdto);
        });
    }

    @Override
    public Page<AppointmentResponseDTO> findAllByDate(LocalDate date, Pageable pageable) {
        return this.appointmentRepo.findAllByInitialDate(date, pageable).map(appointment -> {
            Patient patient = patientRepo.findByIdIncludingDeleted(appointment.getAnnualRegistration().getPatientId())
                    .orElseThrow(() -> new EntityNotFoundException(
                            PATIENT_NOT_FOUND + appointment.getId()));

            Guardian guardian = guardianRepo
                    .findByPatientId(patient.getId())
                    .orElseThrow(() -> new EntityNotFoundException(
                            RESPONSIBLE_NOT_FOUND + patient.getId()));

            List<Parent> pais = parentRepo.findAllByPatientId(patient.getId());
            AddressResponseDTO adto = new AddressResponseDTO(patient.getAddress());

            PatientResponseDTO pdto = new PatientResponseDTO(
                    patient, adto,
                    new GuardianResponseDTO(guardian, adto),
                    pais.stream().map(parentMapper::toResponseDTO).collect(Collectors.toList()),
                    null);

            return mapper.toResponse(appointment, pdto);
        });
    }

    @Override
    public Page<AppointmentResponseDTO> findAllByDateAndTime(LocalDate date, LocalTime time, Pageable pageable) {
        return this.appointmentRepo.findAllByInitialDateAndHour(date, time, pageable).map(appointment -> {
            Patient patient = patientRepo.findByIdIncludingDeleted(appointment.getAnnualRegistration().getPatientId())
                    .orElseThrow(() -> new EntityNotFoundException(
                            PATIENT_NOT_FOUND + appointment.getId()));

            Guardian guardian = guardianRepo
                    .findByPatientId(patient.getId())
                    .orElseThrow(() -> new EntityNotFoundException(
                            RESPONSIBLE_NOT_FOUND + patient.getId()));

            List<Parent> pais = parentRepo.findAllByPatientId(patient.getId());
            AddressResponseDTO adto = new AddressResponseDTO(patient.getAddress());

            PatientResponseDTO pdto = new PatientResponseDTO(
                    patient, adto,
                    new GuardianResponseDTO(guardian, adto),
                    pais.stream().map(parentMapper::toResponseDTO).collect(Collectors.toList()),
                    null);

            return mapper.toResponse(appointment, pdto);
        });
    }

    @Override
    public Page<AppointmentResponseDTO> findAll(LocalDate date, LocalTime time, Pageable pageable) {
        if (date != null && time == null) {
            return findAllByDate(date, pageable);
        } else if (date != null) {
            return findAllByDateAndTime(date, time, pageable);
        }
        return findAll(pageable);
    }

    @Override
    public AppointmentCountsResponseDTO getCounts() {
        long total = appointmentRepo.count();
        long active = appointmentRepo.countByIsActiveTrue();
        long inactive = appointmentRepo.countByIsActiveFalse();
        return new AppointmentCountsResponseDTO(total, active, inactive);
    }

    @Override
    public AppointmentResponseDTO findById(UUID id) {
        Appointment appointment = appointmentRepo.findById(id)
                .orElseThrow(AppointmentNotFoundException::new);

        Patient patient = patientRepo.findByIdIncludingDeleted(appointment.getAnnualRegistration().getPatientId())
                .orElseThrow(() -> new EntityNotFoundException(
                        PATIENT_NOT_FOUND + appointment.getId()));

        Guardian guardian = guardianRepo
                .findByPatientId(patient.getId())
                .orElseThrow(() -> new EntityNotFoundException(
                        RESPONSIBLE_NOT_FOUND + patient.getId()));

        List<Parent> pais = parentRepo.findAllByPatientId(patient.getId());
        AddressResponseDTO adto = new AddressResponseDTO(patient.getAddress());

        PatientResponseDTO pdto = new PatientResponseDTO(
                patient, adto,
                new GuardianResponseDTO(guardian, adto),
                pais.stream().map(parentMapper::toResponseDTO).collect(Collectors.toList()),
                null);

        return mapper.toResponse(appointment, pdto);
    }

    @Override
    public void delete(UUID id) {
        if (!appointmentRepo.existsById(id)) {
            throw new AppointmentNotFoundException();
        }
        appointmentRepo.deleteById(id);
    }

    public List<GeneratedAppointmentResponseDTO> generateAppointments(
            UUID appointmentId, LocalDate start, LocalDate end) {

        Appointment activeRule = appointmentRepo.findById(appointmentId)
                .orElseThrow(() -> new IllegalStateException("Regra não encontrada"));

        List<LocalDateTime> dates = calculateRecurrence(
                activeRule.getInitialDate(),
                activeRule.getFrequencyDays(),
                activeRule.getHour(),
                start, end);

        LocalDateTime startDt = start.atStartOfDay();
        LocalDateTime endDt = end.atTime(23, 59, 59);

        List<GeneratedAppointment> generated = new ArrayList<>();
        for (LocalDateTime dt : dates) {
            if (dt.isBefore(startDt) || dt.isAfter(endDt)) continue;

            GeneratedAppointment existing = generatedRepo
                    .findByAppointmentIdAndScheduledDateTime(activeRule.getId(), dt)
                    .orElse(null);

            if (existing == null) {
                existing = new GeneratedAppointment(activeRule, dt);
                generatedRepo.save(existing);
            }
            generated.add(existing);
        }

        return generated.stream()
                .map(mapper::toGeneratedResponse)
                .toList();
    }

    @Override
    public Page<TodayAppointmentsResponseDTO> listAppointmentForToday(LocalDate date, Pageable pageable) {
        LocalDate target = (date != null) ? date : LocalDate.now(clock);
        LocalDateTime start = target.atStartOfDay();
        LocalDateTime end = target.atTime(23, 59, 59);

        return this.generatedRepo.listAppointmentsForToday(start, end, pageable).map(appointment -> {
            try {
                Patient patient = patientRepo.findByIdIncludingDeleted(appointment.getPatientId())
                        .orElseThrow(() -> new RuntimeException("Paciente não encontrado"));

                Guardian guardian = guardianRepo.findByPatientId(patient.getId())
                        .orElseThrow(() -> new RuntimeException("Responsável não encontrado"));

                List<Parent> pais = parentRepo.findAllByPatientId(patient.getId());
                AddressResponseDTO adto = new AddressResponseDTO(patient.getAddress());

                boolean hasAbsence = this.absenceRepo.findByGeneratedAppointmentId(appointment.getId()).isPresent();

                PatientResponseDTO pdto = new PatientResponseDTO(
                        patient, adto,
                        new GuardianResponseDTO(guardian, adto),
                        pais.stream().map(parentMapper::toResponseDTO).toList(),
                        null);

                return mapper.toTodayResponseDTO(appointment, pdto, hasAbsence);
            } catch (Exception e) {
                throw new RuntimeException("Erro ao processar mapeamento de agendamento: " + e.getMessage(), e);
            }
        });
    }

    private List<LocalDateTime> calculateRecurrence(
            LocalDate ruleStart, int frequencyDays, LocalTime time,
            LocalDate queryStart, LocalDate queryEnd) {

        List<LocalDateTime> result = new ArrayList<>();
        LocalDate baseDate = ruleStart.isBefore(queryStart) ? queryStart : ruleStart;
        LocalDate date = baseDate;
        int step = 0;

        while (!date.isAfter(queryEnd)) {
            result.add(date.atTime(time));
            step++;
            if (frequencyDays == 30) {
                date = baseDate.plusMonths(step);
            } else {
                date = baseDate.plusDays((long) frequencyDays * step);
            }
        }
        return result;
    }

    private LocalDate findNextOccurrenceOnOrAfter(LocalDate ruleStart, int frequencyDays, LocalDate referenceDate) {
        if (!ruleStart.isBefore(referenceDate)) {
            return ruleStart;
        }
        if (frequencyDays <= 0) {
            return referenceDate;
        }
        if (frequencyDays == 30) {
            int step = 0;
            LocalDate date = ruleStart;
            while (date.isBefore(referenceDate)) {
                step++;
                date = ruleStart.plusMonths(step);
            }
            return date;
        }
        long daysBetween = ChronoUnit.DAYS.between(ruleStart, referenceDate);
        long steps = (daysBetween + frequencyDays - 1) / frequencyDays;
        return ruleStart.plusDays(steps * frequencyDays);
    }

    public AppointmentResponseDTO update(UUID appointmentId, UpdateAppointmentDTO dto) {
        if (dto.frequencyDays() != null) {
            validateFrequency(dto.frequencyDays());
        }

        Appointment current = appointmentRepo.findById(appointmentId)
                .orElseThrow(AppointmentNotFoundException::new);

        if (!current.isActive()) {
            throw new AppointmentInactiveException();
        }

        LocalDate startDate = dto.initialDate() != null ? dto.initialDate() : current.getInitialDate();
        Integer frequencyDays = dto.frequencyDays() != null ? dto.frequencyDays() : current.getFrequencyDays();
        LocalTime appointmentHour = dto.hour() != null ? dto.hour() : current.getHour();

        LocalDate today = LocalDate.now(clock);
        LocalTime now = LocalTime.now(clock);

        boolean dateChanged = dto.initialDate() != null && !dto.initialDate().isEqual(current.getInitialDate());
        boolean timeChanged = dto.hour() != null && !dto.hour().equals(current.getHour());

        if (dateChanged && startDate.isBefore(today)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A nova data do agendamento não pode ser no passado.");
        }

        LocalDate cutoffDate = startDate.isBefore(today)
                ? findNextOccurrenceOnOrAfter(current.getInitialDate(), current.getFrequencyDays(), today)
                : startDate;

        if (cutoffDate.isEqual(today) && appointmentHour.isBefore(now) && (dateChanged || timeChanged)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "O novo horário selecionado já passou.");
        }

        validateProfessionalAvailability(current.getProfessional(), cutoffDate, appointmentHour);

        LocalDate end = cutoffDate.plusYears(1);
        List<LocalDateTime> projectedDates = calculateRecurrence(cutoffDate, frequencyDays, appointmentHour, cutoffDate, end);
        validateNoDuplicateAppointments(current.getAnnualRegistration().getPatientId(),
                current.getProfessional().getId(), projectedDates, current.getId());

        LocalDate previousEndDate = cutoffDate.minusDays(1);
        if (previousEndDate.isBefore(current.getInitialDate())) {
            previousEndDate = current.getInitialDate();
        }

        current.setActive(false);
        current.setEndDate(previousEndDate);
        appointmentRepo.save(current);

        generatedRepo.deleteFutureByAppointmentId(current.getId(), cutoffDate.atStartOfDay());

        Appointment newRule = new Appointment(
                current.getProfessional(),
                current.getAnnualRegistration(),
                frequencyDays,
                appointmentHour,
                cutoffDate,
                null);
        newRule = appointmentRepo.save(newRule);

        current.setReplacedBy(newRule);
        newRule.setUpdatedFrom(current);
        appointmentRepo.save(current);
        appointmentRepo.save(newRule);

        generateAppointments(newRule.getId(), cutoffDate, end);

        Patient patient = patientRepo.findByIdIncludingDeleted(newRule.getAnnualRegistration().getPatientId()).orElseThrow();
        Guardian guardian = guardianRepo.findByPatientId(patient.getId()).orElseThrow();
        List<Parent> parents = parentRepo.findAllByPatientId(patient.getId());
        AddressResponseDTO addressDTO = new AddressResponseDTO(patient.getAddress());

        PatientResponseDTO patientDTO = new PatientResponseDTO(
                patient, addressDTO,
                new GuardianResponseDTO(guardian, addressDTO),
                parents.stream().map(parentMapper::toResponseDTO).toList(),
                null);

        return mapper.toResponse(newRule, patientDTO);
    }

   public GeneratedAppointmentResponseDTO reschedule(UUID generatedId, LocalDateTime newDateTime) {
    GeneratedAppointment appt = generatedRepo.findById(generatedId)
            .orElseThrow(AppointmentNotFoundException::new);

    if (Boolean.TRUE.equals(appt.getCancelled())) {
        throw new AppointmentStateConflictException("Atendimentos cancelados não podem ser remarcados.");
    }
    if (newDateTime.isBefore(LocalDateTime.now(clock))) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "A nova data do agendamento não pode ser no passado.");
    }

    validateProfessionalAvailability(appt.getAppointment().getProfessional(),
            newDateTime.toLocalDate(), newDateTime.toLocalTime());

    if (generatedRepo.existsConflictForProfessionalAtDateTime(
            appt.getAppointment().getProfessional().getId(), newDateTime, generatedId)) {
        throw new AppointmentConflictException();
    }

    appt.setOverriddenDateTime(newDateTime);
    return mapper.toGeneratedResponse(generatedRepo.save(appt));
}
  

    public GeneratedAppointmentResponseDTO markAsPerformed(UUID generatedId) {
        GeneratedAppointment appt = generatedRepo.findById(generatedId)
                .orElseThrow(AppointmentNotFoundException::new);

        if (Boolean.TRUE.equals(appt.getCancelled())) {
            throw new AppointmentStateConflictException(
                    "Atendimentos cancelados não podem ser marcados como realizados.");
    }

    appt.setPerformed(true);
    return mapper.toGeneratedResponse(generatedRepo.save(appt));
}

    public GeneratedAppointmentResponseDTO cancel(UUID generatedId, String reason) {
        GeneratedAppointment appt = generatedRepo.findById(generatedId)
                .orElseThrow(AppointmentNotFoundException::new);
        if (Boolean.TRUE.equals(appt.getCancelled())) throw new AppointmentAlreadyCancelledException();
        if (Boolean.TRUE.equals(appt.getPerformed())) {
            throw new AppointmentStateConflictException("Atendimentos realizados não podem ser cancelados.");
        }
        appt.setCancelled(true);
        appt.setCancellationReason(reason);
        return mapper.toGeneratedResponse(generatedRepo.save(appt));
    }

    public Page<GeneratedAppointmentResponseDTO> listByPatient(
            UUID patientId, LocalDate start, LocalDate end, Pageable pageable) {
        LocalDateTime s = start.atStartOfDay();
        LocalDateTime e = end.atTime(23, 59, 59);
        return generatedRepo.findByPatientIdAndScheduledDateTimeBetween(patientId, s, e, pageable)
                .map(mapper::toGeneratedResponse);
    }

    @Override
    public TodayAppointmentsResponseDTO findGeneratedAppointmentById(UUID id) {
        GeneratedAppointment appointment = generatedRepo.findById(id)
                .orElseThrow(AppointmentNotFoundException::new);

        Patient patient = patientRepo.findByIdIncludingDeleted(appointment.getPatientId())
                .orElseThrow(() -> new EntityNotFoundException(
                        PATIENT_NOT_FOUND + appointment.getId()));

        Guardian guardian = guardianRepo.findByPatientId(patient.getId())
                .orElseThrow(() -> new EntityNotFoundException(
                        RESPONSIBLE_NOT_FOUND + patient.getId()));

        List<Parent> pais = parentRepo.findAllByPatientId(patient.getId());
        AddressResponseDTO adto = new AddressResponseDTO(patient.getAddress());

        Optional<Absence> absence = this.absenceRepo.findByGeneratedAppointmentId(id);
        Boolean hasAbsence = absence.isPresent();

        PatientResponseDTO pdto = new PatientResponseDTO(
                patient, adto,
                new GuardianResponseDTO(guardian, adto),
                pais.stream().map(parentMapper::toResponseDTO).toList(),
                null);

        return mapper.toTodayResponseDTO(appointment, pdto, hasAbsence);
    }

    private void validateProfessionalAvailability(HealthProfessional professional, LocalDate date, LocalTime time) {
        DayOfWeek dayOfWeek = date.getDayOfWeek();

        if (dayOfWeek == DayOfWeek.SATURDAY || dayOfWeek == DayOfWeek.SUNDAY) {
            throw new ProfessionalUnavailableException();
        }

        Day requestedDay = switch (dayOfWeek) {
            case MONDAY    -> Day.SEGUNDA;
            case TUESDAY   -> Day.TERCA;
            case WEDNESDAY -> Day.QUARTA;
            case THURSDAY  -> Day.QUINTA;
            case FRIDAY    -> Day.SEXTA;
            default        -> throw new ProfessionalUnavailableException();
        };

        Shift requestedShift = time.getHour() < 12 ? Shift.MANHA : Shift.TARDE;

        boolean isAvailable = professional.getAvailabilities().stream()
                .anyMatch(a -> a.getDay().equals(requestedDay) && a.getShift().equals(requestedShift));

        if (!isAvailable) {
            throw new ProfessionalUnavailableException();
        }
    }

    private void validateFrequency(Integer frequencyDays) {
        if (frequencyDays != null && !VALID_FREQUENCIES.contains(frequencyDays)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, INVALID_FREQUENCY_MESSAGE);
        }
    }

    private void validateNoDuplicateAppointments(UUID patientId, UUID professionalId,
            List<LocalDateTime> generatedDates, UUID excludeAppointmentId) {
        for (LocalDateTime dt : generatedDates) {
            boolean conflict = generatedRepo.existsConflictForPatientAndProfessional(
                    patientId, professionalId, dt.toLocalDate(), excludeAppointmentId);
            if (conflict) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Este paciente já está agendado para este dia com este profissional.");
            }
        }
    }

    @Override
    public List<GeneratedAppointmentResponseDTO> listGeneratedByProfessional(UUID professionalId) {
        return generatedRepo.findByAppointmentProfessionalId(professionalId)
                .stream()
                .map(mapper::toGeneratedResponse)
                .toList();
    }

    @Override
    @Transactional
    public void deactivateAndRemoveFutureAppointments(UUID patientId) {
        appointmentRepo.deactivateAllByPatientId(patientId, LocalDate.now(clock));
        generatedRepo.deleteFutureByPatientId(patientId, LocalDateTime.now(clock));
    }

    @Override
    public boolean hasActiveAppointments(UUID patientId) {
        return appointmentRepo.existsActiveByPatientId(patientId);
    }
}
