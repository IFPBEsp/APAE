package br.org.apae.api.appointment.application.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import br.org.apae.api.address.domain.model.Address;
import br.org.apae.api.appointment.domain.exceptions.AnnualRegistrationNotFound;
import br.org.apae.api.appointment.domain.exceptions.AppointmentAlreadyCancelledException;
import br.org.apae.api.appointment.domain.exceptions.AppointmentConflictException;
import br.org.apae.api.appointment.domain.exceptions.AppointmentStateConflictException;
import br.org.apae.api.appointment.domain.exceptions.AppointmentInactiveException;
import br.org.apae.api.appointment.domain.exceptions.AppointmentNotFoundException;
import br.org.apae.api.appointment.domain.exceptions.ProfessionalUnavailableException;
import br.org.apae.api.appointment.domain.model.Absence;
import br.org.apae.api.appointment.domain.model.Appointment;
import br.org.apae.api.appointment.domain.model.GeneratedAppointment;
import br.org.apae.api.appointment.domain.repository.AbsenceRepository;
import br.org.apae.api.appointment.domain.repository.AppointmentRepository;
import br.org.apae.api.appointment.domain.repository.GeneratedAppointmentRepository;
import br.org.apae.api.appointment.mapper.AppointmentMapper;
import br.org.apae.api.auth.domain.model.User;
import br.org.apae.api.auth.domain.model.UserRole;
import br.org.apae.api.common.dto.appointment.request.appointment.CreateAppointmentDTO;
import br.org.apae.api.common.dto.appointment.request.appointment.UpdateAppointmentDTO;
import br.org.apae.api.common.dto.appointment.response.appointment.AppointmentCountsResponseDTO;
import br.org.apae.api.common.dto.appointment.response.appointment.AppointmentResponseDTO;
import br.org.apae.api.common.dto.appointment.response.appointment.GeneratedAppointmentResponseDTO;
import br.org.apae.api.common.dto.appointment.response.appointment.TodayAppointmentsResponseDTO;
import br.org.apae.api.patient.domain.model.AnnualRegistry;
import br.org.apae.api.patient.domain.model.Disorder;
import br.org.apae.api.patient.domain.model.Guardian;
import br.org.apae.api.patient.domain.model.Patient;
import br.org.apae.api.patient.domain.model.patient.BirthRecord;
import br.org.apae.api.patient.domain.model.patient.Identification;
import br.org.apae.api.patient.domain.model.patient.PersonalInfo;
import br.org.apae.api.patient.domain.repository.AnnualRegistryRepository;
import br.org.apae.api.patient.domain.repository.GuardianRepository;
import br.org.apae.api.patient.domain.repository.ParentRepository;
import br.org.apae.api.patient.domain.repository.PatientRepository;
import br.org.apae.api.professional.domain.exceptions.HealthProfessionalNotFoundException;
import br.org.apae.api.professional.domain.model.Availability;
import br.org.apae.api.professional.domain.model.HealthProfessional;
import br.org.apae.api.professional.domain.model.enums.Day;
import br.org.apae.api.professional.domain.model.enums.Shift;
import br.org.apae.api.professional.domain.repository.HealthProfessionalRepository;
import br.org.apae.api.servicearea.domain.model.ServiceArea;

@ExtendWith(MockitoExtension.class)
@Tag("appointment")
@Tag("unit")
@DisplayName("AppointmentApplicationServiceImpl - Regras do serviço de agendamentos")
class AppointmentApplicationServiceImplTest {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    // Segunda-feira, 02/03/2026 às 09:00 (America/Sao_Paulo = UTC-3 -> 12:00:00Z)
    private static final Instant FIXED_INSTANT = Instant.parse("2026-03-02T12:00:00Z");
    private static final LocalDate FIXED_TODAY = LocalDate.of(2026, 3, 2);
    private static final LocalDateTime FIXED_NOW = LocalDateTime.of(2026, 3, 2, 9, 0);

    private static final UUID APPOINTMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID NEW_APPOINTMENT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID GENERATED_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID PATIENT_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final UUID PROFESSIONAL_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");
    private static final UUID REGISTRY_ID = UUID.fromString("66666666-6666-6666-6666-666666666666");

    @Mock
    private AppointmentRepository appointmentRepo;

    @Mock
    private GeneratedAppointmentRepository generatedRepo;

    @Mock
    private AnnualRegistryRepository registryRepo;

    @Mock
    private HealthProfessionalRepository professionalRepo;

    @Mock
    private AbsenceRepository absenceRepo;

    @Mock
    private PatientRepository patientRepo;

    @Mock
    private GuardianRepository guardianRepo;

    @Mock
    private ParentRepository parentRepo;

    private AppointmentMapper mapper;
    private AppointmentApplicationServiceImpl service;

    @BeforeEach
    void setUp() {
        mapper = new AppointmentMapper();
        service = serviceWithClock(Clock.fixed(FIXED_INSTANT, ZONE));
    }

    private AppointmentApplicationServiceImpl serviceWithClock(Clock clock) {
        return new AppointmentApplicationServiceImpl(
                appointmentRepo,
                generatedRepo,
                registryRepo,
                professionalRepo,
                absenceRepo,
                patientRepo,
                guardianRepo,
                parentRepo,
                mapper,
                clock
        );
    }

    private HealthProfessional createProfessionalWithAllWeekdays() {
        User user = new User("prof@apae.org.br", "senha", "123.456.789-09", "Profissional Teste", UserRole.ATENDIMENTO);
        HealthProfessional professional = new HealthProfessional(
                PROFESSIONAL_ID,
                user,
                new ServiceArea(1, "Fisioterapia"),
                "CREFITO-123"
        );
        for (Day day : Day.values()) {
            professional.addAvailability(new Availability(day, Shift.MANHA, professional));
            professional.addAvailability(new Availability(day, Shift.TARDE, professional));
        }
        return professional;
    }

    private AnnualRegistry createAnnualRegistry(int year) {
        return new AnnualRegistry(
                REGISTRY_ID,
                "true",
                "Nenhuma",
                "Nenhum",
                new BigDecimal("1500.00"),
                year,
                PATIENT_ID,
                Set.of(new Disorder(UUID.randomUUID(), "TEA")),
                Set.of(new ServiceArea(1, "Fisioterapia"))
        );
    }

