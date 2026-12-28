package br.org.apae.api.appointment.application.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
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
import org.springframework.data.jpa.repository.Query;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import br.org.apae.api.address.domain.model.Address;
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
import br.org.apae.api.common.dto.appointment.request.appointment.UpdateAppointmentDTO;
import br.org.apae.api.common.dto.appointment.response.appointment.AppointmentResponseDTO;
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
import br.org.apae.api.professional.domain.model.Availability;
import br.org.apae.api.professional.domain.model.HealthProfessional;
import br.org.apae.api.professional.domain.model.enums.Day;
import br.org.apae.api.professional.domain.model.enums.Shift;
import br.org.apae.api.professional.domain.repository.HealthProfessionalRepository;
import br.org.apae.api.servicearea.domain.model.ServiceArea;

@ExtendWith(MockitoExtension.class)
@Tag("appointment")
@Tag("unit")
@DisplayName("AppointmentApplicationServiceImpl.update - Preservação do histórico ao editar agendamento")
class AppointmentApplicationServiceUpdateTest {

    private static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");
    // Segunda-feira, 02/03/2026 às 09:00 (America/Sao_Paulo = UTC-3 -> 12:00:00Z)
    private static final Instant FIXED_INSTANT = Instant.parse("2026-03-02T12:00:00Z");
    private static final LocalDate FIXED_TODAY = LocalDate.of(2026, 3, 2);

    private static final UUID APPOINTMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID NEW_APPOINTMENT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID PATIENT_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final UUID PROFESSIONAL_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
    private static final UUID REGISTRY_ID = UUID.fromString("55555555-5555-5555-5555-555555555555");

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

    private AppointmentApplicationServiceImpl service;

