package br.org.apae.api.appointment.application.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import br.org.apae.api.appointment.domain.exceptions.AbsenceAlreadyRegisteredException;
import br.org.apae.api.appointment.domain.exceptions.AbsenceNotFoundException;
import br.org.apae.api.appointment.domain.exceptions.AppointmentNotFoundException;
import br.org.apae.api.appointment.domain.model.Absence;
import br.org.apae.api.appointment.domain.model.GeneratedAppointment;
import br.org.apae.api.appointment.domain.repository.AbsenceRepository;
import br.org.apae.api.appointment.domain.repository.GeneratedAppointmentRepository;
import br.org.apae.api.appointment.mapper.AbsenceMapper;
import br.org.apae.api.common.dto.appointment.request.absence.CreateAbsenceDTO;
import br.org.apae.api.common.dto.appointment.response.absence.AbsenceResponseDTO;
import br.org.apae.api.common.dto.appointment.response.absence.JustifyAbsenceDTO;

@ExtendWith(MockitoExtension.class)
@DisplayName("AbsenceApplicationServiceImpl - Registro, consulta e justificativa de faltas")
class AbsenceApplicationServiceImplTest {

    private static final UUID ABSENCE_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");
    private static final UUID SECOND_ABSENCE_ID = UUID.fromString("22222222-3333-4444-5555-666666666666");
    private static final UUID GENERATED_APPOINTMENT_ID = UUID.fromString("66666666-7777-8888-9999-aaaaaaaaaaaa");
    private static final UUID PATIENT_ID = UUID.fromString("bbbbbbbb-cccc-dddd-eeee-ffffffffffff");
    private static final UUID PROFESSIONAL_ID = UUID.fromString("12345678-1234-1234-1234-123456789012");

    private static final LocalDate ABSENCE_DATE = LocalDate.of(2026, 3, 17);
    private static final LocalDateTime SCHEDULED_DATE_TIME = LocalDateTime.of(2026, 3, 17, 14, 0);
    private static final LocalDate OVERRIDDEN_DATE = LocalDate.of(2026, 3, 20);
    private static final LocalDateTime OVERRIDDEN_DATE_TIME = LocalDateTime.of(2026, 3, 20, 10, 0);

    private static final String REGISTER_JUSTIFICATION = "Motivo informado no registro";
    private static final String REGISTER_DOCUMENT_ID = "doc-registro-123";
    private static final String JUSTIFY_TEXT = "Atestado médico entregue pela família";
    private static final String JUSTIFY_DOCUMENT_ID = "doc-justificativa-456";

    @Mock
    private GeneratedAppointmentRepository generatedRepo;

    @Mock
    private AbsenceRepository absenceRepo;

    @Mock
    private AbsenceMapper absenceMapper;

    @InjectMocks
    private AbsenceApplicationServiceImpl absenceApplicationService;

    @Nested
    @DisplayName("Registro de falta (register)")
    class RegisterTests {