    private Appointment createAppointmentRule(LocalDate initialDate, int frequencyDays, LocalTime hour) {
        Appointment rule = new Appointment(
                createProfessionalWithAllWeekdays(),
                createAnnualRegistry(initialDate.getYear()),
                frequencyDays,
                hour,
                initialDate,
                null
        );
        ReflectionTestUtils.setField(rule, "id", APPOINTMENT_ID);
        return rule;
    }

    private Patient createPatient() {
        Address address = new Address("Esperança", "58135-000", "PB", "Centro", "Rua A", "10", "Casa");
        return new Patient(
                PATIENT_ID,
                new PersonalInfo("João da Silva", "Esperança", LocalDate.of(2015, 5, 10), "83999999999", "Nenhuma", true),
                new BirthRecord("123456", "Cartório", "10", "A", LocalDate.of(2020, 1, 1)),
                new Identification("1234567", "529.982.247-25", "123456789012345", "12345678901", LocalDate.of(2018, 1, 1), "SSP/PB"),
                address,
                Set.of()
        );
    }

    private Guardian createGuardian() {
        Address address = new Address("Esperança", "58135-000", "PB", "Centro", "Rua A", "10", "Casa");
        return new Guardian(UUID.randomUUID(), "Maria da Silva", "83999999999", "Mãe", address, PATIENT_ID);
    }

    @Nested
    @DisplayName("create e calculateRecurrence (7, 14 e 30 dias)")
    class CreateTests {

        @Test
        @DisplayName("Deve criar agendamento semanal (7 dias) exigindo registro anual do ano corrente e gerando atendimentos de 1 ano")
        void shouldCreateWeeklyAppointmentAndGenerateOneYearOfOccurrences() {
            LocalDate initialDate = FIXED_TODAY; // 2026-03-02 (Segunda)
            LocalTime hour = LocalTime.of(10, 0);
            CreateAppointmentDTO dto = new CreateAppointmentDTO(PROFESSIONAL_ID, PATIENT_ID, 7, initialDate, hour);

            AnnualRegistry registry = createAnnualRegistry(2026);
            HealthProfessional professional = createProfessionalWithAllWeekdays();
            Appointment savedRule = createAppointmentRule(initialDate, 7, hour);

            when(registryRepo.findByPatientIdAndYear(PATIENT_ID, 2026)).thenReturn(Optional.of(registry));
            when(professionalRepo.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(professional));
            when(generatedRepo.existsConflictForPatientAndProfessional(eq(PATIENT_ID), eq(PROFESSIONAL_ID), any(LocalDate.class), eq(null)))
                    .thenReturn(false);
            when(appointmentRepo.existsByProfessionalIdAndInitialDateAndHourAndIsActiveTrue(PROFESSIONAL_ID, initialDate, hour))
                    .thenReturn(false);
            when(appointmentRepo.save(any(Appointment.class))).thenAnswer(inv -> {
                Appointment a = inv.getArgument(0);
                ReflectionTestUtils.setField(a, "id", APPOINTMENT_ID);
                return a;
            });
            when(appointmentRepo.findById(APPOINTMENT_ID)).thenReturn(Optional.of(savedRule));
            when(generatedRepo.findByAppointmentIdAndScheduledDateTime(eq(APPOINTMENT_ID), any(LocalDateTime.class)))
                    .thenReturn(Optional.empty());

            service.create(dto);

            verify(registryRepo).findByPatientIdAndYear(PATIENT_ID, 2026);
            verify(appointmentRepo).save(any(Appointment.class));

            ArgumentCaptor<GeneratedAppointment> captor = ArgumentCaptor.forClass(GeneratedAppointment.class);
            verify(generatedRepo, times(53)).save(captor.capture());

            List<GeneratedAppointment> savedGenerated = captor.getAllValues();
            assertEquals(LocalDateTime.of(2026, 3, 2, 10, 0), savedGenerated.get(0).getScheduledDateTime());
            assertEquals(LocalDateTime.of(2026, 3, 9, 10, 0), savedGenerated.get(1).getScheduledDateTime());
            assertEquals(LocalDateTime.of(2026, 3, 16, 10, 0), savedGenerated.get(2).getScheduledDateTime());
            assertEquals(LocalDateTime.of(2027, 3, 1, 10, 0), savedGenerated.get(52).getScheduledDateTime());
        }

        @Test
        @DisplayName("Deve criar agendamento quinzenal (14 dias) gerando ocorrências a cada 14 dias durante 1 ano")
        void shouldCreateBiweeklyAppointmentWith14DaysRecurrence() {
            LocalDate initialDate = FIXED_TODAY; // 2026-03-02
            LocalTime hour = LocalTime.of(14, 0);
            CreateAppointmentDTO dto = new CreateAppointmentDTO(PROFESSIONAL_ID, PATIENT_ID, 14, initialDate, hour);

            AnnualRegistry registry = createAnnualRegistry(2026);
            HealthProfessional professional = createProfessionalWithAllWeekdays();
            Appointment savedRule = createAppointmentRule(initialDate, 14, hour);

            when(registryRepo.findByPatientIdAndYear(PATIENT_ID, 2026)).thenReturn(Optional.of(registry));
            when(professionalRepo.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(professional));
            when(generatedRepo.existsConflictForPatientAndProfessional(eq(PATIENT_ID), eq(PROFESSIONAL_ID), any(LocalDate.class), eq(null)))
                    .thenReturn(false);
            when(appointmentRepo.existsByProfessionalIdAndInitialDateAndHourAndIsActiveTrue(PROFESSIONAL_ID, initialDate, hour))
                    .thenReturn(false);
            when(appointmentRepo.save(any(Appointment.class))).thenAnswer(inv -> {
                Appointment a = inv.getArgument(0);
                ReflectionTestUtils.setField(a, "id", APPOINTMENT_ID);
                return a;
            });
            when(appointmentRepo.findById(APPOINTMENT_ID)).thenReturn(Optional.of(savedRule));
            when(generatedRepo.findByAppointmentIdAndScheduledDateTime(eq(APPOINTMENT_ID), any(LocalDateTime.class)))
                    .thenReturn(Optional.empty());

            service.create(dto);

            ArgumentCaptor<GeneratedAppointment> captor = ArgumentCaptor.forClass(GeneratedAppointment.class);
            verify(generatedRepo, times(27)).save(captor.capture());

            List<GeneratedAppointment> savedGenerated = captor.getAllValues();
            assertEquals(LocalDateTime.of(2026, 3, 2, 14, 0), savedGenerated.get(0).getScheduledDateTime());
            assertEquals(LocalDateTime.of(2026, 3, 16, 14, 0), savedGenerated.get(1).getScheduledDateTime());
            assertEquals(LocalDateTime.of(2026, 3, 30, 14, 0), savedGenerated.get(2).getScheduledDateTime());
        }

