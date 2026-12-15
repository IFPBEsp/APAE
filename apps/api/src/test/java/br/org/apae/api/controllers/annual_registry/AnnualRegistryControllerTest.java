package br.org.apae.api.controllers.annual_registry;

import br.org.apae.api.auth.application.internal.UserService;
import br.org.apae.api.auth.infrastructure.security.JwtProvider;
import br.org.apae.api.auth.infrastructure.security.RestAccessDeniedHandler;
import br.org.apae.api.auth.infrastructure.security.RestAuthenticationEntryPoint;
import br.org.apae.api.auth.infrastructure.security.SecurityConfiguration;
import br.org.apae.api.common.dto.patient.request.annualregistry.CreateAnnualRegistryDTO;
import br.org.apae.api.common.dto.patient.request.annualregistry.ReplaceAnnualRegistryDTO;
import br.org.apae.api.common.dto.patient.request.annualregistry.UpdateAnnualRegistryDTO;
import br.org.apae.api.common.dto.patient.request.disorder.CreateDisorderDTO;
import br.org.apae.api.common.dto.patient.request.vaccine.CreateVaccineDTO;
import br.org.apae.api.common.dto.servicearea.request.CreateServiceAreaDTO;
import br.org.apae.api.common.dto.patient.response.annualregistry.AnnualRegistryResponseDTO;
import br.org.apae.api.common.dto.patient.response.vaccine.VaccineResponseDTO;
import br.org.apae.api.common.exceptions.handler.GlobalExceptionHandler;
import br.org.apae.api.helpers.AuthTestHelper;
import br.org.apae.api.patient.application.interfaces.AnnualRegistryApplicationService;
import br.org.apae.api.patient.domain.exceptions.AnnualRegistryConflictException;
import br.org.apae.api.patient.domain.exceptions.RegistryNotFoundException;
import br.org.apae.api.patient.domain.exceptions.RegistryOwnershipException;
import br.org.apae.api.patient.domain.exceptions.DisorderMismatchException;
import br.org.apae.api.professional.domain.exceptions.ServiceAreaNotFoundException;
import br.org.apae.api.patient.domain.exceptions.PatientNotFoundException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.data.web.config.EnableSpringDataWebSupport;
import org.springframework.data.web.config.SpringDataWebConfiguration;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Year;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.data.web.config.EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = AnnualRegistryControllerImpl.class)
@AutoConfigureMockMvc(addFilters = true)
@Import({
        SpringDataWebConfiguration.class,
        SecurityConfiguration.class,
        GlobalExceptionHandler.class,
        br.org.apae.api.patient.application.exceptions.PatientExceptionHandler.class
      })
@Tag("patient")
@Tag("unit")
@Tag("controller")
public class AnnualRegistryControllerTest {

