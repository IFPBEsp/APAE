package br.org.apae.api.controllers.appointment;

import br.org.apae.api.appointment.application.interfaces.AppointmentApplicationService;
import br.org.apae.api.appointment.domain.exceptions.AppointmentAlreadyCancelledException;
import br.org.apae.api.appointment.domain.exceptions.AppointmentInactiveException;
import br.org.apae.api.appointment.domain.exceptions.AppointmentNotFoundException;
import br.org.apae.api.appointment.domain.exceptions.AppointmentConflictException;
import br.org.apae.api.appointment.domain.exceptions.AppointmentStateConflictException;
import br.org.apae.api.appointment.domain.exceptions.ProfessionalUnavailableException;
import br.org.apae.api.auth.application.internal.UserService;
import br.org.apae.api.auth.infrastructure.security.JwtProvider;
import br.org.apae.api.auth.infrastructure.security.RestAccessDeniedHandler;
import br.org.apae.api.auth.infrastructure.security.RestAuthenticationEntryPoint;
import br.org.apae.api.common.dto.appointment.request.appointment.*;
import br.org.apae.api.common.dto.appointment.response.appointment.AnnualRegistryResponseDTO;
import br.org.apae.api.common.dto.appointment.response.appointment.AppointmentCountsResponseDTO;
import br.org.apae.api.common.dto.appointment.response.appointment.AppointmentResponseDTO;
import br.org.apae.api.common.dto.appointment.response.appointment.GeneratedAppointmentResponseDTO;
import br.org.apae.api.common.dto.appointment.response.appointment.TodayAppointmentsResponseDTO;
import br.org.apae.api.common.dto.patient.response.patient.PatientResponseDTO;
import br.org.apae.api.common.dto.professional.response.HealthProfessionalResponseDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({ AppointmentControllerImpl.class })
class AppointmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AppointmentApplicationService service;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private JwtProvider jwtProvider;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private RestAuthenticationEntryPoint restAuthenticationEntryPoint;

    @MockitoBean
    private RestAccessDeniedHandler restAccessDeniedHandler;

    private static final String URI = "/appointments";
    private static final String URI_WITH_ID = URI + "/{id}";
    private static final String GENERATED_URI_WITH_ID = URI + "/generated/{id}";

    private AppointmentResponseDTO createAppointmentDTO(UUID id) {
        return new AppointmentResponseDTO(
                id, mock(HealthProfessionalResponseDTO.class), mock(AnnualRegistryResponseDTO.class),
                7, LocalDate.now(), LocalDate.of(2026, 12, 31),
                LocalTime.now().withNano(0), true, LocalDateTime.now().withNano(0), null, null
        );
    }

    @Nested
    @DisplayName("Cenários de Criação de Agendamentos (POST /appointments)")
    class Criacao {

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve criar agendamento com sucesso (201)")
        void shouldCreateAppointmentSuccessfully() throws Exception {
            var payload = new CreateAppointmentDTO(UUID.randomUUID(), UUID.randomUUID(), 7, LocalDate.now(), LocalTime.now());

            mockMvc.perform(post(URI).content(objectMapper.writeValueAsString(payload))
                    .contentType(MediaType.APPLICATION_JSON).with(csrf()))
                    .andExpect(status().isCreated());
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve retornar 400 para frequência não permitida")
        void shouldRejectUnsupportedFrequency() throws Exception {
            var payload = new CreateAppointmentDTO(UUID.randomUUID(), UUID.randomUUID(), 3,
                    LocalDate.now().plusDays(1), LocalTime.of(10, 0));
            doThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A nova frequência deve ser 7 (semanal), 14 (quinzenal) ou 30 (mensal)."))
                    .when(service).create(payload);

            mockMvc.perform(post(URI).content(objectMapper.writeValueAsString(payload))
                            .contentType(MediaType.APPLICATION_JSON).with(csrf()))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve retornar BadRequest (400) ao tentar criar agendamento sem ID do profissional")
        void shouldReturnBadRequestWhenProfessionalIdIsNull() throws Exception {
            var payload = new CreateAppointmentDTO(UUID.randomUUID(), null, 7, LocalDate.now().plusDays(1), LocalTime.now());

            mockMvc.perform(post(URI).content(objectMapper.writeValueAsString(payload))
                    .contentType(MediaType.APPLICATION_JSON).with(csrf()))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve retornar BadRequest (400) ao tentar criar agendamento sem ID do paciente")
        void shouldReturnBadRequestWhenPatientIdIsNull() throws Exception {
            var payload = new CreateAppointmentDTO(UUID.randomUUID(), null, 7, LocalDate.now().plusDays(1), LocalTime.now());

            mockMvc.perform(post(URI).content(objectMapper.writeValueAsString(payload))
                    .contentType(MediaType.APPLICATION_JSON).with(csrf()))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve retornar BadRequest (400) com frequência inválida (nula, zero ou negativa)")
        void shouldReturnBadRequestWhenFrequencyIsInvalid() throws Exception {
            // Zero
            var payloadZero = new CreateAppointmentDTO(UUID.randomUUID(), UUID.randomUUID(), 0, LocalDate.now().plusDays(1), LocalTime.now());
            mockMvc.perform(post(URI).content(objectMapper.writeValueAsString(payloadZero))
                    .contentType(MediaType.APPLICATION_JSON).with(csrf())).andExpect(status().isBadRequest());

            // Negativa
            var payloadNeg = new CreateAppointmentDTO(UUID.randomUUID(), UUID.randomUUID(), -5, LocalDate.now().plusDays(1), LocalTime.now());
            mockMvc.perform(post(URI).content(objectMapper.writeValueAsString(payloadNeg))
                    .contentType(MediaType.APPLICATION_JSON).with(csrf())).andExpect(status().isBadRequest());

            // Nula
            var payloadNull = new CreateAppointmentDTO(UUID.randomUUID(), UUID.randomUUID(), null, LocalDate.now().plusDays(1), LocalTime.now());
            mockMvc.perform(post(URI).content(objectMapper.writeValueAsString(payloadNull))
                    .contentType(MediaType.APPLICATION_JSON).with(csrf())).andExpect(status().isBadRequest());
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve retornar BadRequest (400) com data/hora inválidas")
        void shouldReturnBadRequestWhenDatesOrTimeAreInvalid() throws Exception {
            // Data inicial nula
            var payloadNullDate = new CreateAppointmentDTO(UUID.randomUUID(), UUID.randomUUID(), 7, null, LocalTime.now());
            mockMvc.perform(post(URI).content(objectMapper.writeValueAsString(payloadNullDate))
                    .contentType(MediaType.APPLICATION_JSON).with(csrf())).andExpect(status().isBadRequest());

            // Data no passado
            var payloadPastDate = new CreateAppointmentDTO(UUID.randomUUID(), UUID.randomUUID(), 7, LocalDate.now().minusDays(1), LocalTime.now());
            mockMvc.perform(post(URI).content(objectMapper.writeValueAsString(payloadPastDate))
                    .contentType(MediaType.APPLICATION_JSON).with(csrf())).andExpect(status().isBadRequest());

            // Horário nulo
            var payloadNullTime = new CreateAppointmentDTO(UUID.randomUUID(), UUID.randomUUID(), 7, LocalDate.now().plusDays(1), null);
            mockMvc.perform(post(URI).content(objectMapper.writeValueAsString(payloadNullTime))
                    .contentType(MediaType.APPLICATION_JSON).with(csrf())).andExpect(status().isBadRequest());
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve retornar BadRequest (400) ao tentar criar agendamento sem corpo na requisição")
        void shouldReturnBadRequestWhenCreateBodyIsMissing() throws Exception {
            mockMvc.perform(post(URI).contentType(MediaType.APPLICATION_JSON).with(csrf()))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("Cenários de Buscas e Listagens (GET /appointments)")
    class BuscasEListagens {

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve retornar totais de agendamentos em GET /appointments/counts sem rotear para /{id} (200)")
        void shouldGetAppointmentCountsSuccessfully() throws Exception {
            var counts = new AppointmentCountsResponseDTO(150L, 120L, 30L);

            when(service.getCounts()).thenReturn(counts);

            mockMvc.perform(get(URI + "/counts").contentType(MediaType.APPLICATION_JSON).with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.total").value(150))
                    .andExpect(jsonPath("$.active").value(120))
                    .andExpect(jsonPath("$.inactive").value(30));

            verify(service).getCounts();
            verify(service, never()).findById(any());
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve buscar agendamento por ID com sucesso (200)")
        void shouldGetAppointmentByIdSuccessfully() throws Exception {
            UUID id = UUID.randomUUID();
            AppointmentResponseDTO response = createAppointmentDTO(id);

            when(service.findById(id)).thenReturn(response);

            mockMvc.perform(get(URI_WITH_ID, id).contentType(MediaType.APPLICATION_JSON).with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(response.id().toString()))
                    .andExpect(jsonPath("$.frequencyDays").value(response.frequencyDays()));
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve listar todos os agendamentos paginados com sucesso (200)")
        void shouldGetAllAppointmentsSuccessfully() throws Exception {
            LocalDate date = LocalDate.of(2026, 1, 21);
            LocalTime time = LocalTime.of(10, 30);
            AppointmentResponseDTO response1 = createAppointmentDTO(UUID.randomUUID());
            AppointmentResponseDTO response2 = createAppointmentDTO(UUID.randomUUID());

            Page<AppointmentResponseDTO> page = new PageImpl<>(List.of(response1, response2), PageRequest.of(0, 10), 2);

            when(service.findAll(eq(date), eq(time), any(Pageable.class))).thenReturn(page);

            mockMvc.perform(get(URI).param("date", date.toString())
                    .param("time", time.format(DateTimeFormatter.ISO_LOCAL_TIME))
                    .param("page", "0").param("size", "10").with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content.length()").value(2));
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve listar agendamentos gerados por paciente com sucesso (200)")
        void shouldListGeneratedAppointmentsByPatientSuccessfully() throws Exception {
            UUID patientId = UUID.randomUUID();
            LocalDate start = LocalDate.of(2026, 1, 1);
            LocalDate end = LocalDate.of(2026, 1, 31);

            var response = new GeneratedAppointmentResponseDTO(
                    UUID.randomUUID(), UUID.randomUUID(), LocalDateTime.now().withNano(0), null, false, false, null, patientId, null
            );
            Page<GeneratedAppointmentResponseDTO> page = new PageImpl<>(List.of(response), PageRequest.of(0, 10), 1);

            when(service.listByPatient(eq(patientId), eq(start), eq(end), any(Pageable.class))).thenReturn(page);

            mockMvc.perform(get(URI + "/patient/{patientId}", patientId)
                    .param("start", start.toString()).param("end", end.toString())
                    .param("page", "0").param("size", "10").with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[0].patientId").value(response.patientId().toString()));
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve listar agendamentos gerados por profissional com sucesso (200)")
        void shouldListGeneratedAppointmentsByProfessionalSuccessfully() throws Exception {
            UUID professionalId = UUID.randomUUID();

            var response1 = new GeneratedAppointmentResponseDTO(
                    UUID.randomUUID(), UUID.randomUUID(), LocalDateTime.now().withNano(0), null, false, false, null, UUID.randomUUID(), null
            );
            var response2 = new GeneratedAppointmentResponseDTO(
                    UUID.randomUUID(), UUID.randomUUID(), LocalDateTime.now().withNano(0), null, false, false, null, UUID.randomUUID(), null
            );

            when(service.listGeneratedByProfessional(professionalId)).thenReturn(List.of(response1, response2));

            mockMvc.perform(get(URI + "/professional/{professionalId}/generated", professionalId).with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(2))
                    .andExpect(jsonPath("$[0].id").value(response1.id().toString()))
                    .andExpect(jsonPath("$[0].appointmentId").value(response1.appointmentId().toString()))
                    .andExpect(jsonPath("$[0].patientId").value(response1.patientId().toString()))
                    .andExpect(jsonPath("$[1].id").value(response2.id().toString()))
                    .andExpect(jsonPath("$[1].appointmentId").value(response2.appointmentId().toString()))
                    .andExpect(jsonPath("$[1].patientId").value(response2.patientId().toString()));

            verify(service).listGeneratedByProfessional(professionalId);
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve retornar lista vazia quando profissional não possui agendamentos gerados (200)")
        void shouldReturnEmptyListWhenProfessionalHasNoGeneratedAppointments() throws Exception {
            UUID professionalId = UUID.randomUUID();

            when(service.listGeneratedByProfessional(professionalId)).thenReturn(List.of());

            mockMvc.perform(get(URI + "/professional/{professionalId}/generated", professionalId).with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(content().json("[]"))
                    .andExpect(jsonPath("$.length()").value(0));

            verify(service).listGeneratedByProfessional(professionalId);
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve listar agendamentos do dia atual com sucesso (200)")
        void shouldListTodayAppointmentsSuccessfully() throws Exception {
            LocalDate date = LocalDate.now();
            var response = new TodayAppointmentsResponseDTO(
                    UUID.randomUUID(), mock(PatientResponseDTO.class), mock(HealthProfessionalResponseDTO.class),
                    LocalDateTime.now().withNano(0), null, false, false, null, null, UUID.randomUUID(), false
            );
            Page<TodayAppointmentsResponseDTO> page = new PageImpl<>(List.of(response), PageRequest.of(0, 10), 1);

            when(service.listAppointmentForToday(eq(date), any(Pageable.class))).thenReturn(page);

            mockMvc.perform(get(URI + "/today").param("date", date.toString())
                    .param("page", "0").param("size", "10").with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content.length()").value(1));
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve buscar agendamento do dia por ID com sucesso (200)")
        void shouldGetTodayAppointmentByIdSuccessfully() throws Exception {
            UUID id = UUID.randomUUID();
            var response = new TodayAppointmentsResponseDTO(
                    id, mock(PatientResponseDTO.class), mock(HealthProfessionalResponseDTO.class),
                    LocalDateTime.now().withNano(0), null, false, false, null, LocalDateTime.now().withNano(0), UUID.randomUUID(), false
            );

            when(service.findGeneratedAppointmentById(id)).thenReturn(response);

            mockMvc.perform(get(URI + "/today/{id}", id).contentType(MediaType.APPLICATION_JSON).with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(response.id().toString()));
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve retornar NotFound (404) ao buscar agendamentos inexistentes")
        void shouldReturnNotFoundForMissingAppointments() throws Exception {
            UUID id = UUID.randomUUID();

            when(service.findById(id)).thenThrow(new AppointmentNotFoundException());
            mockMvc.perform(get(URI_WITH_ID, id).with(csrf())).andExpect(status().isNotFound());

            when(service.findGeneratedAppointmentById(id)).thenThrow(new AppointmentNotFoundException());
            mockMvc.perform(get(URI + "/today/{id}", id).with(csrf()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Agendamento não encontrado."));

            when(service.listByPatient(eq(id), any(), any(), any(Pageable.class))).thenThrow(new AppointmentNotFoundException());
            mockMvc.perform(get(URI + "/patient/{patientId}", id)
                    .param("start", LocalDate.now().toString()).param("end", LocalDate.now().toString())
                    .param("page", "0").param("size", "10").with(csrf()))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    @DisplayName("Cenários de Atualizações e Ações de Status (PATCH /appointments)")
    class AtualizacoesEAcoes {

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve atualizar regra de agendamento com sucesso (200)")
        void shouldUpdateAppointmentRuleSuccessfully() throws Exception {
            UUID id = UUID.randomUUID();
            var payload = new UpdateAppointmentDTO(UUID.randomUUID(), UUID.randomUUID(), 14, LocalDate.now().plusDays(1), LocalTime.of(10, 30, 0), LocalDate.now().plusDays(30));
            var response = new AppointmentResponseDTO(id, mock(HealthProfessionalResponseDTO.class), mock(AnnualRegistryResponseDTO.class), payload.frequencyDays(), payload.initialDate(), payload.endDate(), payload.hour(), true, LocalDateTime.now().withNano(0), null, null);

            when(service.update(id, payload)).thenReturn(response);

            mockMvc.perform(patch(URI_WITH_ID, id).contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(payload)).with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(response.id().toString()));
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve aceitar atualização quando initialDate original enviada estiver no passado (200)")
        void shouldAcceptUpdateWhenOriginalInitialDateIsInThePast() throws Exception {
            UUID id = UUID.randomUUID();
            var payload = new UpdateAppointmentDTO(UUID.randomUUID(), UUID.randomUUID(), 7, LocalDate.now().minusMonths(2), LocalTime.of(11, 0, 0), null);
            var response = new AppointmentResponseDTO(id, mock(HealthProfessionalResponseDTO.class), mock(AnnualRegistryResponseDTO.class), payload.frequencyDays(), LocalDate.now(), null, payload.hour(), true, LocalDateTime.now().withNano(0), null, null);

            when(service.update(id, payload)).thenReturn(response);

            mockMvc.perform(patch(URI_WITH_ID, id).contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(payload)).with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(response.id().toString()));
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve reagendar agendamento gerado com sucesso (200)")
        void shouldRescheduleAppointmentSuccessfully() throws Exception {
            UUID id = UUID.randomUUID();
            var payload = new RescheduleGeneratedAppointmentDTO(LocalDateTime.now().plusHours(1).withNano(0));
            var response = new GeneratedAppointmentResponseDTO(id, UUID.randomUUID(), LocalDateTime.now().withNano(0), null, false, false, null, UUID.randomUUID(), LocalDateTime.now().withNano(0));

            when(service.reschedule(id, payload.newDateTime())).thenReturn(response);

            mockMvc.perform(patch(GENERATED_URI_WITH_ID + "/reschedule", id).contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(payload)).with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value(response.id().toString()));
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve marcar agendamento como realizado com sucesso (200)")
        void shouldPerformedAppointmentSuccessfully() throws Exception {
            UUID id = UUID.randomUUID();
            var response = new GeneratedAppointmentResponseDTO(id, UUID.randomUUID(), null, null, true, false, null, UUID.randomUUID(), LocalDateTime.now().withNano(0));

            when(service.markAsPerformed(id)).thenReturn(response);

            mockMvc.perform(patch(GENERATED_URI_WITH_ID + "/performed", id).with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.performed").value(true));
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve cancelar agendamento com sucesso (200)")
        void shouldCancelAppointmentSuccessfully() throws Exception {
            UUID id = UUID.randomUUID();
            var payload = new CancelGeneratedAppointmentDTO("cancel reason");
            var response = new GeneratedAppointmentResponseDTO(id, UUID.randomUUID(), null, null, false, true, payload.reason(), UUID.randomUUID(), LocalDateTime.now().withNano(0));

            when(service.cancel(id, payload.reason())).thenReturn(response);

            mockMvc.perform(patch(GENERATED_URI_WITH_ID + "/cancel", id).contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(payload)).with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.cancelled").value(true));
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve retornar NotFound (404) ao tentar reagendar agendamento inexistente")
        void shouldReturnNotFoundWhenReschedulingNonExistentAppointment() throws Exception {
            UUID id = UUID.randomUUID();
            var payload = new RescheduleGeneratedAppointmentDTO(LocalDateTime.now().plusDays(1));

            when(service.reschedule(any(), any())).thenThrow(new AppointmentNotFoundException());

            mockMvc.perform(patch(GENERATED_URI_WITH_ID + "/reschedule", id).contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(payload)).with(csrf()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Agendamento não encontrado."));
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve retornar NotFound (404) ao tentar marcar atendimento inexistente como realizado")
        void shouldReturnNotFoundWhenMarkingNonExistentAppointmentAsPerformed() throws Exception {
            UUID id = UUID.randomUUID();

            when(service.markAsPerformed(id)).thenThrow(new AppointmentNotFoundException());

            mockMvc.perform(patch(GENERATED_URI_WITH_ID + "/performed", id).with(csrf()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Agendamento não encontrado."));
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve retornar NotFound (404) ao tentar cancelar atendimento inexistente")
        void shouldReturnNotFoundWhenCancellingNonExistentAppointment() throws Exception {
            UUID id = UUID.randomUUID();
            var payload = new CancelGeneratedAppointmentDTO("Motivo qualquer");

            when(service.cancel(eq(id), anyString())).thenThrow(new AppointmentNotFoundException());

            mockMvc.perform(patch(GENERATED_URI_WITH_ID + "/cancel", id).contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(payload)).with(csrf()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Agendamento não encontrado."));
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve retornar NotFound (404) ao tentar editar regra de agendamento inexistente")
        void shouldReturnNotFoundWhenUpdatingNonExistentAppointmentRule() throws Exception {
            UUID id = UUID.randomUUID();
            var payload = new UpdateAppointmentDTO(UUID.randomUUID(), UUID.randomUUID(), 14, LocalDate.now().plusDays(1), LocalTime.of(10, 30, 0), LocalDate.now().plusDays(30));

            when(service.update(eq(id), any(UpdateAppointmentDTO.class))).thenThrow(new AppointmentNotFoundException());

            mockMvc.perform(patch(URI_WITH_ID, id).contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(payload)).with(csrf()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.message").value("Agendamento não encontrado."));
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve retornar Conflict (409) ao tentar editar regra de agendamento inativa")
        void shouldReturnConflictWhenUpdatingInactiveAppointmentRule() throws Exception {
            UUID id = UUID.randomUUID();
            var payload = new UpdateAppointmentDTO(UUID.randomUUID(), UUID.randomUUID(), 14, LocalDate.now().plusDays(1), LocalTime.of(10, 30, 0), LocalDate.now().plusDays(30));

            when(service.update(eq(id), any(UpdateAppointmentDTO.class))).thenThrow(new AppointmentInactiveException());

            mockMvc.perform(patch(URI_WITH_ID, id).contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(payload)).with(csrf()))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("Apenas agendamentos ativos podem ser editados."));
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve retornar 400 ao remarcar sem data ou para o passado")
        void shouldRejectMissingOrPastRescheduleDate() throws Exception {
            mockMvc.perform(patch(GENERATED_URI_WITH_ID + "/reschedule", UUID.randomUUID())
                            .contentType(MediaType.APPLICATION_JSON).content("{}").with(csrf()))
                    .andExpect(status().isBadRequest());

            var payload = new RescheduleGeneratedAppointmentDTO(LocalDateTime.now().minusDays(1));
            mockMvc.perform(patch(GENERATED_URI_WITH_ID + "/reschedule", UUID.randomUUID())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(payload)).with(csrf()))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve retornar 409 para conflito ou profissional indisponível")
        void shouldReturnConflictWhenRescheduleCannotBeApplied() throws Exception {
            UUID id = UUID.randomUUID();
            var payload = new RescheduleGeneratedAppointmentDTO(LocalDateTime.now().plusDays(2));
            when(service.reschedule(id, payload.newDateTime())).thenThrow(new AppointmentConflictException());

            mockMvc.perform(patch(GENERATED_URI_WITH_ID + "/reschedule", id)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(payload)).with(csrf()))
                    .andExpect(status().isConflict());

            UUID unavailableId = UUID.randomUUID();
            when(service.reschedule(eq(unavailableId), any())).thenThrow(new ProfessionalUnavailableException());
            mockMvc.perform(patch(GENERATED_URI_WITH_ID + "/reschedule", unavailableId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(payload)).with(csrf()))
                    .andExpect(status().isConflict());
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve retornar 409 ao remarcar ou realizar atendimento cancelado")
        void shouldReturnConflictForCancelledAppointmentActions() throws Exception {
            UUID id = UUID.randomUUID();
            var payload = new RescheduleGeneratedAppointmentDTO(LocalDateTime.now().plusDays(2));
            when(service.reschedule(id, payload.newDateTime())).thenThrow(
                    new AppointmentStateConflictException("Atendimentos cancelados não podem ser remarcados."));

            mockMvc.perform(patch(GENERATED_URI_WITH_ID + "/reschedule", id)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(payload)).with(csrf()))
                    .andExpect(status().isConflict());

            when(service.markAsPerformed(id)).thenThrow(
                    new AppointmentStateConflictException("Atendimentos cancelados não podem ser marcados como realizados."));
            mockMvc.perform(patch(GENERATED_URI_WITH_ID + "/performed", id).with(csrf()))
                    .andExpect(status().isConflict());
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve retornar 409 ao cancelar atendimento realizado")
        void shouldReturnConflictWhenCancellingPerformedAppointment() throws Exception {
            UUID id = UUID.randomUUID();
            var payload = new CancelGeneratedAppointmentDTO("motivo");
            when(service.cancel(id, payload.reason())).thenThrow(
                    new AppointmentStateConflictException("Atendimentos realizados não podem ser cancelados."));

            mockMvc.perform(patch(GENERATED_URI_WITH_ID + "/cancel", id)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(payload)).with(csrf()))
                    .andExpect(status().isConflict());
        }

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve retornar BadRequest (400) ao tentar cancelar um agendamento já cancelado")
        void shouldReturnBadRequestWhenCancellingAlreadyCancelledAppointment() throws Exception {
            UUID id = UUID.randomUUID();
            var payload = new CancelGeneratedAppointmentDTO("Motivo qualquer");

            when(service.cancel(eq(id), anyString())).thenThrow(new AppointmentAlreadyCancelledException());

            mockMvc.perform(patch(GENERATED_URI_WITH_ID + "/cancel", id).contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(payload)).with(csrf()))
                    .andExpect(status().isBadRequest());
        }
    }

    @Nested
    @DisplayName("Cenários de Deleção (DELETE /appointments)")
    class Delecao {

        @Test
        @WithMockUser(username = "admin", roles = {"ADMIN"})
        @DisplayName("Deve deletar agendamento com sucesso (204)")
        void shouldDeleteAppointmentSuccessfully() throws Exception {
            UUID id = UUID.randomUUID();

            mockMvc.perform(delete(URI_WITH_ID, id).with(csrf()))
                    .andExpect(status().isNoContent());

            verify(service, times(1)).delete(id);
        }
    }
}