        @Test
        @DisplayName("Deve vincular agendamento, marcar como não realizado e não cancelado, salvar entidades e retornar resposta")
        void shouldRegisterAbsenceUpdateGeneratedAppointmentAndReturnResponse() {
            GeneratedAppointment generatedAppointment = createGeneratedAppointment(SCHEDULED_DATE_TIME, null);
            generatedAppointment.setPerformed(true);
            generatedAppointment.setCancelled(true);
            CreateAbsenceDTO dto = new CreateAbsenceDTO(
                    GENERATED_APPOINTMENT_ID, ABSENCE_DATE, false, REGISTER_JUSTIFICATION, REGISTER_DOCUMENT_ID);
            Absence mappedAbsence = createAbsence(null, null, ABSENCE_DATE, false, REGISTER_JUSTIFICATION,
                    REGISTER_DOCUMENT_ID);
            Absence persistedAbsence = createAbsence(ABSENCE_ID, generatedAppointment, ABSENCE_DATE, false,
                    REGISTER_JUSTIFICATION, REGISTER_DOCUMENT_ID);
            AbsenceResponseDTO expectedResponse = createResponse(ABSENCE_ID);

            when(generatedRepo.findById(GENERATED_APPOINTMENT_ID)).thenReturn(Optional.of(generatedAppointment));
            when(absenceRepo.findByGeneratedAppointmentId(GENERATED_APPOINTMENT_ID)).thenReturn(Optional.empty());
            when(absenceMapper.toEntity(dto)).thenReturn(mappedAbsence);
            when(generatedRepo.save(any(GeneratedAppointment.class))).thenReturn(generatedAppointment);
            when(absenceRepo.save(any(Absence.class))).thenReturn(persistedAbsence);
            when(absenceMapper.toAbsenceResponse(persistedAbsence)).thenReturn(expectedResponse);

            AbsenceResponseDTO result = absenceApplicationService.register(dto);

            ArgumentCaptor<GeneratedAppointment> appointmentCaptor = ArgumentCaptor.forClass(GeneratedAppointment.class);
            verify(generatedRepo).save(appointmentCaptor.capture());
            GeneratedAppointment savedAppointment = appointmentCaptor.getValue();
            assertSame(generatedAppointment, savedAppointment);
            assertEquals(GENERATED_APPOINTMENT_ID, savedAppointment.getId());
            assertFalse(savedAppointment.getPerformed());
            assertFalse(savedAppointment.getCancelled());

            ArgumentCaptor<Absence> absenceCaptor = ArgumentCaptor.forClass(Absence.class);
            verify(absenceRepo).save(absenceCaptor.capture());
            Absence savedAbsence = absenceCaptor.getValue();
            assertSame(mappedAbsence, savedAbsence);
            assertSame(generatedAppointment, savedAbsence.getGeneratedAppointment());
            assertEquals(dto.absenceDate(), savedAbsence.getAbsenceDate());
            assertEquals(Boolean.FALSE, savedAbsence.getIsJustified());
            assertEquals(dto.justification(), savedAbsence.getJustification());
            assertEquals(dto.justificationDocumentId(), savedAbsence.getJustificationDocumentId());
            assertFalse(savedAbsence.getNotified());

            verify(absenceMapper).toEntity(dto);
            verify(absenceMapper).toAbsenceResponse(persistedAbsence);
            assertSame(expectedResponse, result);
        }

        @Test
        @DisplayName("Deve aceitar a data da falta igual à data sobrescrita do agendamento gerado")
        void shouldRegisterAbsenceUsingOverriddenDateTimeAsEffectiveDate() {
            GeneratedAppointment generatedAppointment = createGeneratedAppointment(SCHEDULED_DATE_TIME,
                    OVERRIDDEN_DATE_TIME);
            generatedAppointment.setPerformed(true);
            generatedAppointment.setCancelled(true);
            CreateAbsenceDTO dto = new CreateAbsenceDTO(
                    GENERATED_APPOINTMENT_ID, OVERRIDDEN_DATE, false, REGISTER_JUSTIFICATION, REGISTER_DOCUMENT_ID);
            Absence mappedAbsence = createAbsence(null, null, OVERRIDDEN_DATE, false, REGISTER_JUSTIFICATION,
                    REGISTER_DOCUMENT_ID);
            Absence persistedAbsence = createAbsence(ABSENCE_ID, generatedAppointment, OVERRIDDEN_DATE, false,
                    REGISTER_JUSTIFICATION, REGISTER_DOCUMENT_ID);
            AbsenceResponseDTO expectedResponse = createResponse(ABSENCE_ID);

            when(generatedRepo.findById(GENERATED_APPOINTMENT_ID)).thenReturn(Optional.of(generatedAppointment));
            when(absenceRepo.findByGeneratedAppointmentId(GENERATED_APPOINTMENT_ID)).thenReturn(Optional.empty());
            when(absenceMapper.toEntity(dto)).thenReturn(mappedAbsence);
            when(generatedRepo.save(any(GeneratedAppointment.class))).thenReturn(generatedAppointment);
            when(absenceRepo.save(any(Absence.class))).thenReturn(persistedAbsence);
            when(absenceMapper.toAbsenceResponse(persistedAbsence)).thenReturn(expectedResponse);

            AbsenceResponseDTO result = absenceApplicationService.register(dto);

            ArgumentCaptor<GeneratedAppointment> appointmentCaptor = ArgumentCaptor.forClass(GeneratedAppointment.class);
            verify(generatedRepo).save(appointmentCaptor.capture());
            GeneratedAppointment savedAppointment = appointmentCaptor.getValue();
            assertFalse(savedAppointment.getPerformed());
            assertFalse(savedAppointment.getCancelled());

            ArgumentCaptor<Absence> absenceCaptor = ArgumentCaptor.forClass(Absence.class);
            verify(absenceRepo).save(absenceCaptor.capture());
            Absence savedAbsence = absenceCaptor.getValue();
            assertSame(generatedAppointment, savedAbsence.getGeneratedAppointment());
            assertEquals(OVERRIDDEN_DATE, savedAbsence.getAbsenceDate());
            assertSame(expectedResponse, result);
        }