        @Test
        @DisplayName("Agendamento mensal (30 dias) iniciado em 31/01 gera atendimentos em 28/02 e 31/03 (ano não bissexto) e 29/02 e 31/03 (ano bissexto)")
        void shouldGenerateMonthlyAppointmentsFromJan31ToFeb28Or29AndMar31() {
            // 1) Ano não bissexto: 31/01/2025 (Sexta-feira) -> 28/02/2025 e 31/03/2025
            AppointmentApplicationServiceImpl service2025 = serviceWithClock(
                    Clock.fixed(Instant.parse("2025-01-31T12:00:00Z"), ZONE));
            LocalDate start2025 = LocalDate.of(2025, 1, 31);
            LocalTime hour = LocalTime.of(10, 0);
            CreateAppointmentDTO dto2025 = new CreateAppointmentDTO(PROFESSIONAL_ID, PATIENT_ID, 30, start2025, hour);
            Appointment rule2025 = createAppointmentRule(start2025, 30, hour);

            when(registryRepo.findByPatientIdAndYear(PATIENT_ID, 2025)).thenReturn(Optional.of(createAnnualRegistry(2025)));
            when(professionalRepo.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(createProfessionalWithAllWeekdays()));
            when(generatedRepo.existsConflictForPatientAndProfessional(eq(PATIENT_ID), eq(PROFESSIONAL_ID), any(LocalDate.class), eq(null)))
                    .thenReturn(false);
            when(appointmentRepo.existsByProfessionalIdAndInitialDateAndHourAndIsActiveTrue(PROFESSIONAL_ID, start2025, hour))
                    .thenReturn(false);
            when(appointmentRepo.save(any(Appointment.class))).thenAnswer(inv -> {
                Appointment a = inv.getArgument(0);
                ReflectionTestUtils.setField(a, "id", APPOINTMENT_ID);
                return a;
            });
            when(appointmentRepo.findById(APPOINTMENT_ID)).thenReturn(Optional.of(rule2025));
            when(generatedRepo.findByAppointmentIdAndScheduledDateTime(eq(APPOINTMENT_ID), any(LocalDateTime.class)))
                    .thenReturn(Optional.empty());

            service2025.create(dto2025);

            ArgumentCaptor<GeneratedAppointment> captor2025 = ArgumentCaptor.forClass(GeneratedAppointment.class);
            verify(generatedRepo, times(13)).save(captor2025.capture());
            List<GeneratedAppointment> generated2025 = captor2025.getAllValues();

            assertEquals(LocalDateTime.of(2025, 1, 31, 10, 0), generated2025.get(0).getScheduledDateTime());
            assertEquals(LocalDateTime.of(2025, 2, 28, 10, 0), generated2025.get(1).getScheduledDateTime());
            assertEquals(LocalDateTime.of(2025, 3, 31, 10, 0), generated2025.get(2).getScheduledDateTime());
            assertEquals(LocalDateTime.of(2025, 4, 30, 10, 0), generated2025.get(3).getScheduledDateTime());
            assertEquals(LocalDateTime.of(2025, 5, 31, 10, 0), generated2025.get(4).getScheduledDateTime());

            // 2) Ano bissexto: 31/01/2028 (Segunda-feira) -> 29/02/2028 e 31/03/2028
            UUID leapRuleId = UUID.randomUUID();
            Appointment rule2028 = createAppointmentRule(LocalDate.of(2028, 1, 31), 30, hour);
            ReflectionTestUtils.setField(rule2028, "id", leapRuleId);
            when(appointmentRepo.findById(leapRuleId)).thenReturn(Optional.of(rule2028));
            when(generatedRepo.findByAppointmentIdAndScheduledDateTime(eq(leapRuleId), any(LocalDateTime.class)))
                    .thenReturn(Optional.empty());

            List<GeneratedAppointmentResponseDTO> generated2028 = service.generateAppointments(
                    leapRuleId,
                    LocalDate.of(2028, 1, 31),
                    LocalDate.of(2028, 3, 31)
            );

            assertEquals(3, generated2028.size());
            assertEquals(LocalDateTime.of(2028, 1, 31, 10, 0), generated2028.get(0).scheduledDateTime());
            assertEquals(LocalDateTime.of(2028, 2, 29, 10, 0), generated2028.get(1).scheduledDateTime());
            assertEquals(LocalDateTime.of(2028, 3, 31, 10, 0), generated2028.get(2).scheduledDateTime());
        }

        @Test
        @DisplayName("Deve recusar criação quando a data inicial estiver no passado")
        void shouldThrowBadRequestWhenInitialDateIsInThePast() {
            CreateAppointmentDTO dto = new CreateAppointmentDTO(
                    PROFESSIONAL_ID,
                    PATIENT_ID,
                    7,
                    FIXED_TODAY.minusDays(1),
                    LocalTime.of(10, 0)
            );

            ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.create(dto));

            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
            assertEquals("A data do agendamento não pode ser no passado.", ex.getReason());
            verify(appointmentRepo, never()).save(any());
        }