    @BeforeEach
    void setUp() {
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
                new AppointmentMapper(),
                clock
        );
    }

    private HealthProfessional createProfessional() {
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

    private HealthProfessional createProfessionalWithSingleAvailability(Day day, Shift shift) {
        User user = new User("prof@apae.org.br", "senha", "123.456.789-09", "Profissional Teste", UserRole.ATENDIMENTO);
        HealthProfessional professional = new HealthProfessional(
                PROFESSIONAL_ID,
                user,
                new ServiceArea(1, "Fisioterapia"),
                "CREFITO-123"
        );
        professional.addAvailability(new Availability(day, shift, professional));
        return professional;
    }

    private AnnualRegistry createAnnualRegistry() {
        return new AnnualRegistry(
                REGISTRY_ID,
                "BPC-001",
                "Nenhuma",
                null,
                new BigDecimal("1500.00"),
                2026,
                PATIENT_ID,
                Set.of(new Disorder(UUID.randomUUID(), "TEA")),
                Set.of(new ServiceArea(1, "Fisioterapia"))
        );
    }

    private Appointment createRule(LocalDate initialDate, int frequencyDays, LocalTime hour) {
        return createRule(createProfessional(), initialDate, frequencyDays, hour);
    }

    private Appointment createRule(HealthProfessional professional, LocalDate initialDate, int frequencyDays, LocalTime hour) {
        Appointment appointment = new Appointment(
                professional,
                createAnnualRegistry(),
                frequencyDays,
                hour,
                initialDate,
                null
        );
        ReflectionTestUtils.setField(appointment, "id", APPOINTMENT_ID);
        return appointment;
    }

    private void stubPatientGraph() {
        Address address = new Address("Esperança", "58135-000", "PB", "Centro", "Rua A", "10", null);
        Patient patient = new Patient(
                PATIENT_ID,
                new PersonalInfo("Paciente Teste", "Esperança", LocalDate.of(2015, 5, 10), "83999999999", null, true),
                new BirthRecord("123456", "Cartório", "01", "02", LocalDate.of(2015, 5, 15)),
                new Identification(null, "11122233344", "123456789012345", null, null, null),
                address,
                Set.of()
        );
        Guardian guardian = new Guardian("Responsável Teste", "83988888888", "Mãe", address, PATIENT_ID);

        when(patientRepo.findByIdIncludingDeleted(PATIENT_ID)).thenReturn(Optional.of(patient));
        when(guardianRepo.findByPatientId(PATIENT_ID)).thenReturn(Optional.of(guardian));
        when(parentRepo.findAllByPatientId(PATIENT_ID)).thenReturn(List.of());
    }

    private void stubRuleVersioningPersistence(Appointment current) {
        when(appointmentRepo.findById(APPOINTMENT_ID)).thenReturn(Optional.of(current));
        when(generatedRepo.existsConflictForPatientAndProfessional(
                eq(PATIENT_ID), eq(PROFESSIONAL_ID), any(LocalDate.class), eq(APPOINTMENT_ID)))
                .thenReturn(false);

        final Appointment[] savedNewRule = new Appointment[1];
        when(appointmentRepo.save(any(Appointment.class))).thenAnswer(inv -> {
            Appointment a = inv.getArgument(0);
            if (a.getId() == null) {
                ReflectionTestUtils.setField(a, "id", NEW_APPOINTMENT_ID);
                savedNewRule[0] = a;
            }
            return a;
        });
        when(appointmentRepo.findById(NEW_APPOINTMENT_ID)).thenAnswer(inv -> Optional.ofNullable(savedNewRule[0]));
        when(generatedRepo.findByAppointmentIdAndScheduledDateTime(eq(NEW_APPOINTMENT_ID), any(LocalDateTime.class)))
                .thenReturn(Optional.empty());
    }

    @SuppressWarnings("unchecked")
    private void simulateDeleteFutureByAppointmentId(List<GeneratedAppointment> store, UUID appointmentId) {
        doAnswer(inv -> {
            LocalDateTime cutoff = inv.getArgument(1);
            store.removeIf(ga -> {
                if (!appointmentId.equals(ga.getAppointment().getId())) {
                    return false;
                }
                if (ga.getEffectiveDateTime().isBefore(cutoff)) {
                    return false;
                }
                if (Boolean.TRUE.equals(ga.getPerformed()) || Boolean.TRUE.equals(ga.getCancelled())) {
                    return false;
                }
                Set<Absence> absences = (Set<Absence>) ReflectionTestUtils.getField(ga, "absences");
                return absences == null || absences.isEmpty();
            });
            return null;
        }).when(generatedRepo).deleteFutureByAppointmentId(eq(appointmentId), any(LocalDateTime.class));
    }

    @Nested
    @DisplayName("Edição de regra iniciada no passado (com e sem falta)")
    class PastRuleEditTests {

        @Test
        @DisplayName("Deve preservar os 8 atendimentos passados (3 realizados e 1 cancelado) e gerar no novo horário só a partir de hoje")
        void shouldPreserveEightPastAppointmentsWhenChangingHourOfWeeklyRuleStartedTwoMonthsAgo() {
            // Regra semanal iniciada há 8 semanas (~2 meses): 05/01/2026 às 09:00
            LocalDate oldInitialDate = FIXED_TODAY.minusWeeks(8); // 2026-01-05 (Segunda)
            LocalTime oldHour = LocalTime.of(9, 0);
            LocalTime newHour = LocalTime.of(11, 0);
            Appointment current = createRule(oldInitialDate, 7, oldHour);

            List<GeneratedAppointment> oldPastAppointments = new ArrayList<>();
            for (int week = 0; week < 8; week++) {
                GeneratedAppointment ga = new GeneratedAppointment(current, oldInitialDate.plusWeeks(week).atTime(oldHour));
                ga.setId(UUID.randomUUID());
                if (week < 3) {
                    ga.setPerformed(true);
                } else if (week == 3) {
                    ga.setCancelled(true);
                    ga.setCancellationReason("Paciente viajou");
                }
                oldPastAppointments.add(ga);
            }

            List<GeneratedAppointment> oldFutureAppointments = List.of(
                    new GeneratedAppointment(current, FIXED_TODAY.atTime(oldHour)),
                    new GeneratedAppointment(current, FIXED_TODAY.plusWeeks(1).atTime(oldHour)),
                    new GeneratedAppointment(current, FIXED_TODAY.plusWeeks(2).atTime(oldHour))
            );
            oldFutureAppointments.forEach(ga -> ga.setId(UUID.randomUUID()));

            List<GeneratedAppointment> inMemoryStore = new ArrayList<>();
            inMemoryStore.addAll(oldPastAppointments);
            inMemoryStore.addAll(oldFutureAppointments);

            stubRuleVersioningPersistence(current);
            stubPatientGraph();
            simulateDeleteFutureByAppointmentId(inMemoryStore, APPOINTMENT_ID);

            // Formulário de edição sempre envia a initialDate original (no passado) ao mudar apenas o horário
            UpdateAppointmentDTO dto = new UpdateAppointmentDTO(
                    PROFESSIONAL_ID,
                    REGISTRY_ID,
                    7,
                    oldInitialDate,
                    newHour,
                    null
            );

            AppointmentResponseDTO response = service.update(APPOINTMENT_ID, dto);

            // 1) Corte usado na exclusão é hoje (00:00), nunca a data inicial antiga
            verify(generatedRepo).deleteFutureByAppointmentId(APPOINTMENT_ID, FIXED_TODAY.atStartOfDay());

            // 2) Todos os 8 atendimentos passados continuam intactos com o mesmo estado e horário original
            assertEquals(8, inMemoryStore.size());
            assertTrue(inMemoryStore.containsAll(oldPastAppointments));
            assertEquals(3, inMemoryStore.stream().filter(ga -> Boolean.TRUE.equals(ga.getPerformed())).count());
            assertEquals(1, inMemoryStore.stream().filter(ga -> Boolean.TRUE.equals(ga.getCancelled())).count());
            assertTrue(inMemoryStore.stream().allMatch(ga -> ga.getScheduledDateTime().toLocalTime().equals(oldHour)));
            assertTrue(oldFutureAppointments.stream().noneMatch(inMemoryStore::contains));

            // 3) Regra antiga desativada com endDate = dia anterior ao corte (01/03/2026) e >= initialDate
            assertFalse(current.isActive());
            assertEquals(FIXED_TODAY.minusDays(1), current.getEndDate());
            assertFalse(current.getEndDate().isBefore(current.getInitialDate()));
            assertNotNull(current.getReplacedBy());
            assertSame(current, current.getReplacedBy().getUpdatedFrom());

            // 4) Nova regra começa no corte (hoje) com o novo horário
            assertEquals(NEW_APPOINTMENT_ID, response.id());
            assertEquals(FIXED_TODAY, response.initialDate());
            assertEquals(newHour, response.hour());

            // 5) Novos atendimentos gerados apenas a partir de hoje e no novo horário
            ArgumentCaptor<GeneratedAppointment> savedCaptor = ArgumentCaptor.forClass(GeneratedAppointment.class);
            verify(generatedRepo, org.mockito.Mockito.atLeastOnce()).save(savedCaptor.capture());
            List<GeneratedAppointment> newGenerated = savedCaptor.getAllValues();
            assertEquals(FIXED_TODAY.atTime(newHour), newGenerated.get(0).getScheduledDateTime());
            assertTrue(newGenerated.stream().allMatch(ga ->
                    !ga.getScheduledDateTime().isBefore(FIXED_TODAY.atStartOfDay())
                            && ga.getScheduledDateTime().toLocalTime().equals(newHour)
            ));
        }

        @Test
        @DisplayName("Deve manter atendimentos com falta, realizados ou cancelados sem gerar erro ao editar regra iniciada no passado")
        void shouldPreserveAppointmentsWithAbsencePerformedOrCancelledWhenEditingPastRule() throws NoSuchMethodException {
            LocalDate oldInitialDate = FIXED_TODAY.minusWeeks(8);
            LocalTime oldHour = LocalTime.of(9, 0);
            LocalTime newHour = LocalTime.of(14, 0);
            Appointment current = createRule(oldInitialDate, 7, oldHour);

            // Atendimento passado com falta
            GeneratedAppointment pastWithAbsence = new GeneratedAppointment(current, FIXED_TODAY.minusWeeks(2).atTime(oldHour));
            pastWithAbsence.setId(UUID.randomUUID());
            Absence pastAbsence = new Absence(pastWithAbsence, FIXED_TODAY.minusWeeks(2), "Atestado médico");
            ReflectionTestUtils.setField(pastWithAbsence, "absences", Set.of(pastAbsence));

            // Atendimento de hoje (no corte) já com falta registrada
            GeneratedAppointment todayWithAbsence = new GeneratedAppointment(current, FIXED_TODAY.atTime(oldHour));
            todayWithAbsence.setId(UUID.randomUUID());
            Absence todayAbsence = new Absence(todayWithAbsence, FIXED_TODAY, "Falta registrada hoje");
            ReflectionTestUtils.setField(todayWithAbsence, "absences", Set.of(todayAbsence));

            // Atendimento futuro já marcado como realizado
            GeneratedAppointment futurePerformed = new GeneratedAppointment(current, FIXED_TODAY.plusWeeks(1).atTime(oldHour));
            futurePerformed.setId(UUID.randomUUID());
            futurePerformed.setPerformed(true);

            // Atendimento futuro já cancelado
            GeneratedAppointment futureCancelled = new GeneratedAppointment(current, FIXED_TODAY.plusWeeks(2).atTime(oldHour));
            futureCancelled.setId(UUID.randomUUID());
            futureCancelled.setCancelled(true);
            futureCancelled.setCancellationReason("Cancelado previamente");

            // Atendimento futuro em aberto (único que deve ser apagado)
            GeneratedAppointment futureOpen = new GeneratedAppointment(current, FIXED_TODAY.plusWeeks(3).atTime(oldHour));
            futureOpen.setId(UUID.randomUUID());

            List<GeneratedAppointment> inMemoryStore = new ArrayList<>(List.of(
                    pastWithAbsence, todayWithAbsence, futurePerformed, futureCancelled, futureOpen
            ));

            stubRuleVersioningPersistence(current);
            stubPatientGraph();
            simulateDeleteFutureByAppointmentId(inMemoryStore, APPOINTMENT_ID);

            UpdateAppointmentDTO dto = new UpdateAppointmentDTO(
                    PROFESSIONAL_ID,
                    REGISTRY_ID,
                    14,
                    null,
                    newHour,
                    null
            );

            AppointmentResponseDTO response = service.update(APPOINTMENT_ID, dto);

            verify(generatedRepo).deleteFutureByAppointmentId(APPOINTMENT_ID, FIXED_TODAY.atStartOfDay());

            // Todos com falta, realizado ou cancelado são mantidos; apenas o futuro em aberto é removido
            assertEquals(4, inMemoryStore.size());
            assertTrue(inMemoryStore.contains(pastWithAbsence));
            assertTrue(inMemoryStore.contains(todayWithAbsence));
            assertTrue(inMemoryStore.contains(futurePerformed));
            assertTrue(inMemoryStore.contains(futureCancelled));
            assertFalse(inMemoryStore.contains(futureOpen));

            assertEquals(FIXED_TODAY, response.initialDate());
            assertEquals(newHour, response.hour());
            assertEquals(14, response.frequencyDays());

            // Valida que a query JPQL do repositório protege realizados, cancelados e atendimentos com falta
            Query queryAnnotation = GeneratedAppointmentRepository.class
                    .getMethod("deleteFutureByAppointmentId", UUID.class, LocalDateTime.class)
                    .getAnnotation(Query.class);
            assertNotNull(queryAnnotation);
            String jpql = queryAnnotation.value();
            assertTrue(jpql.contains("COALESCE(ga.overriddenDateTime, ga.scheduledDateTime) >= :cutoff"));
            assertTrue(jpql.contains("(ga.performed IS NULL OR ga.performed = false)"));
            assertTrue(jpql.contains("(ga.cancelled IS NULL OR ga.cancelled = false)"));
            assertTrue(jpql.contains("NOT EXISTS (SELECT 1 FROM Absence a WHERE a.generatedAppointment = ga)"));
        }
    }

    @Nested
    @DisplayName("Data de corte e endDate da regra antiga")
    class CutoffAndEndDateTests {

        @Test
        @DisplayName("Nunca deve definir endDate da regra antiga antes da sua initialDate quando a regra começou hoje")
        void shouldNeverSetEndDateBeforeInitialDateWhenRuleStartedToday() {
            Appointment current = createRule(FIXED_TODAY, 7, LocalTime.of(10, 0));
            stubRuleVersioningPersistence(current);
            stubPatientGraph();

            UpdateAppointmentDTO dto = new UpdateAppointmentDTO(
                    PROFESSIONAL_ID,
                    REGISTRY_ID,
                    7,
                    FIXED_TODAY,
                    LocalTime.of(11, 0),
                    null
            );

            service.update(APPOINTMENT_ID, dto);

            assertFalse(current.isActive());
            assertEquals(FIXED_TODAY, current.getEndDate());
            assertFalse(current.getEndDate().isBefore(current.getInitialDate()));
            verify(generatedRepo).deleteFutureByAppointmentId(APPOINTMENT_ID, FIXED_TODAY.atStartOfDay());
        }

        @Test
        @DisplayName("Deve usar a nova data inicial futura como corte quando ela for maior que hoje")
        void shouldUseFutureInitialDateAsCutoffWhenGreaterThanToday() {
            LocalDate oldInitialDate = FIXED_TODAY.minusWeeks(4);
            LocalDate newFutureStart = FIXED_TODAY.plusWeeks(2); // 2026-03-16
            Appointment current = createRule(oldInitialDate, 7, LocalTime.of(9, 0));

            stubRuleVersioningPersistence(current);
            stubPatientGraph();

            UpdateAppointmentDTO dto = new UpdateAppointmentDTO(
                    PROFESSIONAL_ID,
                    REGISTRY_ID,
                    7,
                    newFutureStart,
                    LocalTime.of(15, 0),
                    null
            );

            AppointmentResponseDTO response = service.update(APPOINTMENT_ID, dto);

            assertEquals(newFutureStart.minusDays(1), current.getEndDate());
            assertEquals(newFutureStart, response.initialDate());
            verify(generatedRepo).deleteFutureByAppointmentId(APPOINTMENT_ID, newFutureStart.atStartOfDay());
        }

        @Test
        @DisplayName("Deve recusar alteração explícita da data inicial para outra data no passado")
        void shouldRejectChangingInitialDateToAnotherPastDate() {
            LocalDate oldInitialDate = FIXED_TODAY.minusWeeks(8);
            Appointment current = createRule(oldInitialDate, 7, LocalTime.of(9, 0));
            when(appointmentRepo.findById(APPOINTMENT_ID)).thenReturn(Optional.of(current));

            UpdateAppointmentDTO dto = new UpdateAppointmentDTO(
                    PROFESSIONAL_ID,
                    REGISTRY_ID,
                    7,
                    FIXED_TODAY.minusWeeks(2),
                    LocalTime.of(11, 0),
                    null
            );

            ResponseStatusException ex = assertThrows(
                    ResponseStatusException.class,
                    () -> service.update(APPOINTMENT_ID, dto)
            );

            assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
            assertEquals("A nova data do agendamento não pode ser no passado.", ex.getReason());
            verify(generatedRepo, never()).deleteFutureByAppointmentId(any(), any());
        }
    }

    @Nested
    @DisplayName("Edição em dia da semana diferente do agendamento original")
    class DifferentWeekdayEditTests {

        @Test
        @DisplayName("Agendamento semanal às segundas editado numa quarta deve manter segundas começando na próxima segunda")
        void shouldKeepMondaysWhenWeeklyMondayRuleIsEditedOnWednesday() {
            // Quarta-feira, 04/03/2026 às 10:00 (America/Sao_Paulo = UTC-3 -> 13:00:00Z)
            AppointmentApplicationServiceImpl wednesdayService = serviceWithClock(
                    Clock.fixed(Instant.parse("2026-03-04T13:00:00Z"), ZONE));

            LocalDate oldInitialDate = LocalDate.of(2026, 1, 5); // Segunda
            LocalDate expectedNextMonday = LocalDate.of(2026, 3, 9); // Próxima segunda após quarta 04/03
            LocalTime oldHour = LocalTime.of(9, 0);
            LocalTime newHour = LocalTime.of(11, 0);

            // Profissional atende apenas segunda de manhã (não atende quarta)
            HealthProfessional mondayMorningOnly = createProfessionalWithSingleAvailability(Day.SEGUNDA, Shift.MANHA);
            Appointment current = createRule(mondayMorningOnly, oldInitialDate, 7, oldHour);

            stubRuleVersioningPersistence(current);
            stubPatientGraph();

            UpdateAppointmentDTO dto = new UpdateAppointmentDTO(
                    PROFESSIONAL_ID,
                    REGISTRY_ID,
                    7,
                    oldInitialDate,
                    newHour,
                    null
            );

            AppointmentResponseDTO response = wednesdayService.update(APPOINTMENT_ID, dto);

            assertEquals(expectedNextMonday, response.initialDate());
            assertEquals(expectedNextMonday.minusDays(1), current.getEndDate());
            verify(generatedRepo).deleteFutureByAppointmentId(APPOINTMENT_ID, expectedNextMonday.atStartOfDay());

            ArgumentCaptor<GeneratedAppointment> captor = ArgumentCaptor.forClass(GeneratedAppointment.class);
            verify(generatedRepo, org.mockito.Mockito.atLeastOnce()).save(captor.capture());
            List<GeneratedAppointment> generated = captor.getAllValues();

            assertEquals(LocalDateTime.of(2026, 3, 9, 11, 0), generated.get(0).getScheduledDateTime());
            assertEquals(LocalDateTime.of(2026, 3, 16, 11, 0), generated.get(1).getScheduledDateTime());
            assertTrue(generated.stream().allMatch(ga ->
                    ga.getScheduledDateTime().getDayOfWeek() == DayOfWeek.MONDAY
                            && ga.getScheduledDateTime().toLocalTime().equals(newHour)
            ));
        }

        @Test
        @DisplayName("Agendamento semanal às segundas editado no sábado não deve cair no fim de semana e deve começar na próxima segunda")
        void shouldNotShiftToWeekendWhenWeeklyMondayRuleIsEditedOnSaturday() {
            // Sábado, 07/03/2026 às 10:00 (America/Sao_Paulo = UTC-3 -> 13:00:00Z)
            AppointmentApplicationServiceImpl saturdayService = serviceWithClock(
                    Clock.fixed(Instant.parse("2026-03-07T13:00:00Z"), ZONE));

            LocalDate oldInitialDate = LocalDate.of(2026, 1, 5); // Segunda
            LocalDate expectedNextMonday = LocalDate.of(2026, 3, 9); // Próxima segunda após sábado 07/03
            LocalTime newHour = LocalTime.of(10, 30);

            HealthProfessional mondayMorningOnly = createProfessionalWithSingleAvailability(Day.SEGUNDA, Shift.MANHA);
            Appointment current = createRule(mondayMorningOnly, oldInitialDate, 7, LocalTime.of(9, 0));

            stubRuleVersioningPersistence(current);
            stubPatientGraph();

            UpdateAppointmentDTO dto = new UpdateAppointmentDTO(
                    PROFESSIONAL_ID,
                    REGISTRY_ID,
                    7,
                    oldInitialDate,
                    newHour,
                    null
            );

            AppointmentResponseDTO response = saturdayService.update(APPOINTMENT_ID, dto);

            assertEquals(expectedNextMonday, response.initialDate());
            verify(generatedRepo).deleteFutureByAppointmentId(APPOINTMENT_ID, expectedNextMonday.atStartOfDay());

            ArgumentCaptor<GeneratedAppointment> captor = ArgumentCaptor.forClass(GeneratedAppointment.class);
            verify(generatedRepo, org.mockito.Mockito.atLeastOnce()).save(captor.capture());
            assertTrue(captor.getAllValues().stream().allMatch(ga ->
                    ga.getScheduledDateTime().getDayOfWeek() == DayOfWeek.MONDAY
            ));
        }

        @Test
        @DisplayName("Agendamento quinzenal (14 dias) editado numa quarta deve manter o intervalo original e começar na próxima ocorrência da série")
        void shouldPreserveBiweeklyCadenceWhenEditedOnDifferentWeekday() {
            // Quarta-feira, 04/03/2026 às 10:00
            AppointmentApplicationServiceImpl wednesdayService = serviceWithClock(
                    Clock.fixed(Instant.parse("2026-03-04T13:00:00Z"), ZONE));

            // Série quinzenal original: 05/01, 19/01, 02/02, 16/02, 02/03, 16/03, 30/03...
            LocalDate oldInitialDate = LocalDate.of(2026, 1, 5); // Segunda
            LocalDate expectedNextOccurrence = LocalDate.of(2026, 3, 16); // Segunda da quinzena
            LocalTime newHour = LocalTime.of(14, 0);

            Appointment current = createRule(oldInitialDate, 14, LocalTime.of(9, 0));
            stubRuleVersioningPersistence(current);
            stubPatientGraph();

            UpdateAppointmentDTO dto = new UpdateAppointmentDTO(
                    PROFESSIONAL_ID,
                    REGISTRY_ID,
                    14,
                    oldInitialDate,
                    newHour,
                    null
            );

            AppointmentResponseDTO response = wednesdayService.update(APPOINTMENT_ID, dto);

            assertEquals(expectedNextOccurrence, response.initialDate());
            assertEquals(expectedNextOccurrence.minusDays(1), current.getEndDate());
            verify(generatedRepo).deleteFutureByAppointmentId(APPOINTMENT_ID, expectedNextOccurrence.atStartOfDay());

            ArgumentCaptor<GeneratedAppointment> captor = ArgumentCaptor.forClass(GeneratedAppointment.class);
            verify(generatedRepo, org.mockito.Mockito.atLeastOnce()).save(captor.capture());
            List<GeneratedAppointment> generated = captor.getAllValues();

            assertEquals(LocalDateTime.of(2026, 3, 16, 14, 0), generated.get(0).getScheduledDateTime());
            assertEquals(LocalDateTime.of(2026, 3, 30, 14, 0), generated.get(1).getScheduledDateTime());
            assertEquals(LocalDateTime.of(2026, 4, 13, 14, 0), generated.get(2).getScheduledDateTime());
        }

        @Test
        @DisplayName("Agendamento mensal (30 dias) editado em outro dia deve começar na próxima ocorrência mensal da série")
        void shouldPreserveMonthlyCadenceWhenEditedOnDifferentDay() {
            // Quarta-feira, 04/03/2026 às 10:00
            AppointmentApplicationServiceImpl wednesdayService = serviceWithClock(
                    Clock.fixed(Instant.parse("2026-03-04T13:00:00Z"), ZONE));

            // Série mensal original: 09/01 (sexta), 09/02 (segunda), 09/03 (segunda), 09/04 (quinta)...
            LocalDate oldInitialDate = LocalDate.of(2026, 1, 9);
            LocalDate expectedNextOccurrence = LocalDate.of(2026, 3, 9);
            LocalTime newHour = LocalTime.of(10, 0);

            Appointment current = createRule(oldInitialDate, 30, LocalTime.of(9, 0));
            stubRuleVersioningPersistence(current);
            stubPatientGraph();

            UpdateAppointmentDTO dto = new UpdateAppointmentDTO(
                    PROFESSIONAL_ID,
                    REGISTRY_ID,
                    30,
                    oldInitialDate,
                    newHour,
                    null
            );

            AppointmentResponseDTO response = wednesdayService.update(APPOINTMENT_ID, dto);

            assertEquals(expectedNextOccurrence, response.initialDate());
            assertEquals(expectedNextOccurrence.minusDays(1), current.getEndDate());
            verify(generatedRepo).deleteFutureByAppointmentId(APPOINTMENT_ID, expectedNextOccurrence.atStartOfDay());
        }

        @Test
        @DisplayName("Deve validar a disponibilidade do profissional para a data efetiva da nova regra e não para a data inicial original")
        void shouldValidateProfessionalAvailabilityAgainstEffectiveStartDateRatherThanOriginalInitialDate() {
            // Quarta-feira, 04/03/2026 às 10:00
            AppointmentApplicationServiceImpl wednesdayService = serviceWithClock(
                    Clock.fixed(Instant.parse("2026-03-04T13:00:00Z"), ZONE));

            // Regra mensal iniciada numa sexta (09/01/2026), mas a próxima ocorrência (09/03/2026) cai numa segunda
            LocalDate oldInitialDate = LocalDate.of(2026, 1, 9); // Sexta
            HealthProfessional fridayOnlyProfessional = createProfessionalWithSingleAvailability(Day.SEXTA, Shift.MANHA);
            Appointment current = createRule(fridayOnlyProfessional, oldInitialDate, 30, LocalTime.of(9, 0));

            when(appointmentRepo.findById(APPOINTMENT_ID)).thenReturn(Optional.of(current));

            UpdateAppointmentDTO dto = new UpdateAppointmentDTO(
                    PROFESSIONAL_ID,
                    REGISTRY_ID,
                    30,
                    oldInitialDate,
                    LocalTime.of(10, 0),
                    null
            );

            assertThrows(ProfessionalUnavailableException.class, () -> wednesdayService.update(APPOINTMENT_ID, dto));
            verify(generatedRepo, never()).deleteFutureByAppointmentId(any(), any());
        }
    }
}