        @Test
        @DisplayName("Deve lançar AppointmentNotFoundException sem salvar quando o agendamento gerado não existir")
        void shouldThrowAppointmentNotFoundExceptionWhenGeneratedAppointmentDoesNotExist() {
            CreateAbsenceDTO dto = new CreateAbsenceDTO(
                    GENERATED_APPOINTMENT_ID, ABSENCE_DATE, false, REGISTER_JUSTIFICATION, REGISTER_DOCUMENT_ID);
            when(generatedRepo.findById(GENERATED_APPOINTMENT_ID)).thenReturn(Optional.empty());

            AppointmentNotFoundException exception = assertThrows(AppointmentNotFoundException.class,
                    () -> absenceApplicationService.register(dto));

            assertEquals("Agendamento não encontrado.", exception.getMessage());
            verify(generatedRepo).findById(GENERATED_APPOINTMENT_ID);
            verify(absenceRepo, never()).findByGeneratedAppointmentId(any(UUID.class));
            assertNothingSaved();
            verifyNoInteractions(absenceMapper);
        }

        @Test
        @DisplayName("Deve lançar AbsenceAlreadyRegisteredException sem salvar quando já existir falta para o agendamento gerado")
        void shouldThrowAbsenceAlreadyRegisteredExceptionWhenAbsenceIsAlreadyRegisteredForGeneratedAppointment() {
            GeneratedAppointment generatedAppointment = createGeneratedAppointment(SCHEDULED_DATE_TIME, null);
            Absence existingAbsence = createAbsence(ABSENCE_ID, generatedAppointment, ABSENCE_DATE, false,
                    REGISTER_JUSTIFICATION, REGISTER_DOCUMENT_ID);
            CreateAbsenceDTO dto = new CreateAbsenceDTO(
                    GENERATED_APPOINTMENT_ID, ABSENCE_DATE, false, REGISTER_JUSTIFICATION, REGISTER_DOCUMENT_ID);
            when(generatedRepo.findById(GENERATED_APPOINTMENT_ID)).thenReturn(Optional.of(generatedAppointment));
            when(absenceRepo.findByGeneratedAppointmentId(GENERATED_APPOINTMENT_ID))
                    .thenReturn(Optional.of(existingAbsence));

            AbsenceAlreadyRegisteredException exception = assertThrows(AbsenceAlreadyRegisteredException.class,
                    () -> absenceApplicationService.register(dto));

            assertEquals("Já existe uma falta registrada para o agendamento gerado de ID: "
                    + GENERATED_APPOINTMENT_ID, exception.getMessage());
            assertNothingSaved();
            verifyNoInteractions(absenceMapper);
        }