 @TestConfiguration
 @EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)
 static class ContextConfiguration {}

 @Autowired
 private MockMvc mockMvc;

 @Autowired
 private ObjectMapper objectMapper;

 @MockitoBean
 private AnnualRegistryApplicationService annualRegistryService;

 @MockitoBean
 private JwtProvider jwtProvider;
 
 @MockitoBean
 private UserService userService;
 
 @MockitoBean
 private RestAuthenticationEntryPoint restAuthenticationEntryPoint;
 
 @MockitoBean
 private RestAccessDeniedHandler restAccessDeniedHandler;
 
 private static final String BASE_URL = "/patients/{id}/annual-registry";

 @BeforeEach
 void setupAuth() {
  AuthTestHelper.mockAuthenticatedUser(jwtProvider, userService);
 }

 @AfterEach
 void tearDown() {
  Mockito.reset(annualRegistryService, jwtProvider, userService);
 }

 private CreateAnnualRegistryDTO createValidCreateDTO() {
  return new CreateAnnualRegistryDTO("123456", "Doença Teste", "Poeira", "Nenhum", BigDecimal.valueOf(2000.00), Year.of(2024), Set.of(new CreateDisorderDTO("TEA")), Set.of(new CreateServiceAreaDTO("Psicologia")), Set.of(new CreateVaccineDTO("BCG")));
 }

 private ReplaceAnnualRegistryDTO createValidReplaceDTO() {
  return new ReplaceAnnualRegistryDTO("987654", "Nova Doença", "Lactose", BigDecimal.valueOf(3000.00), "Novos Meds", Collections.emptySet(), Collections.emptySet(), Set.of(new CreateVaccineDTO("BCG")));
 }

 private AnnualRegistryResponseDTO createResponseDTO(UUID patientId, Integer year) {
  return new AnnualRegistryResponseDTO(UUID.randomUUID(), "123456", "Doença X", "Poeira", "Remedio Y", BigDecimal.valueOf(1500), year, patientId, new HashSet<>(), new HashSet<>(), Set.of(new VaccineResponseDTO(UUID.randomUUID(), "BCG", false)));
 }

 @Nested
 @DisplayName("Cenários de Criação (POST)")
 class Criacao {
  @Test
  @DisplayName("Deve criar registro com sucesso (201)")
  void shouldCreateRegistrySuccess() throws Exception {
   UUID patientId = UUID.randomUUID();
   CreateAnnualRegistryDTO requestDto = createValidCreateDTO();
   AnnualRegistryResponseDTO responseDto = createResponseDTO(patientId, requestDto.year().getValue());

   when(annualRegistryService.createRegistry(any(), eq(patientId))).thenReturn(responseDto);

   mockMvc.perform(post(BASE_URL, patientId).header("Authorization", AuthTestHelper.bearerToken())
       .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(requestDto)).accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isCreated())
     .andExpect(jsonPath("$.year").value(requestDto.year().getValue()))
     .andExpect(jsonPath("$.patientId").value(patientId.toString()))
     .andExpect(jsonPath("$.allergies").value("Poeira"))
     .andExpect(jsonPath("$.vaccines[0].name").value("BCG"));
  }

  @Test
  @DisplayName("Deve criar registro com sucesso quando doenças é nulo (201)")
  void shouldCreateRegistryWithNullDiseasesSuccess() throws Exception {
   UUID patientId = UUID.randomUUID();
   CreateAnnualRegistryDTO requestDto = new CreateAnnualRegistryDTO("123456", null, null, "Nenhum", BigDecimal.valueOf(2000.00), Year.of(2024), Set.of(new CreateDisorderDTO("TEA")), Set.of(new CreateServiceAreaDTO("Psicologia")), Collections.emptySet());
   AnnualRegistryResponseDTO responseDto = new AnnualRegistryResponseDTO(UUID.randomUUID(), "123456", null, null, "Nenhum", BigDecimal.valueOf(2000.00), 2024, patientId, new HashSet<>(), new HashSet<>(), new HashSet<>());

   when(annualRegistryService.createRegistry(any(), eq(patientId))).thenReturn(responseDto);

   mockMvc.perform(post(BASE_URL, patientId).header("Authorization", AuthTestHelper.bearerToken())
       .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(requestDto)).accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isCreated())
     .andExpect(jsonPath("$.diseases").isEmpty());
  }

  @Test
  @DisplayName("Deve retornar 400 quando transtornos estiver vazio ou ausente")
  void shouldRejectEmptyOrMissingDisorders() throws Exception {
   UUID patientId = UUID.randomUUID();
   for (CreateAnnualRegistryDTO request : List.of(
       new CreateAnnualRegistryDTO("123456", null, null, null, null, Year.of(2024), Collections.emptySet(), Set.of(new CreateServiceAreaDTO("Psicologia")), Set.of()),
       new CreateAnnualRegistryDTO("123456", null, null, null, null, Year.of(2024), null, Set.of(new CreateServiceAreaDTO("Psicologia")), Set.of()))) {
    mockMvc.perform(post(BASE_URL, patientId).header("Authorization", AuthTestHelper.bearerToken())
        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(request)))
      .andExpect(status().isBadRequest())
      .andExpect(jsonPath("$.fields[0].field").value("disorders"));
   }
  }

  @Test
  @DisplayName("Deve retornar 400 quando tipos de atendimento estiver vazio ou ausente")
  void shouldRejectEmptyOrMissingServiceAreas() throws Exception {
   UUID patientId = UUID.randomUUID();
   for (CreateAnnualRegistryDTO request : List.of(
       new CreateAnnualRegistryDTO("123456", null, null, null, null, Year.of(2024), Set.of(new CreateDisorderDTO("TEA")), Collections.emptySet(), Set.of()),
       new CreateAnnualRegistryDTO("123456", null, null, null, null, Year.of(2024), Set.of(new CreateDisorderDTO("TEA")), null, Set.of()))) {
    mockMvc.perform(post(BASE_URL, patientId).header("Authorization", AuthTestHelper.bearerToken())
        .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(request)))
      .andExpect(status().isBadRequest())
      .andExpect(jsonPath("$.fields[0].field").value("serviceArea"));
   }
  }

  @Test
  @DisplayName("Deve retornar Erro de Validação quando campos obrigatórios do DTO são nulos")
  void shouldReturnBadRequestWhenMandatoryFieldsAreNull() throws Exception {
   UUID patientId = UUID.randomUUID();
   CreateAnnualRegistryDTO invalidDto = new CreateAnnualRegistryDTO(null, null, null, "Meds", null, null, null, null, null);

   mockMvc.perform(post(BASE_URL, patientId).header("Authorization", AuthTestHelper.bearerToken())
       .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(invalidDto)).accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("Deve retornar NotFound quando o Paciente não existe na criação")
  void shouldReturnNotFoundWhenPatientDoesNotExistOnCreate() throws Exception {
   UUID patientId = UUID.randomUUID();
   CreateAnnualRegistryDTO requestDto = createValidCreateDTO();

   when(annualRegistryService.createRegistry(any(),eq(patientId))).thenThrow(new PatientNotFoundException());

   mockMvc.perform(post(BASE_URL, patientId).header("Authorization", AuthTestHelper.bearerToken())
       .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(requestDto)))
     .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("Deve retornar 404 quando Disorders enviadas não existem ou não batem")
  void shouldReturnErrorWhenDisorderMismatch() throws Exception {
   UUID patientId = UUID.randomUUID();
   CreateAnnualRegistryDTO requestDto = createValidCreateDTO();

   when(annualRegistryService.createRegistry(any(), eq(patientId))).thenThrow(new DisorderMismatchException());

   mockMvc.perform(post(BASE_URL, patientId).header("Authorization", AuthTestHelper.bearerToken())
       .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(requestDto)))
     .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("Deve retornar NotFound quando ServiceArea enviada não é encontrada")
  void shouldReturnErrorWhenServiceAreaNotFound() throws Exception {
   UUID patientId = UUID.randomUUID();
   CreateAnnualRegistryDTO requestDto = createValidCreateDTO();

   when(annualRegistryService.createRegistry(any(), eq(patientId))).thenThrow(new ServiceAreaNotFoundException());

   mockMvc.perform(post(BASE_URL, patientId).header("Authorization", AuthTestHelper.bearerToken())
       .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(requestDto)))
     .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("Deve retornar Conflict ao tentar criar registro para ano já existente")
  void shouldReturnConflictWhenYearAlreadyExists() throws Exception {
   UUID patientId = UUID.randomUUID();
   CreateAnnualRegistryDTO requestDto = createValidCreateDTO();

   when(annualRegistryService.createRegistry(any(), eq(patientId))).thenThrow(new AnnualRegistryConflictException(requestDto.year()));

   mockMvc.perform(post(BASE_URL, patientId).header("Authorization", AuthTestHelper.bearerToken())
       .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(requestDto)))
     .andExpect(status().isConflict());
  }
 }

 @Nested
 @DisplayName("Cenários de Busca (GET)")
 class Buscas {
  @Test
  @DisplayName("Deve buscar registro por ano com sucesso")
  void shouldGetRegistryByYearSuccess() throws Exception {
   UUID patientId = UUID.randomUUID();
   Integer year = 2024;
   AnnualRegistryResponseDTO responseDto = createResponseDTO(patientId, year);

   when(annualRegistryService.findRegistryByPatientAndYear(patientId, Year.of(year))).thenReturn(responseDto);

   mockMvc.perform(get(BASE_URL + "/{year}", patientId, year).header("Authorization", AuthTestHelper.bearerToken())
       .accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isOk())
     .andExpect(jsonPath("$.year").value(year))
     .andExpect(jsonPath("$.allergies").value("Poeira"))
     .andExpect(jsonPath("$.vaccines[0].name").value("BCG"));
  }

  @Test
  @DisplayName("Deve retornar NotFound (404) se registro para o ano não existir")
  void shouldReturnNotFoundWhenRegistryByYearDoesNotExist() throws Exception {
   UUID patientId = UUID.randomUUID();
   Integer year = 2025;

   when(annualRegistryService.findRegistryByPatientAndYear(patientId, Year.of(year))).thenThrow(new RegistryNotFoundException(Year.of(year)));

   mockMvc.perform(get(BASE_URL + "/{year}", patientId, year).header("Authorization", AuthTestHelper.bearerToken()))
     .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("Deve retornar NotFound (404) se paciente não existir na busca")
  void shouldReturnNotFoundWhenPatientDoesNotExistOnGet() throws Exception {
   UUID patientId = UUID.randomUUID();
   Integer year = 2024;

   when(annualRegistryService.findRegistryByPatientAndYear(patientId, Year.of(year))).thenThrow(new PatientNotFoundException());

   mockMvc.perform(get(BASE_URL + "/{year}", patientId, year).header("Authorization", AuthTestHelper.bearerToken()))
     .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("Deve listar os anos de registro de um paciente com sucesso")
  void shouldGetRegistryYearsSuccess() throws Exception {
   UUID patientId = UUID.randomUUID();
   List<Integer> expectedYears = List.of(2022, 2023, 2024);
   when(annualRegistryService.listYearsByPatient(patientId)).thenReturn(expectedYears);
   mockMvc.perform(get(BASE_URL + "/years", patientId).header("Authorization", AuthTestHelper.bearerToken())
       .accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isOk())
     .andExpect(jsonPath("$").isArray())
     .andExpect(jsonPath("$.length()").value(3))
     .andExpect(jsonPath("$[0]").value(2022));
   verify(annualRegistryService).listYearsByPatient(patientId);
  }
 }

 @Nested
 @DisplayName("Cenários de Atualização (PATCH / PUT)")
 class Atualizacao {
  @Test
  @DisplayName("PATCH - Deve atualizar parcialmente registro com sucesso")
  void shouldUpdateRegistrySuccess() throws Exception {
   UUID patientId = UUID.randomUUID();
   UUID registryId = UUID.randomUUID();
   UpdateAnnualRegistryDTO updateDto = new UpdateAnnualRegistryDTO("987654", "Doença Atualizada", BigDecimal.valueOf(2500.00), Year.of(2025), Collections.emptySet());
   AnnualRegistryResponseDTO responseDto = createResponseDTO(patientId, 2025);

   when(annualRegistryService.updateRegistry(eq(patientId), eq(registryId), any())).thenReturn(responseDto);

   mockMvc.perform(patch(BASE_URL + "/{registryId}", patientId, registryId).header("Authorization", AuthTestHelper.bearerToken())
       .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(updateDto)))
     .andExpect(status().isOk())
     .andExpect(jsonPath("$.year").value(2025));
  }

  @Test
  @DisplayName("PATCH - Deve retornar Conflict (409) se atualização causar duplicidade de ano")
  void shouldReturnConflictOnUpdateWithExistingYear() throws Exception {
   UUID patientId = UUID.randomUUID();
   UUID registryId = UUID.randomUUID();
   UpdateAnnualRegistryDTO updateDto = new UpdateAnnualRegistryDTO("987654", "Doença Atualizada", BigDecimal.valueOf(2500.00), Year.of(2025), Collections.emptySet());

   when(annualRegistryService.updateRegistry(eq(patientId), eq(registryId), any())).thenThrow(new AnnualRegistryConflictException(Year.of(2025)));

   mockMvc.perform(patch(BASE_URL + "/{registryId}", patientId, registryId).header("Authorization", AuthTestHelper.bearerToken())
       .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(updateDto)))
     .andExpect(status().isConflict());
  }

  @Test
  @DisplayName("PATCH - Deve retornar NotFound (404) ao tentar atualizar registro inexistente")
  void shouldReturnNotFoundOnUpdateWhenRegistryDoesNotExist() throws Exception {
   UUID patientId = UUID.randomUUID();
   UUID registryId = UUID.randomUUID();
   UpdateAnnualRegistryDTO updateDto = new UpdateAnnualRegistryDTO("987654", "Doença Atualizada", BigDecimal.valueOf(2500.00), Year.of(2025), Collections.emptySet());

   when(annualRegistryService.updateRegistry(eq(patientId), eq(registryId), any())).thenThrow(new RegistryNotFoundException(registryId));

   mockMvc.perform(patch(BASE_URL + "/{registryId}", patientId, registryId).header("Authorization", AuthTestHelper.bearerToken())
       .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(updateDto)))
     .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("PUT - Deve substituir registro totalmente com sucesso")
  void shouldReplaceRegistrySuccess() throws Exception {
   UUID patientId = UUID.randomUUID();
   UUID registryId = UUID.randomUUID();
   ReplaceAnnualRegistryDTO replaceDto = createValidReplaceDTO();
   AnnualRegistryResponseDTO responseDto = createResponseDTO(patientId, 2024);

   when(annualRegistryService.replaceRegistry(eq(patientId), eq(registryId), any())).thenReturn(responseDto);

   mockMvc.perform(put(BASE_URL + "/{registryId}", patientId, registryId).header("Authorization", AuthTestHelper.bearerToken())
       .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(replaceDto)))
     .andExpect(status().isOk())
     .andExpect(jsonPath("$.allergies").value("Poeira"))
     .andExpect(jsonPath("$.vaccines[0].name").value("BCG"));
  }

  @Test
  @DisplayName("PUT - Deve substituir registro totalmente com sucesso quando doenças é nulo")
  void shouldReplaceRegistryWithNullDiseasesSuccess() throws Exception {
   UUID patientId = UUID.randomUUID();
   UUID registryId = UUID.randomUUID();
   ReplaceAnnualRegistryDTO replaceDto = new ReplaceAnnualRegistryDTO("987654", null, null, BigDecimal.valueOf(3000.00), "Novos Meds", Collections.emptySet(), Collections.emptySet(), Collections.emptySet());
   AnnualRegistryResponseDTO responseDto = new AnnualRegistryResponseDTO(registryId, "987654", null, null, "Novos Meds", BigDecimal.valueOf(3000.00), 2024, patientId, new HashSet<>(), new HashSet<>(), new HashSet<>());

   when(annualRegistryService.replaceRegistry(eq(patientId), eq(registryId), any())).thenReturn(responseDto);

   mockMvc.perform(put(BASE_URL + "/{registryId}", patientId, registryId).header("Authorization", AuthTestHelper.bearerToken())
       .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(replaceDto)))
     .andExpect(status().isOk())
     .andExpect(jsonPath("$.diseases").isEmpty());
  }

  @Test
  @DisplayName("PUT - Deve retornar NotFound (404) se tentar substituir registro que não pertence ao paciente (Ownership)")
  void shouldReturnNotFoundWhenRegistryOwnershipFail() throws Exception {
   UUID patientId = UUID.randomUUID();
   UUID registryId = UUID.randomUUID();
   ReplaceAnnualRegistryDTO replaceDto = createValidReplaceDTO();

   when(annualRegistryService.replaceRegistry(any(), any(), any())).thenThrow(new RegistryOwnershipException(patientId, registryId));

   mockMvc.perform(put(BASE_URL + "/{registryId}", patientId, registryId).header("Authorization", AuthTestHelper.bearerToken())
       .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(replaceDto)))
     .andExpect(status().isNotFound());
  }
 }

 @Nested
 @DisplayName("Cenários de Exclusão (DELETE)")
 class Exclusao {
  @Test
  @DisplayName("Deve deletar registro com sucesso (204)")
  void shouldDeleteRegistrySuccess() throws Exception {
   UUID patientId = UUID.randomUUID();
   UUID registryId = UUID.randomUUID();

   doNothing().when(annualRegistryService).deleteRegistry(patientId, registryId);

   mockMvc.perform(delete(BASE_URL + "/{registryId}", patientId, registryId).header("Authorization", AuthTestHelper.bearerToken()))
     .andExpect(status().isNoContent());

   verify(annualRegistryService).deleteRegistry(patientId, registryId);
  }

  @Test
  @DisplayName("Deve retornar NotFound (404) ao deletar registro inexistente")
  void shouldReturnNotFoundWhenDeleteNonExistent() throws Exception {
   UUID patientId = UUID.randomUUID();
   UUID registryId = UUID.randomUUID();

   doThrow(new RegistryNotFoundException(registryId)).when(annualRegistryService).deleteRegistry(patientId, registryId);

   mockMvc.perform(delete(BASE_URL + "/{registryId}", patientId, registryId).header("Authorization", AuthTestHelper.bearerToken()))
     .andExpect(status().isNotFound());
  }
 }
}