        @Test
        @DisplayName("Deve recusar frequência fora de 7, 14 e 30 dias na criação")
        void shouldRejectUnsupportedFrequencyOnCreate() {
            CreateAppointmentDTO dto = new CreateAppointmentDTO(
                    PROFESSIONAL_ID, PATIENT_ID, 3, FIXED_TODAY.plusDays(1), LocalTime.of(10, 0));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.create(dto));

            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
            assertEquals("A nova frequência deve ser 7 (semanal), 14 (quinzenal) ou 30 (mensal).", ex.getReason());
            verify(appointmentRepo, never()).save(any());
        }

        @Test
        @DisplayName("Deve recusar criação quando a data for hoje e o horário já tiver passado")
        void shouldThrowBadRequestWhenInitialDateIsTodayAndHourIsInThePast() {
            CreateAppointmentDTO dto = new CreateAppointmentDTO(
                    PROFESSIONAL_ID,
                    PATIENT_ID,
                    7,
                    FIXED_TODAY,
                    LocalTime.of(8, 30) // FIXED_NOW é 09:00
            );

            ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.create(dto));

            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
            assertEquals("O horário selecionado já passou.", ex.getReason());
            verify(appointmentRepo, never()).save(any());
        }

        @Test
        @DisplayName("Deve recusar criação quando a pessoa for apenas aluno")
        void shouldThrowBadRequestWhenPersonIsStudentOnly() {
            CreateAppointmentDTO dto = new CreateAppointmentDTO(
                    PROFESSIONAL_ID,
                    PATIENT_ID,
                    7,
                    FIXED_TODAY,
                    LocalTime.of(10, 0)
            );
            Address address = new Address("Esperança", "58135-000", "PB", "Centro", "Rua A", "10", "Casa");
            Patient studentOnly = new Patient(
                    PATIENT_ID,
                    new PersonalInfo("Aluno", "Esperança", LocalDate.of(2015, 5, 10), null, null, true, false),
                    new BirthRecord("123456", "Cartório", "10", "A", LocalDate.of(2020, 1, 1)),
                    new Identification(null, "529.982.247-25", "123456789012345", null, null, null),
                    address,
                    Set.of()
            );
            when(patientRepo.findById(PATIENT_ID)).thenReturn(Optional.of(studentOnly));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.create(dto));

            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
            verify(registryRepo, never()).findByPatientIdAndYear(any(), anyInt());
            verify(appointmentRepo, never()).save(any());
        }

        @Test
        @DisplayName("Deve lançar AnnualRegistrationNotFound quando paciente não possuir registro anual no ano corrente")
        void shouldThrowWhenAnnualRegistrationForCurrentYearIsNotFound() {
            CreateAppointmentDTO dto = new CreateAppointmentDTO(
                    PROFESSIONAL_ID,
                    PATIENT_ID,
                    7,
                    FIXED_TODAY,
                    LocalTime.of(10, 0)
            );
            when(registryRepo.findByPatientIdAndYear(PATIENT_ID, 2026)).thenReturn(Optional.empty());

            assertThrows(AnnualRegistrationNotFound.class, () -> service.create(dto));
            verify(appointmentRepo, never()).save(any());
        }

        @Test
        @DisplayName("Deve lançar HealthProfessionalNotFoundException quando profissional não existir")
        void shouldThrowWhenProfessionalIsNotFound() {
            CreateAppointmentDTO dto = new CreateAppointmentDTO(
                    PROFESSIONAL_ID,
                    PATIENT_ID,
                    7,
                    FIXED_TODAY,
                    LocalTime.of(10, 0)
            );
            when(registryRepo.findByPatientIdAndYear(PATIENT_ID, 2026)).thenReturn(Optional.of(createAnnualRegistry(2026)));
            when(professionalRepo.findById(PROFESSIONAL_ID)).thenReturn(Optional.empty());

            assertThrows(HealthProfessionalNotFoundException.class, () -> service.create(dto));
            verify(appointmentRepo, never()).save(any());
        }

        @Test
        @DisplayName("Deve lançar ProfessionalUnavailableException quando profissional não tiver disponibilidade ou for fim de semana")
        void shouldThrowWhenProfessionalIsUnavailableOnDayOrShift() {
            // Sábado: 07/03/2026
            CreateAppointmentDTO weekendDto = new CreateAppointmentDTO(
                    PROFESSIONAL_ID,
                    PATIENT_ID,
                    7,
                    LocalDate.of(2026, 3, 7),
                    LocalTime.of(10, 0)
            );
            when(registryRepo.findByPatientIdAndYear(PATIENT_ID, 2026)).thenReturn(Optional.of(createAnnualRegistry(2026)));
            when(professionalRepo.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(createProfessionalWithAllWeekdays()));

            assertThrows(ProfessionalUnavailableException.class, () -> service.create(weekendDto));
        }

        @Test
        @DisplayName("Deve lançar AppointmentConflictException quando horário já estiver ocupado ou ocorrer violação de integridade")
        void shouldThrowAppointmentConflictWhenTimeSlotIsTakenOrDataIntegrityFails() {
            LocalTime hour = LocalTime.of(10, 0);
            CreateAppointmentDTO dto = new CreateAppointmentDTO(PROFESSIONAL_ID, PATIENT_ID, 7, FIXED_TODAY, hour);

            when(registryRepo.findByPatientIdAndYear(PATIENT_ID, 2026)).thenReturn(Optional.of(createAnnualRegistry(2026)));
            when(professionalRepo.findById(PROFESSIONAL_ID)).thenReturn(Optional.of(createProfessionalWithAllWeekdays()));
            when(generatedRepo.existsConflictForPatientAndProfessional(eq(PATIENT_ID), eq(PROFESSIONAL_ID), any(LocalDate.class), eq(null)))
                    .thenReturn(false);
            when(appointmentRepo.existsByProfessionalIdAndInitialDateAndHourAndIsActiveTrue(PROFESSIONAL_ID, FIXED_TODAY, hour))
                    .thenReturn(true);

            assertThrows(AppointmentConflictException.class, () -> service.create(dto));

            when(appointmentRepo.existsByProfessionalIdAndInitialDateAndHourAndIsActiveTrue(PROFESSIONAL_ID, FIXED_TODAY, hour))
                    .thenReturn(false);
            when(appointmentRepo.save(any(Appointment.class))).thenThrow(new DataIntegrityViolationException("duplicate"));

            assertThrows(AppointmentConflictException.class, () -> service.create(dto));
        }
    }

    @Nested
    @DisplayName("generateAppointments")
    class GenerateAppointmentsTests {

        @Test
        @DisplayName("Deve gerar novos atendimentos quando não existirem e reaproveitar existentes no intervalo")
        void shouldGenerateMissingAndReuseExistingAppointmentsInRange() {
            LocalDate start = LocalDate.of(2026, 3, 2);
            LocalDate end = LocalDate.of(2026, 3, 16);
            LocalTime hour = LocalTime.of(10, 0);
            Appointment rule = createAppointmentRule(start, 7, hour);

            GeneratedAppointment existingOnSecondWeek = new GeneratedAppointment(rule, LocalDateTime.of(2026, 3, 9, 10, 0));
            existingOnSecondWeek.setId(GENERATED_ID);

            when(appointmentRepo.findById(APPOINTMENT_ID)).thenReturn(Optional.of(rule));
            when(generatedRepo.findByAppointmentIdAndScheduledDateTime(APPOINTMENT_ID, LocalDateTime.of(2026, 3, 2, 10, 0)))
                    .thenReturn(Optional.empty());
            when(generatedRepo.findByAppointmentIdAndScheduledDateTime(APPOINTMENT_ID, LocalDateTime.of(2026, 3, 9, 10, 0)))
                    .thenReturn(Optional.of(existingOnSecondWeek));
            when(generatedRepo.findByAppointmentIdAndScheduledDateTime(APPOINTMENT_ID, LocalDateTime.of(2026, 3, 16, 10, 0)))
                    .thenReturn(Optional.empty());

            List<GeneratedAppointmentResponseDTO> result = service.generateAppointments(APPOINTMENT_ID, start, end);

            assertEquals(3, result.size());
            verify(generatedRepo, times(2)).save(any(GeneratedAppointment.class));
        }

        @Test
        @DisplayName("Deve lançar IllegalStateException quando a regra de agendamento não for encontrada")
        void shouldThrowWhenRuleIsNotFound() {
            when(appointmentRepo.findById(APPOINTMENT_ID)).thenReturn(Optional.empty());

            IllegalStateException ex = assertThrows(
                    IllegalStateException.class,
                    () -> service.generateAppointments(APPOINTMENT_ID, FIXED_TODAY, FIXED_TODAY.plusMonths(1))
            );
            assertEquals("Regra não encontrada", ex.getMessage());
        }
    }

    @Nested
    @DisplayName("listAppointmentForToday")
    class ListAppointmentForTodayTests {

        @Test
        @DisplayName("Deve listar atendimentos do dia considerando data remarcada (overriddenDateTime) e presença de falta")
        void shouldListAppointmentsForTodayConsideringOverriddenDateTimeAndAbsence() {
            Pageable pageable = PageRequest.of(0, 10);
            Appointment rule = createAppointmentRule(FIXED_TODAY.minusDays(7), 7, LocalTime.of(10, 0));
            GeneratedAppointment rescheduledForToday = new GeneratedAppointment(
                    rule,
                    LocalDateTime.of(2026, 2, 23, 10, 0)
            );
            rescheduledForToday.setId(GENERATED_ID);
            rescheduledForToday.setOverriddenDateTime(LocalDateTime.of(2026, 3, 2, 15, 0));
            ReflectionTestUtils.setField(rescheduledForToday, "patientId", PATIENT_ID);

            when(generatedRepo.listAppointmentsForToday(
                    FIXED_TODAY.atStartOfDay(),
                    FIXED_TODAY.atTime(23, 59, 59),
                    pageable
            )).thenReturn(new PageImpl<>(List.of(rescheduledForToday)));
            when(patientRepo.findByIdIncludingDeleted(PATIENT_ID)).thenReturn(Optional.of(createPatient()));
            when(guardianRepo.findByPatientId(PATIENT_ID)).thenReturn(Optional.of(createGuardian()));
            when(parentRepo.findAllByPatientId(PATIENT_ID)).thenReturn(List.of());
            when(absenceRepo.findByGeneratedAppointmentId(GENERATED_ID)).thenReturn(Optional.of(new Absence()));

            Page<TodayAppointmentsResponseDTO> page = service.listAppointmentForToday(null, pageable);

            assertEquals(1, page.getTotalElements());
            TodayAppointmentsResponseDTO item = page.getContent().get(0);
            assertEquals(GENERATED_ID, item.id());
            assertEquals(LocalDateTime.of(2026, 3, 2, 15, 0), item.overriddenDateTime());
            assertEquals(LocalDateTime.of(2026, 3, 2, 15, 0), item.effectiveDateTime());
            assertTrue(item.hasAbsence());
        }

        @Test
        @DisplayName("Deve lançar RuntimeException quando o paciente do atendimento não for encontrado")
        void shouldThrowWhenPatientIsNotFoundInListForToday() {
            Pageable pageable = PageRequest.of(0, 10);
            Appointment rule = createAppointmentRule(FIXED_TODAY, 7, LocalTime.of(10, 0));
            GeneratedAppointment generated = new GeneratedAppointment(rule, LocalDateTime.of(2026, 3, 2, 10, 0));
            generated.setId(GENERATED_ID);
            ReflectionTestUtils.setField(generated, "patientId", PATIENT_ID);

            when(generatedRepo.listAppointmentsForToday(
                    FIXED_TODAY.atStartOfDay(),
                    FIXED_TODAY.atTime(23, 59, 59),
                    pageable
            )).thenReturn(new PageImpl<>(List.of(generated)));
            when(patientRepo.findByIdIncludingDeleted(PATIENT_ID)).thenReturn(Optional.empty());

            RuntimeException ex = assertThrows(
                    RuntimeException.class,
                    () -> service.listAppointmentForToday(FIXED_TODAY, pageable)
            );
            assertTrue(ex.getMessage().contains("Paciente não encontrado"));
        }
    }

    @Nested
    @DisplayName("update")
    class UpdateTests {

        @Test
        @DisplayName("Deve desativar a regra antiga, remover atendimentos futuros, criar a nova regra e ligar as duas")
        void shouldDeactivateOldRuleCreateNewRuleAndLinkBoth() {
            LocalDate oldStart = FIXED_TODAY;
            LocalDate newStart = FIXED_TODAY.plusDays(7); // 2026-03-09 (Segunda)
            LocalTime newHour = LocalTime.of(15, 0);

            Appointment currentRule = createAppointmentRule(oldStart, 7, LocalTime.of(10, 0));
            UpdateAppointmentDTO dto = new UpdateAppointmentDTO(
                    PROFESSIONAL_ID,
                    REGISTRY_ID,
                    14,
                    newStart,
                    newHour,
                    null
            );

            when(appointmentRepo.findById(APPOINTMENT_ID)).thenReturn(Optional.of(currentRule));
            when(generatedRepo.existsConflictForPatientAndProfessional(
                    eq(PATIENT_ID),
                    eq(PROFESSIONAL_ID),
                    any(LocalDate.class),
                    eq(APPOINTMENT_ID)
            )).thenReturn(false);

            when(appointmentRepo.save(any(Appointment.class))).thenAnswer(inv -> {
                Appointment arg = inv.getArgument(0);
                if (arg.getId() == null) {
                    ReflectionTestUtils.setField(arg, "id", NEW_APPOINTMENT_ID);
                    when(appointmentRepo.findById(NEW_APPOINTMENT_ID)).thenReturn(Optional.of(arg));
                }
                return arg;
            });
            when(generatedRepo.findByAppointmentIdAndScheduledDateTime(eq(NEW_APPOINTMENT_ID), any(LocalDateTime.class)))
                    .thenReturn(Optional.empty());
            when(patientRepo.findByIdIncludingDeleted(PATIENT_ID)).thenReturn(Optional.of(createPatient()));
            when(guardianRepo.findByPatientId(PATIENT_ID)).thenReturn(Optional.of(createGuardian()));
            when(parentRepo.findAllByPatientId(PATIENT_ID)).thenReturn(List.of());

            AppointmentResponseDTO response = service.update(APPOINTMENT_ID, dto);

            assertNotNull(response);
            assertEquals(NEW_APPOINTMENT_ID, response.id());
            assertFalse(currentRule.isActive());
            assertEquals(newStart.minusDays(1), currentRule.getEndDate());
            assertNotNull(currentRule.getReplacedBy());
            assertEquals(NEW_APPOINTMENT_ID, currentRule.getReplacedBy().getId());
            assertSame(currentRule, currentRule.getReplacedBy().getUpdatedFrom());

            verify(generatedRepo).deleteFutureByAppointmentId(APPOINTMENT_ID, newStart.atStartOfDay());
        }

        @Test
        @DisplayName("Deve recusar atualização quando frequência for inválida, regra não existir ou estiver inativa")
        void shouldThrowWhenFrequencyIsInvalidOrRuleNotFoundOrInactive() {
            UpdateAppointmentDTO invalidFreqDto = new UpdateAppointmentDTO(
                    PROFESSIONAL_ID, REGISTRY_ID, 10, FIXED_TODAY, LocalTime.of(10, 0), null
            );
            ResponseStatusException freqEx = assertThrows(
                    ResponseStatusException.class,
                    () -> service.update(APPOINTMENT_ID, invalidFreqDto)
            );
            assertEquals(HttpStatus.BAD_REQUEST, freqEx.getStatusCode());

            UpdateAppointmentDTO validDto = new UpdateAppointmentDTO(
                    PROFESSIONAL_ID, REGISTRY_ID, 7, FIXED_TODAY, LocalTime.of(10, 0), null
            );
            when(appointmentRepo.findById(APPOINTMENT_ID)).thenReturn(Optional.empty());
            AppointmentNotFoundException notFoundEx = assertThrows(
                    AppointmentNotFoundException.class,
                    () -> service.update(APPOINTMENT_ID, validDto)
            );
            assertEquals("Agendamento não encontrado.", notFoundEx.getMessage());

            Appointment inactiveRule = createAppointmentRule(FIXED_TODAY, 7, LocalTime.of(10, 0));
            inactiveRule.setActive(false);
            when(appointmentRepo.findById(APPOINTMENT_ID)).thenReturn(Optional.of(inactiveRule));
            AppointmentInactiveException inactiveEx = assertThrows(
                    AppointmentInactiveException.class,
                    () -> service.update(APPOINTMENT_ID, validDto)
            );
            assertEquals("Apenas agendamentos ativos podem ser editados.", inactiveEx.getMessage());
        }

        @Test
        @DisplayName("Deve recusar atualização quando a nova data ou o novo horário estiverem no passado")
        void shouldThrowWhenUpdatedDateOrTimeIsInThePast() {
            Appointment currentRule = createAppointmentRule(FIXED_TODAY, 7, LocalTime.of(10, 0));
            when(appointmentRepo.findById(APPOINTMENT_ID)).thenReturn(Optional.of(currentRule));

            UpdateAppointmentDTO pastDateDto = new UpdateAppointmentDTO(
                    PROFESSIONAL_ID, REGISTRY_ID, 7, FIXED_TODAY.minusDays(1), LocalTime.of(10, 0), null
            );
            ResponseStatusException dateEx = assertThrows(
                    ResponseStatusException.class,
                    () -> service.update(APPOINTMENT_ID, pastDateDto)
            );
            assertEquals("A nova data do agendamento não pode ser no passado.", dateEx.getReason());

            UpdateAppointmentDTO pastTimeDto = new UpdateAppointmentDTO(
                    PROFESSIONAL_ID, REGISTRY_ID, 7, FIXED_TODAY, LocalTime.of(8, 0), null
            );
            ResponseStatusException timeEx = assertThrows(
                    ResponseStatusException.class,
                    () -> service.update(APPOINTMENT_ID, pastTimeDto)
            );
            assertEquals("O novo horário selecionado já passou.", timeEx.getReason());
        }
    }

    @Nested
    @DisplayName("reschedule")
    class RescheduleTests {

        @Test
        @DisplayName("Deve gravar a nova data e horário (overriddenDateTime) do atendimento gerado")
        void shouldRescheduleGeneratedAppointmentSuccessfully() {
            Appointment rule = createAppointmentRule(FIXED_TODAY, 7, LocalTime.of(10, 0));
            GeneratedAppointment generated = new GeneratedAppointment(rule, LocalDateTime.of(2026, 3, 2, 10, 0));
            generated.setId(GENERATED_ID);
            LocalDateTime newDateTime = LocalDateTime.of(2026, 3, 5, 16, 0);

            when(generatedRepo.findById(GENERATED_ID)).thenReturn(Optional.of(generated));
            when(generatedRepo.save(generated)).thenReturn(generated);

            GeneratedAppointmentResponseDTO response = service.reschedule(GENERATED_ID, newDateTime);

            assertEquals(newDateTime, generated.getOverriddenDateTime());
            assertEquals(newDateTime, response.overriddenDateTime());
            assertEquals(newDateTime, response.effectiveDateTime());
            verify(generatedRepo).save(generated);
        }

        @Test
        @DisplayName("Deve lançar AppointmentNotFoundException ao tentar remarcar atendimento inexistente")
        void shouldThrowWhenReschedulingNonExistentGeneratedAppointment() {
            when(generatedRepo.findById(GENERATED_ID)).thenReturn(Optional.empty());

            AppointmentNotFoundException ex = assertThrows(
                    AppointmentNotFoundException.class,
                    () -> service.reschedule(GENERATED_ID, LocalDateTime.of(2026, 3, 5, 16, 0))
            );
            assertEquals("Agendamento não encontrado.", ex.getMessage());
        }

        @Test
        @DisplayName("Deve recusar remarcar para o passado")
        void shouldRejectReschedulingIntoPast() {
            GeneratedAppointment generated = new GeneratedAppointment(
                    createAppointmentRule(FIXED_TODAY, 7, LocalTime.of(10, 0)), FIXED_NOW.plusHours(1));
            generated.setId(GENERATED_ID);
            when(generatedRepo.findById(GENERATED_ID)).thenReturn(Optional.of(generated));

            ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                    () -> service.reschedule(GENERATED_ID, FIXED_NOW.minusMinutes(1)));

            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
            verify(generatedRepo, never()).save(any());
        }

        @Test
        @DisplayName("Deve recusar remarcar para horário conflitante")
        void shouldRejectRescheduleConflict() {
            GeneratedAppointment generated = new GeneratedAppointment(
                    createAppointmentRule(FIXED_TODAY, 7, LocalTime.of(10, 0)), FIXED_NOW.plusHours(1));
            generated.setId(GENERATED_ID);
            LocalDateTime newDateTime = LocalDateTime.of(2026, 3, 5, 16, 0);
            when(generatedRepo.findById(GENERATED_ID)).thenReturn(Optional.of(generated));
            when(generatedRepo.existsConflictForProfessionalAtDateTime(PROFESSIONAL_ID, newDateTime, GENERATED_ID))
                    .thenReturn(true);

            assertThrows(AppointmentConflictException.class, () -> service.reschedule(GENERATED_ID, newDateTime));
            verify(generatedRepo, never()).save(any());
        }

        @Test
        @DisplayName("Deve bloquear ações incompatíveis com o estado do atendimento")
        void shouldBlockActionsForCancelledOrPerformedAppointments() {
            Appointment rule = createAppointmentRule(FIXED_TODAY, 7, LocalTime.of(10, 0));
            GeneratedAppointment cancelled = new GeneratedAppointment(rule, FIXED_NOW.plusHours(1));
            cancelled.setId(GENERATED_ID);
            cancelled.setCancelled(true);
            when(generatedRepo.findById(GENERATED_ID)).thenReturn(Optional.of(cancelled));

            assertThrows(AppointmentStateConflictException.class,
                    () -> service.reschedule(GENERATED_ID, FIXED_NOW.plusDays(1)));
            assertThrows(AppointmentStateConflictException.class, () -> service.markAsPerformed(GENERATED_ID));
            verify(generatedRepo, never()).save(any());

            cancelled.setCancelled(false);
            cancelled.setPerformed(true);
            assertThrows(AppointmentStateConflictException.class, () -> service.cancel(GENERATED_ID, "motivo"));
        }
    }

    @Nested
    @DisplayName("markAsPerformed")
    class MarkAsPerformedTests {

        @Test
        @DisplayName("Deve marcar o atendimento gerado como realizado")
        void shouldMarkGeneratedAppointmentAsPerformed() {
            Appointment rule = createAppointmentRule(FIXED_TODAY, 7, LocalTime.of(10, 0));
            GeneratedAppointment generated = new GeneratedAppointment(rule, LocalDateTime.of(2026, 3, 2, 10, 0));
            generated.setId(GENERATED_ID);

            when(generatedRepo.findById(GENERATED_ID)).thenReturn(Optional.of(generated));
            when(generatedRepo.save(generated)).thenReturn(generated);

            GeneratedAppointmentResponseDTO response = service.markAsPerformed(GENERATED_ID);

            assertTrue(generated.getPerformed());
            assertTrue(response.performed());
            verify(generatedRepo).save(generated);
        }

        @Test
        @DisplayName("Deve lançar AppointmentNotFoundException ao tentar marcar atendimento inexistente como realizado")
        void shouldThrowWhenMarkingNonExistentAppointmentAsPerformed() {
            when(generatedRepo.findById(GENERATED_ID)).thenReturn(Optional.empty());

            AppointmentNotFoundException ex = assertThrows(
                    AppointmentNotFoundException.class,
                    () -> service.markAsPerformed(GENERATED_ID)
            );
            assertEquals("Agendamento não encontrado.", ex.getMessage());
        }
    }

    @Nested
    @DisplayName("cancel")
    class CancelTests {

        @Test
        @DisplayName("Deve cancelar atendimento gerado registrando o motivo")
        void shouldCancelGeneratedAppointmentWithReason() {
            Appointment rule = createAppointmentRule(FIXED_TODAY, 7, LocalTime.of(10, 0));
            GeneratedAppointment generated = new GeneratedAppointment(rule, LocalDateTime.of(2026, 3, 2, 10, 0));
            generated.setId(GENERATED_ID);

            when(generatedRepo.findById(GENERATED_ID)).thenReturn(Optional.of(generated));
            when(generatedRepo.save(generated)).thenReturn(generated);

            GeneratedAppointmentResponseDTO response = service.cancel(GENERATED_ID, "Paciente indisposto");

            assertTrue(generated.getCancelled());
            assertEquals("Paciente indisposto", generated.getCancellationReason());
            assertTrue(response.cancelled());
            assertEquals("Paciente indisposto", response.cancellationReason());
            verify(generatedRepo).save(generated);
        }

        @Test
        @DisplayName("Deve recusar cancelamento de atendimento já cancelado lançando AppointmentAlreadyCancelledException")
        void shouldThrowWhenAppointmentIsAlreadyCancelled() {
            Appointment rule = createAppointmentRule(FIXED_TODAY, 7, LocalTime.of(10, 0));
            GeneratedAppointment generated = new GeneratedAppointment(rule, LocalDateTime.of(2026, 3, 2, 10, 0));
            generated.setId(GENERATED_ID);
            generated.setCancelled(true);

            when(generatedRepo.findById(GENERATED_ID)).thenReturn(Optional.of(generated));

            assertThrows(AppointmentAlreadyCancelledException.class, () -> service.cancel(GENERATED_ID, "Novo motivo"));
            verify(generatedRepo, never()).save(any());
        }

        @Test
        @DisplayName("Deve lançar AppointmentNotFoundException ao tentar cancelar atendimento inexistente")
        void shouldThrowWhenCancellingNonExistentAppointment() {
            when(generatedRepo.findById(GENERATED_ID)).thenReturn(Optional.empty());

            AppointmentNotFoundException ex = assertThrows(
                    AppointmentNotFoundException.class,
                    () -> service.cancel(GENERATED_ID, "Motivo")
            );
            assertEquals("Agendamento não encontrado.", ex.getMessage());
        }
    }

    @Nested
    @DisplayName("findGeneratedAppointmentById")
    class FindGeneratedAppointmentByIdTests {

        @Test
        @DisplayName("Deve lançar AppointmentNotFoundException ao buscar atendimento gerado inexistente")
        void shouldThrowWhenGeneratedAppointmentDoesNotExist() {
            when(generatedRepo.findById(GENERATED_ID)).thenReturn(Optional.empty());

            AppointmentNotFoundException ex = assertThrows(
                    AppointmentNotFoundException.class,
                    () -> service.findGeneratedAppointmentById(GENERATED_ID)
            );
            assertEquals("Agendamento não encontrado.", ex.getMessage());
        }
    }

    @Nested
    @DisplayName("deactivateAndRemoveFutureAppointments")
    class DeactivateAndRemoveFutureAppointmentsTests {

        @Test
        @DisplayName("Deve desativar as regras do paciente e apagar apenas os atendimentos futuros sem falta, mantendo os com falta")
        void shouldDeactivateRulesAndRemoveOnlyFutureAppointmentsWithoutAbsence() throws NoSuchMethodException {
            Appointment rule = createAppointmentRule(FIXED_TODAY, 7, LocalTime.of(10, 0));

            GeneratedAppointment futureWithAbsence = new GeneratedAppointment(rule, FIXED_NOW.plusDays(1));
            futureWithAbsence.setId(UUID.randomUUID());
            ReflectionTestUtils.setField(futureWithAbsence, "absences", Set.of(new Absence()));

            GeneratedAppointment futureWithoutAbsence = new GeneratedAppointment(rule, FIXED_NOW.plusDays(8));
            futureWithoutAbsence.setId(UUID.randomUUID());

            GeneratedAppointment pastWithoutAbsence = new GeneratedAppointment(rule, FIXED_NOW.minusDays(2));
            pastWithoutAbsence.setId(UUID.randomUUID());

            List<GeneratedAppointment> inMemoryStore = new ArrayList<>(
                    List.of(futureWithAbsence, futureWithoutAbsence, pastWithoutAbsence)
            );

            doAnswer(inv -> {
                LocalDateTime cutoff = inv.getArgument(1);
                inMemoryStore.removeIf(ga -> {
                    @SuppressWarnings("unchecked")
                    Set<Absence> absences = (Set<Absence>) ReflectionTestUtils.getField(ga, "absences");
                    return !ga.getEffectiveDateTime().isBefore(cutoff) && (absences == null || absences.isEmpty());
                });
                return null;
            }).when(generatedRepo).deleteFutureByPatientId(PATIENT_ID, FIXED_NOW);

            service.deactivateAndRemoveFutureAppointments(PATIENT_ID);

            verify(appointmentRepo).deactivateAllByPatientId(PATIENT_ID, FIXED_TODAY);
            verify(generatedRepo).deleteFutureByPatientId(PATIENT_ID, FIXED_NOW);

            assertEquals(2, inMemoryStore.size());
            assertTrue(inMemoryStore.contains(futureWithAbsence));
            assertTrue(inMemoryStore.contains(pastWithoutAbsence));
            assertFalse(inMemoryStore.contains(futureWithoutAbsence));

            Query queryAnnotation = GeneratedAppointmentRepository.class
                    .getMethod("deleteFutureByPatientId", UUID.class, LocalDateTime.class)
                    .getAnnotation(Query.class);
            assertNotNull(queryAnnotation);
            assertTrue(queryAnnotation.value().contains("NOT EXISTS (SELECT 1 FROM Absence a WHERE a.generatedAppointment = ga)"));
        }

        @Test
        @DisplayName("Deve propagar erro e não excluir atendimentos gerados caso a desativação de regras falhe")
        void shouldPropagateExceptionWhenDeactivatingRulesFails() {
            doThrow(new NoSuchElementException("Erro ao desativar regras"))
                    .when(appointmentRepo)
                    .deactivateAllByPatientId(PATIENT_ID, FIXED_TODAY);

            assertThrows(
                    NoSuchElementException.class,
                    () -> service.deactivateAndRemoveFutureAppointments(PATIENT_ID)
            );

            verify(generatedRepo, never()).deleteFutureByPatientId(any(), any());
        }
    }

    @Nested
    @DisplayName("getCounts")
    class GetCountsTests {

        @Test
        @DisplayName("Deve retornar totais de regras de agendamento (total, ativas e inativas)")
        void shouldReturnAppointmentCounts() {
            when(appointmentRepo.count()).thenReturn(7L);
            when(appointmentRepo.countByIsActiveTrue()).thenReturn(5L);
            when(appointmentRepo.countByIsActiveFalse()).thenReturn(2L);

            AppointmentCountsResponseDTO counts = service.getCounts();

            assertEquals(new AppointmentCountsResponseDTO(7L, 5L, 2L), counts);
            verify(appointmentRepo).count();
            verify(appointmentRepo).countByIsActiveTrue();
            verify(appointmentRepo).countByIsActiveFalse();
        }

        @Test
        @DisplayName("Deve retornar contagens zeradas quando não houver agendamentos")
        void shouldReturnZeroCountsWhenNoAppointmentsExist() {
            when(appointmentRepo.count()).thenReturn(0L);
            when(appointmentRepo.countByIsActiveTrue()).thenReturn(0L);
            when(appointmentRepo.countByIsActiveFalse()).thenReturn(0L);

            AppointmentCountsResponseDTO counts = service.getCounts();

            assertEquals(new AppointmentCountsResponseDTO(0L, 0L, 0L), counts);
        }
    }
}