        @Test
        @DisplayName("Deve lançar IllegalArgumentException sem salvar quando a data da falta for diferente da data efetiva do agendamento")
        void shouldThrowIllegalArgumentExceptionWhenAbsenceDateDiffersFromEffectiveAppointmentDate() {
            GeneratedAppointment generatedAppointment = createGeneratedAppointment(SCHEDULED_DATE_TIME, null);
            CreateAbsenceDTO dto = new CreateAbsenceDTO(
                    GENERATED_APPOINTMENT_ID, LocalDate.of(2026, 3, 18), false, REGISTER_JUSTIFICATION,
                    REGISTER_DOCUMENT_ID);
            when(generatedRepo.findById(GENERATED_APPOINTMENT_ID)).thenReturn(Optional.of(generatedAppointment));
            when(absenceRepo.findByGeneratedAppointmentId(GENERATED_APPOINTMENT_ID)).thenReturn(Optional.empty());

            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                    () -> absenceApplicationService.register(dto));

            assertEquals("A data da falta deve ser igual à data efetiva do agendamento gerado: 2026-03-17",
                    exception.getMessage());
            assertNothingSaved();
            verifyNoInteractions(absenceMapper);
        }

        @Test
        @DisplayName("Deve recusar data igual à agendada originalmente quando houver data sobrescrita diferente")
        void shouldThrowIllegalArgumentExceptionWhenAbsenceDateMatchesScheduledDateInsteadOfOverriddenDate() {
            GeneratedAppointment generatedAppointment = createGeneratedAppointment(SCHEDULED_DATE_TIME,
                    OVERRIDDEN_DATE_TIME);
            CreateAbsenceDTO dto = new CreateAbsenceDTO(
                    GENERATED_APPOINTMENT_ID, ABSENCE_DATE, false, REGISTER_JUSTIFICATION, REGISTER_DOCUMENT_ID);
            when(generatedRepo.findById(GENERATED_APPOINTMENT_ID)).thenReturn(Optional.of(generatedAppointment));
            when(absenceRepo.findByGeneratedAppointmentId(GENERATED_APPOINTMENT_ID)).thenReturn(Optional.empty());

            IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                    () -> absenceApplicationService.register(dto));

            assertEquals("A data da falta deve ser igual à data efetiva do agendamento gerado: 2026-03-20",
                    exception.getMessage());
            assertNothingSaved();
            verifyNoInteractions(absenceMapper);
        }
    }

    @Nested
    @DisplayName("Justificativa de falta (justify)")
    class JustifyTests {

        @Test
        @DisplayName("Deve marcar a falta como justificada, gravar texto e documento, salvar e retornar resposta")
        void shouldJustifyAbsenceSaveUpdatedEntityAndReturnResponse() {
            GeneratedAppointment generatedAppointment = createGeneratedAppointment(SCHEDULED_DATE_TIME, null);
            Absence existingAbsence = createAbsence(ABSENCE_ID, generatedAppointment, ABSENCE_DATE, false, null, null);
            JustifyAbsenceDTO dto = new JustifyAbsenceDTO(JUSTIFY_TEXT, JUSTIFY_DOCUMENT_ID);
            Absence persistedAbsence = createAbsence(ABSENCE_ID, generatedAppointment, ABSENCE_DATE, true,
                    JUSTIFY_TEXT, JUSTIFY_DOCUMENT_ID);
            AbsenceResponseDTO expectedResponse = createResponse(ABSENCE_ID);

            when(absenceRepo.findById(ABSENCE_ID)).thenReturn(Optional.of(existingAbsence));
            when(absenceRepo.save(any(Absence.class))).thenReturn(persistedAbsence);
            when(absenceMapper.toAbsenceResponse(persistedAbsence)).thenReturn(expectedResponse);

            AbsenceResponseDTO result = absenceApplicationService.justify(ABSENCE_ID, dto);

            ArgumentCaptor<Absence> absenceCaptor = ArgumentCaptor.forClass(Absence.class);
            verify(absenceRepo).save(absenceCaptor.capture());
            Absence savedAbsence = absenceCaptor.getValue();
            assertSame(existingAbsence, savedAbsence);
            assertEquals(Boolean.TRUE, savedAbsence.getIsJustified());
            assertEquals(dto.justification(), savedAbsence.getJustification());
            assertEquals(dto.justificationDocumentId(), savedAbsence.getJustificationDocumentId());
            verify(absenceMapper).toAbsenceResponse(persistedAbsence);
            assertSame(expectedResponse, result);
        }

        @Test
        @DisplayName("Deve justificar a falta mantendo documento nulo quando nenhum documento for informado")
        void shouldJustifyAbsenceWithNullDocumentId() {
            GeneratedAppointment generatedAppointment = createGeneratedAppointment(SCHEDULED_DATE_TIME, null);
            Absence existingAbsence = createAbsence(ABSENCE_ID, generatedAppointment, ABSENCE_DATE, false, null,
                    "doc-anterior");
            JustifyAbsenceDTO dto = new JustifyAbsenceDTO("Justificativa verbal validada", null);
            Absence persistedAbsence = createAbsence(ABSENCE_ID, generatedAppointment, ABSENCE_DATE, true,
                    "Justificativa verbal validada", null);
            AbsenceResponseDTO expectedResponse = createResponse(ABSENCE_ID);

            when(absenceRepo.findById(ABSENCE_ID)).thenReturn(Optional.of(existingAbsence));
            when(absenceRepo.save(any(Absence.class))).thenReturn(persistedAbsence);
            when(absenceMapper.toAbsenceResponse(persistedAbsence)).thenReturn(expectedResponse);

            AbsenceResponseDTO result = absenceApplicationService.justify(ABSENCE_ID, dto);

            ArgumentCaptor<Absence> absenceCaptor = ArgumentCaptor.forClass(Absence.class);
            verify(absenceRepo).save(absenceCaptor.capture());
            Absence savedAbsence = absenceCaptor.getValue();
            assertEquals(Boolean.TRUE, savedAbsence.getIsJustified());
            assertEquals(dto.justification(), savedAbsence.getJustification());
            assertNull(savedAbsence.getJustificationDocumentId());
            assertSame(expectedResponse, result);
        }

        @Test
        @DisplayName("Deve lançar AbsenceNotFoundException sem salvar quando a falta não existir")
        void shouldThrowAbsenceNotFoundExceptionWhenAbsenceDoesNotExist() {
            JustifyAbsenceDTO dto = new JustifyAbsenceDTO(JUSTIFY_TEXT, JUSTIFY_DOCUMENT_ID);
            when(absenceRepo.findById(ABSENCE_ID)).thenReturn(Optional.empty());

            AbsenceNotFoundException exception = assertThrows(AbsenceNotFoundException.class,
                    () -> absenceApplicationService.justify(ABSENCE_ID, dto));

            assertEquals("Falta não encontrada.", exception.getMessage());
            verify(absenceRepo).findById(ABSENCE_ID);
            verify(absenceRepo, never()).save(any(Absence.class));
            verifyNoInteractions(absenceMapper);
        }
    }

    @Nested
    @DisplayName("Consulta de faltas com filtros (findAllByFilters)")
    class FindAllByFiltersTests {

        @Test
        @DisplayName("Deve repassar os filtros e a paginação ao repositório e retornar página mapeada preservando conteúdo e totais")
        void shouldForwardFiltersAndPageableAndReturnMappedPageWithTotals() {
            Pageable pageable = PageRequest.of(1, 5);
            GeneratedAppointment generatedAppointment = createGeneratedAppointment(SCHEDULED_DATE_TIME, null);
            Absence absence1 = createAbsence(ABSENCE_ID, generatedAppointment, ABSENCE_DATE, false, null, null);
            Absence absence2 = createAbsence(SECOND_ABSENCE_ID, generatedAppointment, ABSENCE_DATE, false, null, null);
            AbsenceResponseDTO response1 = createResponse(ABSENCE_ID);
            AbsenceResponseDTO response2 = createResponse(SECOND_ABSENCE_ID);
            Page<Absence> entityPage = new PageImpl<>(List.of(absence1, absence2), pageable, 12);

            when(absenceRepo.findByFilters(GENERATED_APPOINTMENT_ID, PATIENT_ID, PROFESSIONAL_ID, pageable))
                    .thenReturn(entityPage);
            when(absenceMapper.toAbsenceResponse(absence1)).thenReturn(response1);
            when(absenceMapper.toAbsenceResponse(absence2)).thenReturn(response2);

            Page<AbsenceResponseDTO> result = absenceApplicationService.findAllByFilters(
                    GENERATED_APPOINTMENT_ID, PATIENT_ID, PROFESSIONAL_ID, pageable);

            verify(absenceRepo).findByFilters(GENERATED_APPOINTMENT_ID, PATIENT_ID, PROFESSIONAL_ID, pageable);
            verify(absenceMapper).toAbsenceResponse(absence1);
            verify(absenceMapper).toAbsenceResponse(absence2);
            assertEquals(List.of(response1, response2), result.getContent());
            assertEquals(2, result.getNumberOfElements());
            assertEquals(12, result.getTotalElements());
            assertEquals(3, result.getTotalPages());
            assertEquals(1, result.getNumber());
            assertEquals(5, result.getSize());
        }

        @Test
        @DisplayName("Deve repassar filtros nulos e retornar página vazia preservando paginação quando não houver faltas")
        void shouldForwardNullFiltersAndReturnEmptyPagePreservingPagination() {
            Pageable pageable = PageRequest.of(0, 10);
            when(absenceRepo.findByFilters(null, null, null, pageable)).thenReturn(Page.empty(pageable));

            Page<AbsenceResponseDTO> result = absenceApplicationService.findAllByFilters(null, null, null, pageable);

            verify(absenceRepo).findByFilters(null, null, null, pageable);
            verifyNoInteractions(absenceMapper);
            assertTrue(result.isEmpty());
            assertEquals(0, result.getTotalElements());
            assertEquals(0, result.getNumber());
            assertEquals(10, result.getSize());
        }
    }

    private GeneratedAppointment createGeneratedAppointment(
            LocalDateTime scheduledDateTime, LocalDateTime overriddenDateTime) {
        GeneratedAppointment generatedAppointment = new GeneratedAppointment();
        generatedAppointment.setId(GENERATED_APPOINTMENT_ID);
        generatedAppointment.setScheduledDateTime(scheduledDateTime);
        generatedAppointment.setOverriddenDateTime(overriddenDateTime);
        return generatedAppointment;
    }

    private Absence createAbsence(
            UUID id,
            GeneratedAppointment generatedAppointment,
            LocalDate absenceDate,
            Boolean isJustified,
            String justification,
            String justificationDocumentId) {
        Absence absence = new Absence();
        absence.setId(id);
        absence.setGeneratedAppointment(generatedAppointment);
        absence.setAbsenceDate(absenceDate);
        absence.setIsJustified(isJustified);
        absence.setJustification(justification);
        absence.setJustificationDocumentId(justificationDocumentId);
        absence.setNotified(false);
        return absence;
    }

    private AbsenceResponseDTO createResponse(UUID id) {
        return new AbsenceResponseDTO(
                id, GENERATED_APPOINTMENT_ID, PATIENT_ID, PROFESSIONAL_ID, ABSENCE_DATE, null, false, false, null);
    }

    private void assertNothingSaved() {
        verify(generatedRepo, never()).save(any(GeneratedAppointment.class));
        verify(absenceRepo, never()).save(any(Absence.class));
    }
}
