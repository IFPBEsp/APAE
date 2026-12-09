package br.org.apae.api.controllers.patient;

import br.org.apae.api.auth.application.internal.UserService;
import br.org.apae.api.auth.infrastructure.security.JwtProvider;
import br.org.apae.api.auth.infrastructure.security.RestAccessDeniedHandler;
import br.org.apae.api.auth.infrastructure.security.RestAuthenticationEntryPoint;
import br.org.apae.api.auth.infrastructure.security.SecurityConfiguration;
import br.org.apae.api.common.dto.address.CreateAddressDTO;
import br.org.apae.api.common.dto.patient.request.annualregistry.CreateAnnualRegistryDTO;
import br.org.apae.api.common.dto.patient.request.disorder.CreateDisorderDTO;
import br.org.apae.api.common.dto.patient.request.documents.CreateDocumentsDTO;
import br.org.apae.api.common.dto.patient.request.guardian.CreateGuardianDTO;
import br.org.apae.api.common.dto.patient.request.guardian.UpdateGuardianDTO;
import br.org.apae.api.common.dto.patient.request.parent.CreateParentDTO;
import br.org.apae.api.common.dto.patient.request.parent.UpdateParentDTO;
import br.org.apae.api.common.dto.patient.request.patient.CreatePatientDTO;
import br.org.apae.api.common.dto.patient.request.patient.UpdatePatientDTO;
import br.org.apae.api.common.dto.patient.request.vaccine.CreateVaccineDTO;
import br.org.apae.api.common.dto.patient.response.disorder.DisorderResponseDTO;
import br.org.apae.api.common.dto.patient.response.patient.PatientResponseDTO;
import br.org.apae.api.common.dto.patient.response.patient.PatientSummaryResponseDTO;
import br.org.apae.api.common.dto.servicearea.request.CreateServiceAreaDTO;
import br.org.apae.api.common.dto.servicearea.response.ServiceAreaResponseDTO;
import br.org.apae.api.common.exceptions.handler.GlobalExceptionHandler;
import br.org.apae.api.controllers.patient.mocks.patient.PatientCreator;
import br.org.apae.api.helpers.AuthTestHelper;
import br.org.apae.api.patient.application.exceptions.PatientExceptionHandler;
import br.org.apae.api.patient.application.interfaces.AnnualRegistryApplicationService;
import br.org.apae.api.patient.application.interfaces.DisorderApplicationService;
import br.org.apae.api.patient.application.interfaces.PatientApplicationService;
import br.org.apae.api.patient.domain.exceptions.PatientConflictException;
import br.org.apae.api.patient.domain.exceptions.PatientNotFoundException;
import br.org.apae.api.servicearea.application.interfaces.ServiceAreaApplicationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.config.EnableSpringDataWebSupport;
import org.springframework.data.web.config.SpringDataWebConfiguration;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.Year;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.data.web.config.EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = PatientControllerImpl.class)
@AutoConfigureMockMvc(addFilters = true)
@Import({
  SpringDataWebConfiguration.class,
  SecurityConfiguration.class,
  GlobalExceptionHandler.class,
  PatientExceptionHandler.class
})
@Tag("patient")
@Tag("unit")
@Tag("controller")
public class PatientControllerTest {

 @TestConfiguration
 @EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)
 static class ContextConfiguration {}

 @Autowired
 private MockMvc mockMvc;

 @Autowired
 private ObjectMapper objectMapper;

 @MockitoBean
 private PatientApplicationService patientService;

 @MockitoBean
 private DisorderApplicationService disorderApplicationService;

 @MockitoBean
 private AnnualRegistryApplicationService annualRegistryApplicationService;

 @MockitoBean
 private ServiceAreaApplicationService serviceAreaApplicationService;

 @MockitoBean
 private JwtProvider jwtProvider;
 
 @MockitoBean
 private UserService userService;
 
 @MockitoBean
 private RestAuthenticationEntryPoint restAuthenticationEntryPoint;
 
 @MockitoBean
 private RestAccessDeniedHandler restAccessDeniedHandler;
 
 private static final String BASE_URL = "/patients";

 @BeforeEach
 void setupAuth() {
  AuthTestHelper.mockAuthenticatedUser(jwtProvider, userService);
 }

 @AfterEach
 void tearDown() {
  Mockito.reset(patientService, disorderApplicationService, annualRegistryApplicationService, serviceAreaApplicationService, jwtProvider, userService);
 }

 private CreateAddressDTO createAddress() {
  return new CreateAddressDTO("Campina Grande", "58000-000", "PB", "Centro", "Rua X", "123", "Apt 1");
 }

 private CreateAnnualRegistryDTO createAnnualRegistry(Set<CreateVaccineDTO> vaccines) {
  return new CreateAnnualRegistryDTO("123456789", "Nenhuma doença pré-existente", "Nenhuma", "Nenhum", new BigDecimal("1412.00"), Year.of(2024), Set.of(new CreateDisorderDTO("TEA")), Set.of(new CreateServiceAreaDTO("Psicologia")), vaccines);
 }

 private CreateAnnualRegistryDTO createAnnualRegistry() {
  return createAnnualRegistry(Set.of(new CreateVaccineDTO("BCG")));
 }

 private CreatePatientDTO createValidPatientRequest() {
  return new CreatePatientDTO("João da Silva", "Brasileira", LocalDate.of(2010, 1, 1), "8399999999", "123456", "Cartório X", "10", "A", "123456", LocalDate.of(2015, 1, 1), "SSP/PB", "529.982.247-25", "123456789", "12345", LocalDate.now(), true, true, createAddress(), new CreateGuardianDTO("Mãe", "8399999999", "MÃE", createAddress()), List.of(new CreateParentDTO("Pai", "123456", "529.982.247-25", "Autônomo", true, "PAI")), createAnnualRegistry());
 }

 private CreatePatientDTO createInvalidPatientRequest() {
  return new CreatePatientDTO("", "Brasileira", LocalDate.now().plusDays(1), "8399999999", "", "Cartório X", "10", "A", "", LocalDate.of(2015, 1, 1), "SSP/PB", "", "123456789", "12345", LocalDate.now(), true, true, createAddress(), new CreateGuardianDTO("Mãe", "8399999999", "MÃE", createAddress()), List.of(), createAnnualRegistry(Set.of()));
 }

 @Nested
 @DisplayName("Cenários de Criação (POST)")
 class Criacao {
  @Test
  @DisplayName("Deve criar um novo paciente com sucesso (201)")
  void shouldCreatePatientSuccessfully() throws Exception {
   CreatePatientDTO patientDTO = createValidPatientRequest();
   CreateDocumentsDTO docsDTO = PatientCreator.createDocuments();
   PatientResponseDTO responseDTO = PatientCreator.createResponse();

   when(patientService.createPatient(any(CreatePatientDTO.class), any(CreateDocumentsDTO.class))).thenReturn(responseDTO);

   MockMultipartFile patientPart = new MockMultipartFile("patient", "", MediaType.APPLICATION_JSON_VALUE, objectMapper.writeValueAsString(patientDTO).getBytes(StandardCharsets.UTF_8));

   mockMvc.perform(multipart(BASE_URL)
       .file(patientPart).file((MockMultipartFile) docsDTO.rg()).file((MockMultipartFile) docsDTO.cpf())
       .file((MockMultipartFile) docsDTO.proof_of_address()).file((MockMultipartFile) docsDTO.birth_certificate())
       .file((MockMultipartFile) docsDTO.photo()).file((MockMultipartFile) docsDTO.reports().getFirst())
       .header("Authorization", AuthTestHelper.bearerToken()).with(csrf()).contentType(MediaType.MULTIPART_FORM_DATA))
     .andExpect(status().isCreated())
     .andExpect(jsonPath("$.id").value(responseDTO.id().toString()))
     .andExpect(jsonPath("$.fullName").value("João da Silva"));
  }

  @Test
  @DisplayName("Deve tratar isPatient ausente como verdadeiro no cadastro")
  void shouldTreatMissingIsPatientAsTrueOnCreate() throws Exception {
   CreatePatientDTO valid = createValidPatientRequest();
   CreatePatientDTO request = new CreatePatientDTO(valid.fullName(), valid.nationality(), valid.birthDate(), valid.contact(),
     valid.birthCertificateNumber(), valid.registryOffice(), valid.fls(), valid.book(), valid.rg(), valid.issueDate(),
     valid.issuingAgency(), valid.cpf(), valid.cns(), valid.nis(), valid.registrationDate(), false, null,
     valid.address(), valid.guardian(), valid.parents(), valid.annualRegistry());
   ObjectNode patientJson = objectMapper.valueToTree(request);
   patientJson.remove("isPatient");
   CreateDocumentsDTO docs = PatientCreator.createDocuments();
   PatientResponseDTO response = PatientCreator.createResponse();
   when(patientService.createPatient(any(CreatePatientDTO.class), any(CreateDocumentsDTO.class))).thenReturn(response);
   MockMultipartFile patientPart = new MockMultipartFile("patient", "", MediaType.APPLICATION_JSON_VALUE,
     objectMapper.writeValueAsBytes(patientJson));

   mockMvc.perform(multipart(BASE_URL).file(patientPart).file((MockMultipartFile) docs.rg()).file((MockMultipartFile) docs.cpf())
       .file((MockMultipartFile) docs.proof_of_address()).file((MockMultipartFile) docs.birth_certificate())
       .file((MockMultipartFile) docs.photo()).file((MockMultipartFile) docs.reports().getFirst())
       .header("Authorization", AuthTestHelper.bearerToken()).with(csrf()).contentType(MediaType.MULTIPART_FORM_DATA))
     .andExpect(status().isCreated());
  }

  @Test
  @DisplayName("Deve criar um novo paciente sem NIS com sucesso (201)")
  void shouldCreatePatientWithoutNisSuccessfully() throws Exception {
   CreatePatientDTO patientDTO = new CreatePatientDTO(
     "João da Silva", "Brasileira", LocalDate.of(2010, 1, 1), "8399999999",
     "123456", "Cartório X", "10", "A", "123456", LocalDate.of(2015, 1, 1),
     "SSP/PB", "529.982.247-25", "123456789", "", LocalDate.now(),
     true, true, createAddress(),
     new CreateGuardianDTO("Mãe", "8399999999", "MÃE", createAddress()),
     List.of(new CreateParentDTO("Pai", "123456", "529.982.247-25", "Autônomo", true, "PAI")),
     createAnnualRegistry()
   );
   CreateDocumentsDTO docsDTO = PatientCreator.createDocuments();
   PatientResponseDTO responseDTO = PatientCreator.createResponse();

   when(patientService.createPatient(any(CreatePatientDTO.class), any(CreateDocumentsDTO.class))).thenReturn(responseDTO);

   MockMultipartFile patientPart = new MockMultipartFile("patient", "", MediaType.APPLICATION_JSON_VALUE, objectMapper.writeValueAsString(patientDTO).getBytes(StandardCharsets.UTF_8));

   mockMvc.perform(multipart(BASE_URL)
       .file(patientPart).file((MockMultipartFile) docsDTO.rg()).file((MockMultipartFile) docsDTO.cpf())
       .file((MockMultipartFile) docsDTO.proof_of_address()).file((MockMultipartFile) docsDTO.birth_certificate())
       .file((MockMultipartFile) docsDTO.photo()).file((MockMultipartFile) docsDTO.reports().getFirst())
       .header("Authorization", AuthTestHelper.bearerToken()).with(csrf()).contentType(MediaType.MULTIPART_FORM_DATA))
     .andExpect(status().isCreated());
  }

  @Test
  @DisplayName("Deve criar um novo paciente sem vacinas (lista vazia) com sucesso (201)")
  void shouldCreatePatientWithoutVaccinesSuccessfully() throws Exception {
   CreatePatientDTO patientDTO = new CreatePatientDTO(
     "João da Silva", "Brasileira", LocalDate.of(2010, 1, 1), "8399999999",
     "123456", "Cartório X", "10", "A", "123456", LocalDate.of(2015, 1, 1),
     "SSP/PB", "529.982.247-25", "123456789", "12345", LocalDate.now(),
     true, true, createAddress(),
     new CreateGuardianDTO("Mãe", "8399999999", "MÃE", createAddress()),
     List.of(new CreateParentDTO("Pai", "123456", "529.982.247-25", "Autônomo", true, "PAI")),
     createAnnualRegistry(Set.of())
   );
   CreateDocumentsDTO docsDTO = PatientCreator.createDocuments();
   PatientResponseDTO responseDTO = PatientCreator.createResponse();

   when(patientService.createPatient(any(CreatePatientDTO.class), any(CreateDocumentsDTO.class))).thenReturn(responseDTO);

   MockMultipartFile patientPart = new MockMultipartFile("patient", "", MediaType.APPLICATION_JSON_VALUE, objectMapper.writeValueAsString(patientDTO).getBytes(StandardCharsets.UTF_8));

   mockMvc.perform(multipart(BASE_URL)
       .file(patientPart).file((MockMultipartFile) docsDTO.rg()).file((MockMultipartFile) docsDTO.cpf())
       .file((MockMultipartFile) docsDTO.proof_of_address()).file((MockMultipartFile) docsDTO.birth_certificate())
       .file((MockMultipartFile) docsDTO.photo()).file((MockMultipartFile) docsDTO.reports().getFirst())
       .header("Authorization", AuthTestHelper.bearerToken()).with(csrf()).contentType(MediaType.MULTIPART_FORM_DATA))
     .andExpect(status().isCreated());
  }

  @Test
  @DisplayName("Deve criar um novo paciente com parente sem profissão com sucesso (201)")
  void shouldCreatePatientWithoutParentProfessionSuccessfully() throws Exception {
   CreatePatientDTO patientDTO = new CreatePatientDTO(
     "João da Silva", "Brasileira", LocalDate.of(2010, 1, 1), "8399999999",
     "123456", "Cartório X", "10", "A", "123456", LocalDate.of(2015, 1, 1),
     "SSP/PB", "529.982.247-25", "123456789", "12345", LocalDate.now(),
     true, true, createAddress(),
     new CreateGuardianDTO("Mãe", "8399999999", "MÃE", createAddress()),
     List.of(new CreateParentDTO("Pai", "123456", "529.982.247-25", null, true, "PAI")),
     createAnnualRegistry()
   );
   CreateDocumentsDTO docsDTO = PatientCreator.createDocuments();
   PatientResponseDTO responseDTO = PatientCreator.createResponse();

   when(patientService.createPatient(any(CreatePatientDTO.class), any(CreateDocumentsDTO.class))).thenReturn(responseDTO);

   MockMultipartFile patientPart = new MockMultipartFile("patient", "", MediaType.APPLICATION_JSON_VALUE, objectMapper.writeValueAsString(patientDTO).getBytes(StandardCharsets.UTF_8));

   mockMvc.perform(multipart(BASE_URL)
       .file(patientPart).file((MockMultipartFile) docsDTO.rg()).file((MockMultipartFile) docsDTO.cpf())
       .file((MockMultipartFile) docsDTO.proof_of_address()).file((MockMultipartFile) docsDTO.birth_certificate())
       .file((MockMultipartFile) docsDTO.photo()).file((MockMultipartFile) docsDTO.reports().getFirst())
       .header("Authorization", AuthTestHelper.bearerToken()).with(csrf()).contentType(MediaType.MULTIPART_FORM_DATA))
     .andExpect(status().isCreated());
  }

  @Test
  @DisplayName("Deve retornar 400 ao criar paciente com dados inválidos")
  void shouldReturnBadRequestWhenCreateDataIsInvalid() throws Exception {
   CreatePatientDTO invalidDTO = createInvalidPatientRequest();
   CreateDocumentsDTO docsDTO = PatientCreator.createDocuments();

   MockMultipartFile patientPart = new MockMultipartFile("patient", "", MediaType.APPLICATION_JSON_VALUE, objectMapper.writeValueAsString(invalidDTO).getBytes(StandardCharsets.UTF_8));

   mockMvc.perform(multipart(BASE_URL).file(patientPart).file((MockMultipartFile) docsDTO.rg()).file((MockMultipartFile) docsDTO.cpf())
       .header("Authorization", AuthTestHelper.bearerToken()).with(csrf()).contentType(MediaType.MULTIPART_FORM_DATA))
     .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("Deve rejeitar paciente que não seja aluno nem paciente")
  void shouldRejectPatientWithoutPatientOrStudentRole() throws Exception {
   CreatePatientDTO valid = createValidPatientRequest();
   CreatePatientDTO invalid = new CreatePatientDTO(valid.fullName(), valid.nationality(), valid.birthDate(), valid.contact(),
     valid.birthCertificateNumber(), valid.registryOffice(), valid.fls(), valid.book(), valid.rg(), valid.issueDate(),
     valid.issuingAgency(), valid.cpf(), valid.cns(), valid.nis(), valid.registrationDate(), false, false,
     valid.address(), valid.guardian(), valid.parents(), valid.annualRegistry());
   CreateDocumentsDTO docs = PatientCreator.createDocuments();
   MockMultipartFile patientPart = new MockMultipartFile("patient", "", MediaType.APPLICATION_JSON_VALUE, objectMapper.writeValueAsString(invalid).getBytes(StandardCharsets.UTF_8));

   mockMvc.perform(multipart(BASE_URL).file(patientPart).file((MockMultipartFile) docs.rg()).file((MockMultipartFile) docs.cpf())
       .file((MockMultipartFile) docs.proof_of_address()).file((MockMultipartFile) docs.birth_certificate())
       .file((MockMultipartFile) docs.photo()).file((MockMultipartFile) docs.reports().getFirst())
       .header("Authorization", AuthTestHelper.bearerToken()).with(csrf()).contentType(MediaType.MULTIPART_FORM_DATA))
     .andExpect(status().isBadRequest())
     .andExpect(jsonPath("$.fields[0].field").value("patientOrStudent"));
  }

  @Test
  @DisplayName("Deve rejeitar cadastro sem transtornos")
  void shouldRejectPatientWithoutDisorders() throws Exception {
   CreatePatientDTO valid = createValidPatientRequest();
   CreateAnnualRegistryDTO registry = valid.annualRegistry();
   CreateAnnualRegistryDTO invalidRegistry = new CreateAnnualRegistryDTO(registry.bpc(), registry.diseases(), registry.allergies(),
     registry.continuousMedication(), registry.familyIncome(), registry.year(), Set.of(), registry.serviceArea(), registry.vaccines());
   CreatePatientDTO invalid = new CreatePatientDTO(valid.fullName(), valid.nationality(), valid.birthDate(), valid.contact(),
     valid.birthCertificateNumber(), valid.registryOffice(), valid.fls(), valid.book(), valid.rg(), valid.issueDate(),
     valid.issuingAgency(), valid.cpf(), valid.cns(), valid.nis(), valid.registrationDate(), valid.isStudent(), valid.isPatient(),
     valid.address(), valid.guardian(), valid.parents(), invalidRegistry);
   CreateDocumentsDTO docs = PatientCreator.createDocuments();
   MockMultipartFile patientPart = new MockMultipartFile("patient", "", MediaType.APPLICATION_JSON_VALUE, objectMapper.writeValueAsString(invalid).getBytes(StandardCharsets.UTF_8));

   mockMvc.perform(multipart(BASE_URL).file(patientPart).file((MockMultipartFile) docs.rg()).file((MockMultipartFile) docs.cpf())
       .file((MockMultipartFile) docs.proof_of_address()).file((MockMultipartFile) docs.birth_certificate())
       .file((MockMultipartFile) docs.photo()).file((MockMultipartFile) docs.reports().getFirst())
       .header("Authorization", AuthTestHelper.bearerToken()).with(csrf()).contentType(MediaType.MULTIPART_FORM_DATA))
     .andExpect(status().isBadRequest())
     .andExpect(jsonPath("$.fields[0].field").value("annualRegistry.disorders"));
  }

  @Test
  @DisplayName("Deve rejeitar cadastro sem tipos de atendimento")
  void shouldRejectPatientWithoutServiceAreas() throws Exception {
   CreatePatientDTO valid = createValidPatientRequest();
   CreateAnnualRegistryDTO registry = valid.annualRegistry();
   CreateAnnualRegistryDTO invalidRegistry = new CreateAnnualRegistryDTO(registry.bpc(), registry.diseases(), registry.allergies(),
     registry.continuousMedication(), registry.familyIncome(), registry.year(), registry.disorders(), Set.of(), registry.vaccines());
   CreatePatientDTO invalid = new CreatePatientDTO(valid.fullName(), valid.nationality(), valid.birthDate(), valid.contact(),
     valid.birthCertificateNumber(), valid.registryOffice(), valid.fls(), valid.book(), valid.rg(), valid.issueDate(),
     valid.issuingAgency(), valid.cpf(), valid.cns(), valid.nis(), valid.registrationDate(), valid.isStudent(), valid.isPatient(),
     valid.address(), valid.guardian(), valid.parents(), invalidRegistry);
   CreateDocumentsDTO docs = PatientCreator.createDocuments();
   MockMultipartFile patientPart = new MockMultipartFile("patient", "", MediaType.APPLICATION_JSON_VALUE, objectMapper.writeValueAsString(invalid).getBytes(StandardCharsets.UTF_8));

   mockMvc.perform(multipart(BASE_URL).file(patientPart).file((MockMultipartFile) docs.rg()).file((MockMultipartFile) docs.cpf())
       .file((MockMultipartFile) docs.proof_of_address()).file((MockMultipartFile) docs.birth_certificate())
       .file((MockMultipartFile) docs.photo()).file((MockMultipartFile) docs.reports().getFirst())
       .header("Authorization", AuthTestHelper.bearerToken()).with(csrf()).contentType(MediaType.MULTIPART_FORM_DATA))
     .andExpect(status().isBadRequest())
     .andExpect(jsonPath("$.fields[0].field").value("annualRegistry.serviceArea"));
  }

  @Test
  @DisplayName("Deve retornar 409 ao criar paciente já existente")
  void shouldReturnConflictWhenPatientAlreadyExists() throws Exception {
   CreatePatientDTO patientDTO = createValidPatientRequest();
   CreateDocumentsDTO docsDTO = PatientCreator.createDocuments();

   when(patientService.createPatient(any(), any())).thenThrow(new PatientConflictException());

   MockMultipartFile patientPart = new MockMultipartFile("patient", "", MediaType.APPLICATION_JSON_VALUE, objectMapper.writeValueAsString(patientDTO).getBytes(StandardCharsets.UTF_8));

   mockMvc.perform(multipart(BASE_URL)
       .file(patientPart).file((MockMultipartFile) docsDTO.rg()).file((MockMultipartFile) docsDTO.cpf())
       .file((MockMultipartFile) docsDTO.proof_of_address()).file((MockMultipartFile) docsDTO.birth_certificate())
       .file((MockMultipartFile) docsDTO.photo()).file((MockMultipartFile) docsDTO.reports().getFirst())
       .header("Authorization", AuthTestHelper.bearerToken()).with(csrf()).contentType(MediaType.MULTIPART_FORM_DATA))
     .andExpect(status().isConflict());
  }

  @Test
  @DisplayName("Deve retornar 400 ao criar paciente com laudo em formato não permitido (.txt)")
  void shouldReturnBadRequestWhenReportHasInvalidFormat() throws Exception {
   CreatePatientDTO patientDTO = createValidPatientRequest();
   CreateDocumentsDTO docsDTO = PatientCreator.createDocuments();
   MockMultipartFile patientPart = new MockMultipartFile("patient", "", MediaType.APPLICATION_JSON_VALUE, objectMapper.writeValueAsString(patientDTO).getBytes(StandardCharsets.UTF_8));
   MockMultipartFile invalidReport = new MockMultipartFile("reports", "laudo.txt", "text/plain", "conteudo".getBytes());

   mockMvc.perform(multipart(BASE_URL)
       .file(patientPart).file((MockMultipartFile) docsDTO.rg()).file((MockMultipartFile) docsDTO.cpf())
       .file((MockMultipartFile) docsDTO.proof_of_address()).file((MockMultipartFile) docsDTO.birth_certificate())
       .file((MockMultipartFile) docsDTO.photo()).file(invalidReport)
       .header("Authorization", AuthTestHelper.bearerToken()).with(csrf()).contentType(MediaType.MULTIPART_FORM_DATA))
     .andExpect(status().isBadRequest())
     .andExpect(jsonPath("$.fields[0].field").value("reports"))
     .andExpect(jsonPath("$.fields[0].message").value("Formato de arquivo 'text/plain' não permitido. Formatos permitidos: PDF, JPG, PNG, DOCX, WEBP"));

   verifyNoInteractions(patientService);
  }

  @Test
  @DisplayName("Deve retornar 400 ao criar paciente com foto em PDF ou DOCX")
  void shouldReturnBadRequestWhenPhotoIsPdfOrDocxOnCreate() throws Exception {
   CreatePatientDTO patientDTO = createValidPatientRequest();
   CreateDocumentsDTO docsDTO = PatientCreator.createDocuments();
   MockMultipartFile patientPart = new MockMultipartFile("patient", "", MediaType.APPLICATION_JSON_VALUE, objectMapper.writeValueAsString(patientDTO).getBytes(StandardCharsets.UTF_8));
   MockMultipartFile pdfPhoto = new MockMultipartFile("photo", "foto.pdf", "application/pdf", "conteudo".getBytes());
   MockMultipartFile docxPhoto = new MockMultipartFile("photo", "foto.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "conteudo".getBytes());

   mockMvc.perform(multipart(BASE_URL)
       .file(patientPart).file((MockMultipartFile) docsDTO.rg()).file((MockMultipartFile) docsDTO.cpf())
       .file((MockMultipartFile) docsDTO.proof_of_address()).file((MockMultipartFile) docsDTO.birth_certificate())
       .file(pdfPhoto).file((MockMultipartFile) docsDTO.reports().getFirst())
       .header("Authorization", AuthTestHelper.bearerToken()).with(csrf()).contentType(MediaType.MULTIPART_FORM_DATA))
     .andExpect(status().isBadRequest())
     .andExpect(jsonPath("$.fields[0].field").value("photo"))
     .andExpect(jsonPath("$.fields[0].message").value("Formato de arquivo 'application/pdf' não permitido. Formatos permitidos: PNG, JPG, JPEG, WEBP"));

   mockMvc.perform(multipart(BASE_URL)
       .file(patientPart).file((MockMultipartFile) docsDTO.rg()).file((MockMultipartFile) docsDTO.cpf())
       .file((MockMultipartFile) docsDTO.proof_of_address()).file((MockMultipartFile) docsDTO.birth_certificate())
       .file(docxPhoto).file((MockMultipartFile) docsDTO.reports().getFirst())
       .header("Authorization", AuthTestHelper.bearerToken()).with(csrf()).contentType(MediaType.MULTIPART_FORM_DATA))
     .andExpect(status().isBadRequest())
     .andExpect(jsonPath("$.fields[0].field").value("photo"))
     .andExpect(jsonPath("$.fields[0].message").value("Formato de arquivo 'application/vnd.openxmlformats-officedocument.wordprocessingml.document' não permitido. Formatos permitidos: PNG, JPG, JPEG, WEBP"));

   verifyNoInteractions(patientService);
  }
 }

 @Nested
 @DisplayName("Cenários de Busca e Listagem (GET)")
 class BuscaEListagem {
  @Test
  @DisplayName("Deve buscar paciente por ID com sucesso (200)")
  void shouldRetrievePatientById() throws Exception {
   UUID id = UUID.randomUUID();
   PatientResponseDTO patientDTO = PatientCreator.createResponse();

   when(patientService.findPatientById(id)).thenReturn(patientDTO);

   mockMvc.perform(get(BASE_URL + "/{id}", id).header("Authorization", AuthTestHelper.bearerToken()).accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isOk())
     .andExpect(jsonPath("$.id").value(patientDTO.id().toString()));
  }

  @Test
  @DisplayName("Deve retornar 404 ao buscar paciente com ID inexistente")
  void shouldReturnNotFoundWhenPatientIdDoesNotExist() throws Exception {
   UUID id = UUID.randomUUID();
   when(patientService.findPatientById(id)).thenThrow(new PatientNotFoundException());

   mockMvc.perform(get(BASE_URL + "/{id}", id).header("Authorization", AuthTestHelper.bearerToken()).accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("Deve retornar todos os pacientes com paginação quando nenhum filtro for fornecido (200)")
  void shouldReturnAllPatientsWhenNoFilterProvided() throws Exception {
   PatientSummaryResponseDTO patient = PatientCreator.createSummaryResponse();
   Page<PatientSummaryResponseDTO> page = new PageImpl<>(List.of(patient), PageRequest.of(0, 10), 1);

   when(patientService.findPatientByFilter(anyMap(), any())).thenReturn(page);

   mockMvc.perform(get(BASE_URL).header("Authorization", AuthTestHelper.bearerToken()).accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isOk())
     .andExpect(jsonPath("$.content", hasSize(1)));
  }

  @Test
  @DisplayName("Deve repassar filtro 'name' ao serviço corretamente")
  void shouldPassNameFilterToService() throws Exception {
   when(patientService.findPatientByFilter(anyMap(), any())).thenReturn(Page.empty());
   mockMvc.perform(get(BASE_URL).header("Authorization", AuthTestHelper.bearerToken()).param("name", "João").accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isOk());
   @SuppressWarnings("unchecked") ArgumentCaptor<Map<String, String>> filtersCaptor = ArgumentCaptor.forClass(Map.class);
   verify(patientService).findPatientByFilter(filtersCaptor.capture(), any());
   assertEquals("João", filtersCaptor.getValue().get("name"));
  }

  @Test
  @DisplayName("Deve repassar filtro 'city' ao serviço corretamente")
  void shouldPassCityFilterToService() throws Exception {
   when(patientService.findPatientByFilter(anyMap(), any())).thenReturn(Page.empty());
   mockMvc.perform(get(BASE_URL).header("Authorization", AuthTestHelper.bearerToken()).param("city", "Campina").accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isOk());
   @SuppressWarnings("unchecked") ArgumentCaptor<Map<String, String>> filtersCaptor = ArgumentCaptor.forClass(Map.class);
   verify(patientService).findPatientByFilter(filtersCaptor.capture(), any());
   assertEquals("Campina", filtersCaptor.getValue().get("city"));
  }

  @Test
  @DisplayName("Deve repassar filtro 'disorder' ao serviço corretamente")
  void shouldPassDisorderFilterToService() throws Exception {
   when(patientService.findPatientByFilter(anyMap(), any())).thenReturn(Page.empty());
   mockMvc.perform(get(BASE_URL).header("Authorization", AuthTestHelper.bearerToken()).param("disorder", "Autista").accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isOk());
   @SuppressWarnings("unchecked") ArgumentCaptor<Map<String, String>> filtersCaptor = ArgumentCaptor.forClass(Map.class);
   verify(patientService).findPatientByFilter(filtersCaptor.capture(), any());
   assertEquals("Autista", filtersCaptor.getValue().get("disorder"));
  }

  @Test
  @DisplayName("Deve repassar filtro 'year' ao serviço corretamente")
  void shouldPassYearFilterToService() throws Exception {
   when(patientService.findPatientByFilter(anyMap(), any())).thenReturn(Page.empty());
   mockMvc.perform(get(BASE_URL).header("Authorization", AuthTestHelper.bearerToken()).param("year", "2024").accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isOk());
   @SuppressWarnings("unchecked") ArgumentCaptor<Map<String, String>> filtersCaptor = ArgumentCaptor.forClass(Map.class);
   verify(patientService).findPatientByFilter(filtersCaptor.capture(), any());
   assertEquals("2024", filtersCaptor.getValue().get("year"));
  }

  @Test
  @DisplayName("Deve repassar filtro 'treatmentType' ao serviço corretamente")
  void shouldPassTreatmentTypeFilterToService() throws Exception {
   when(patientService.findPatientByFilter(anyMap(), any())).thenReturn(Page.empty());
   mockMvc.perform(get(BASE_URL).header("Authorization", AuthTestHelper.bearerToken()).param("treatmentType", "Fisioterapia").accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isOk());
   @SuppressWarnings("unchecked") ArgumentCaptor<Map<String, String>> filtersCaptor = ArgumentCaptor.forClass(Map.class);
   verify(patientService).findPatientByFilter(filtersCaptor.capture(), any());
   assertEquals("Fisioterapia", filtersCaptor.getValue().get("treatmentType"));
  }

  @Test
  @DisplayName("Deve remover filtros em branco antes de repassar ao serviço")
  void shouldRemoveBlankFilters() throws Exception {
   when(patientService.findPatientByFilter(anyMap(), any())).thenReturn(Page.empty());
   mockMvc.perform(get(BASE_URL).header("Authorization", AuthTestHelper.bearerToken()).param("name", "   ").param("city", "").accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isOk());
   @SuppressWarnings("unchecked") ArgumentCaptor<Map<String, String>> filtersCaptor = ArgumentCaptor.forClass(Map.class);
   verify(patientService).findPatientByFilter(filtersCaptor.capture(), any());
   assertEquals(0, filtersCaptor.getValue().size());
  }

  @Test
  @DisplayName("Deve retornar os ids dos pacientes com alerta de faltas (200)")
  void shouldReturnAbsenceAlertPatientIds() throws Exception {
   UUID first = UUID.randomUUID();
   UUID second = UUID.randomUUID();
   when(patientService.findAbsenceAlertPatientIds(3)).thenReturn(List.of(first, second));

   mockMvc.perform(get(BASE_URL + "/absence-alert-ids").header("Authorization", AuthTestHelper.bearerToken()).param("minAbsences", "3").accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isOk())
     .andExpect(jsonPath("$", hasSize(2)))
     .andExpect(jsonPath("$[0]").value(first.toString()));
  }

  @ParameterizedTest(name = "minAbsences={0} deve retornar 400")
  @ValueSource(strings = {"0", "-1"})
  @DisplayName("Deve retornar 400 quando minAbsences do alerta de faltas for menor que 1")
  void shouldReturnBadRequestWhenAbsenceAlertMinAbsencesIsInvalid(String minAbsences) throws Exception {
   mockMvc.perform(get(BASE_URL + "/absence-alert-ids").header("Authorization", AuthTestHelper.bearerToken()).param("minAbsences", minAbsences).accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isBadRequest());

   verifyNoInteractions(patientService);
  }

  @Test
  @DisplayName("Deve aceitar minAbsences igual a 1 no alerta de faltas (200)")
  void shouldAcceptMinimumValidAbsenceAlertMinAbsences() throws Exception {
   when(patientService.findAbsenceAlertPatientIds(1)).thenReturn(List.of());

   mockMvc.perform(get(BASE_URL + "/absence-alert-ids").header("Authorization", AuthTestHelper.bearerToken()).param("minAbsences", "1").accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isOk());

   verify(patientService).findAbsenceAlertPatientIds(1);
  }

  @Test
  @DisplayName("Deve retornar pacientes com faltas com sucesso (200)")
  void shouldReturnPatientsWithAbsences() throws Exception {
   when(patientService.findPatientsWithAbsences(any(), any(), any())).thenReturn(Page.empty());
   mockMvc.perform(get(BASE_URL + "/with-absences").header("Authorization", AuthTestHelper.bearerToken()).param("minAbsences", "2").accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isOk());
  }
 }

 @Nested
 @DisplayName("Cenários de Atualização de Dados e Foto (PUT / Multipart)")
 class Atualizacao {
  @Test
  @DisplayName("Deve atualizar o paciente com sucesso (200)")
  void shouldUpdatePatientSuccessfully() throws Exception {
   UUID id = UUID.randomUUID();
   var updateDTO = PatientCreator.createUpdatePayload();
   PatientResponseDTO responseDTO = PatientCreator.createResponse();

   when(patientService.updatePatient(id, updateDTO)).thenReturn(responseDTO);

   mockMvc.perform(put(BASE_URL + "/{id}", id).header("Authorization", AuthTestHelper.bearerToken())
       .content(objectMapper.writeValueAsString(updateDTO)).contentType(MediaType.APPLICATION_JSON).with(csrf()))
     .andExpect(status().isOk())
     .andExpect(jsonPath("$.id").value(responseDTO.id().toString()));
  }

  @Test
  @DisplayName("Deve atualizar o paciente sem NIS com sucesso (200)")
  void shouldUpdatePatientWithoutNisSuccessfully() throws Exception {
   UUID id = UUID.randomUUID();
   var updateDTO = PatientCreator.createUpdatePayloadWithoutNis();
   PatientResponseDTO responseDTO = PatientCreator.createResponse();

   when(patientService.updatePatient(id, updateDTO)).thenReturn(responseDTO);

   mockMvc.perform(put(BASE_URL + "/{id}", id).header("Authorization", AuthTestHelper.bearerToken())
       .content(objectMapper.writeValueAsString(updateDTO)).contentType(MediaType.APPLICATION_JSON).with(csrf()))
     .andExpect(status().isOk())
     .andExpect(jsonPath("$.id").value(responseDTO.id().toString()));
  }

  @Test
  @DisplayName("Deve atualizar o paciente com parente sem profissão com sucesso (200)")
  void shouldUpdatePatientWithoutParentProfessionSuccessfully() throws Exception {
   UUID id = UUID.randomUUID();
   UpdatePatientDTO updateDTO = new UpdatePatientDTO(
     "João da Silva Editado", "Brasileira", LocalDate.of(2010, 1, 1), "8399999999",
     "123456", "Cartório Novo", "10", "A", "123456", LocalDate.of(2015, 1, 1),
     "SSP/PB", "529.982.247-25", "123456789", "12345", true,
     true,
     createAddress(),
     new UpdateGuardianDTO("Mãe", "8399999999", "MÃE", createAddress()),
     List.of(new UpdateParentDTO("Pai", "123456", "529.982.247-25", null, true, "PAI"))
   );
   PatientResponseDTO responseDTO = PatientCreator.createResponse();

   when(patientService.updatePatient(id, updateDTO)).thenReturn(responseDTO);

   mockMvc.perform(put(BASE_URL + "/{id}", id).header("Authorization", AuthTestHelper.bearerToken())
       .content(objectMapper.writeValueAsString(updateDTO)).contentType(MediaType.APPLICATION_JSON).with(csrf()))
     .andExpect(status().isOk())
     .andExpect(jsonPath("$.id").value(responseDTO.id().toString()));
  }

  @Test
  @DisplayName("Deve retornar 400 ao atualizar paciente com dados inválidos")
  void shouldReturnBadRequestWhenUpdateDataIsInvalid() throws Exception {
   mockMvc.perform(put(BASE_URL + "/{id}", UUID.randomUUID()).header("Authorization", AuthTestHelper.bearerToken())
       .content(objectMapper.writeValueAsString(PatientCreator.createInvalidUpdateRequest())).contentType(MediaType.APPLICATION_JSON).with(csrf()))
     .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("Deve aceitar edição com isPatient ausente para preservar o valor atual")
  void shouldAcceptUpdateWithMissingIsPatient() throws Exception {
   UpdatePatientDTO valid = PatientCreator.createUpdatePayload();
   UpdatePatientDTO request = new UpdatePatientDTO(valid.fullName(), valid.nationality(), valid.birthDate(), valid.contact(),
     valid.birthCertificateNumber(), valid.registryOffice(), valid.fls(), valid.book(), valid.rg(), valid.issueDate(),
     valid.issuingAgency(), valid.cpf(), valid.cns(), valid.nis(), false, null, valid.address(), valid.guardian(), valid.parents());
   ObjectNode updateJson = objectMapper.valueToTree(request);
   updateJson.remove("isPatient");
   UUID id = UUID.randomUUID();
   when(patientService.updatePatient(eq(id), any(UpdatePatientDTO.class))).thenReturn(PatientCreator.createResponse());

   mockMvc.perform(put(BASE_URL + "/{id}", id).header("Authorization", AuthTestHelper.bearerToken())
       .content(objectMapper.writeValueAsString(updateJson)).contentType(MediaType.APPLICATION_JSON).with(csrf()))
     .andExpect(status().isOk());
  }

  @Test
  @DisplayName("Deve retornar 404 ao tentar atualizar um paciente inexistente")
  void shouldReturnNotFoundWhenUpdatingNonExistentPatient() throws Exception {
   UUID id = UUID.randomUUID();
   var updateDTO = PatientCreator.createUpdatePayload();

   when(patientService.updatePatient(id, updateDTO)).thenThrow(new PatientNotFoundException());

   mockMvc.perform(put(BASE_URL + "/{id}", id).header("Authorization", AuthTestHelper.bearerToken())
       .content(objectMapper.writeValueAsString(updateDTO)).contentType(MediaType.APPLICATION_JSON).with(csrf()))
     .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("Deve atualizar a foto do paciente com sucesso (200)")
  void shouldUpdatePatientPhotoSuccessfully() throws Exception {
   UUID id = UUID.randomUUID();
   PatientResponseDTO responseDTO = PatientCreator.createResponse();

   when(patientService.updatePatientPhoto(eq(id), any())).thenReturn(responseDTO);

   MockMultipartFile photo = new MockMultipartFile("photo", "photo.jpg", "image/jpeg", "img".getBytes());

   mockMvc.perform(multipart(BASE_URL + "/{id}/photo", id).file(photo).with(request -> { request.setMethod("PUT"); return request; })
       .header("Authorization", AuthTestHelper.bearerToken()).with(csrf()))
     .andExpect(status().isOk())
     .andExpect(jsonPath("$.id").value(responseDTO.id().toString()));
  }

  @Test
  @DisplayName("Deve retornar 404 ao atualizar foto de paciente inexistente")
  void shouldReturnNotFoundWhenUpdatingPhotoOfNonExistentPatient() throws Exception {
   UUID id = UUID.randomUUID();
   when(patientService.updatePatientPhoto(eq(id), any())).thenThrow(new PatientNotFoundException());
   MockMultipartFile photo = new MockMultipartFile("photo", "photo.jpg", "image/jpeg", "img".getBytes());

   mockMvc.perform(multipart(BASE_URL + "/{id}/photo", id).file(photo).with(request -> { request.setMethod("PUT"); return request; })
       .header("Authorization", AuthTestHelper.bearerToken()).with(csrf()))
     .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("Deve retornar 400 ao atualizar foto do paciente com arquivo que não seja imagem (PDF, DOCX ou TXT)")
  void shouldReturnBadRequestWhenUpdatingPhotoWithInvalidFormat() throws Exception {
   UUID id = UUID.randomUUID();
   MockMultipartFile pdfPhoto = new MockMultipartFile("photo", "foto.pdf", "application/pdf", "pdf".getBytes());
   MockMultipartFile docxPhoto = new MockMultipartFile("photo", "foto.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "docx".getBytes());
   MockMultipartFile txtPhoto = new MockMultipartFile("photo", "foto.txt", "text/plain", "txt".getBytes());

   mockMvc.perform(multipart(BASE_URL + "/{id}/photo", id).file(pdfPhoto).with(request -> { request.setMethod("PUT"); return request; })
       .header("Authorization", AuthTestHelper.bearerToken()).with(csrf()))
     .andExpect(status().isBadRequest())
     .andExpect(jsonPath("$.fields[0].field").value("photo"))
     .andExpect(jsonPath("$.fields[0].message").value("Formato de arquivo 'application/pdf' não permitido. Formatos permitidos: PNG, JPG, JPEG, WEBP"));

   mockMvc.perform(multipart(BASE_URL + "/{id}/photo", id).file(docxPhoto).with(request -> { request.setMethod("PUT"); return request; })
       .header("Authorization", AuthTestHelper.bearerToken()).with(csrf()))
     .andExpect(status().isBadRequest())
     .andExpect(jsonPath("$.fields[0].field").value("photo"))
     .andExpect(jsonPath("$.fields[0].message").value("Formato de arquivo 'application/vnd.openxmlformats-officedocument.wordprocessingml.document' não permitido. Formatos permitidos: PNG, JPG, JPEG, WEBP"));

   mockMvc.perform(multipart(BASE_URL + "/{id}/photo", id).file(txtPhoto).with(request -> { request.setMethod("PUT"); return request; })
       .header("Authorization", AuthTestHelper.bearerToken()).with(csrf()))
     .andExpect(status().isBadRequest())
     .andExpect(jsonPath("$.fields[0].field").value("photo"))
     .andExpect(jsonPath("$.fields[0].message").value("Formato de arquivo 'text/plain' não permitido. Formatos permitidos: PNG, JPG, JPEG, WEBP"));

   verifyNoInteractions(patientService);
  }
 }

 @Nested
 @DisplayName("Cenários de Exclusão/Inativação (PATCH)")
 class ExclusaoInativacao {
  @Test
  @DisplayName("Deve realizar deleção lógica (inativar) com sucesso (204)")
  void shouldPerformLogicalDeletionSuccessfully() throws Exception {
   UUID id = UUID.randomUUID();
   doNothing().when(patientService).deletePatient(id);

   mockMvc.perform(patch(BASE_URL + "/{id}", id).header("Authorization", AuthTestHelper.bearerToken()).with(csrf()))
     .andExpect(status().isNoContent());
  }

  @Test
  @DisplayName("Deve retornar 404 ao tentar inativar ID inexistente")
  void shouldReturnNotFoundWhenDeletingNonExistentPatient() throws Exception {
   UUID id = UUID.randomUUID();
   doThrow(new PatientNotFoundException()).when(patientService).deletePatient(id);

   mockMvc.perform(patch(BASE_URL + "/{id}", id).header("Authorization", AuthTestHelper.bearerToken()).with(csrf()))
     .andExpect(status().isNotFound());
  }
 }

 @Nested
 @DisplayName("Opções de Filtros Disponíveis (GET /filtros/*)")
 class FiltrosOptions {
  @Test
  @DisplayName("Deve listar transtornos disponíveis para filtro")
  void shouldListAvailableDisordersForFilter() throws Exception {
   when(disorderApplicationService.findAllDisorders()).thenReturn(List.of(new DisorderResponseDTO(UUID.randomUUID(), "TEA", true), new DisorderResponseDTO(UUID.randomUUID(), "TDAH", true)));
   mockMvc.perform(get(BASE_URL + "/filtros/transtornos").header("Authorization", AuthTestHelper.bearerToken()).accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2))).andExpect(jsonPath("$[0]").value("TEA"));
  }

  @Test
  @DisplayName("Deve listar anos disponíveis para filtro")
  void shouldListAvailableYearsForFilter() throws Exception {
   when(annualRegistryApplicationService.findAllRegistryYears()).thenReturn(List.of("2024", "2025"));
   mockMvc.perform(get(BASE_URL + "/filtros/anos").header("Authorization", AuthTestHelper.bearerToken()).accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2))).andExpect(jsonPath("$[0]").value("2024"));
  }

  @Test
  @DisplayName("Deve listar cidades disponíveis para filtro")
  void shouldListAvailableCitiesForFilter() throws Exception {
   when(patientService.findAllPatientCities()).thenReturn(List.of("Campina Grande", "Esperança"));
   mockMvc.perform(get(BASE_URL + "/filtros/cidades").header("Authorization", AuthTestHelper.bearerToken()).accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2))).andExpect(jsonPath("$[0]").value("Campina Grande"));
  }

  @Test
  @DisplayName("Deve listar tipos de atendimento disponíveis para filtro")
  void shouldListAvailableServiceAreas() throws Exception {
   when(serviceAreaApplicationService.findAllServiceAreas()).thenReturn(List.of(new ServiceAreaResponseDTO(1, "Fisioterapia"), new ServiceAreaResponseDTO(2, "Nutrição")));
   mockMvc.perform(get(BASE_URL + "/filtros/tipos-atendimento").header("Authorization", AuthTestHelper.bearerToken()).accept(MediaType.APPLICATION_JSON))
     .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2))).andExpect(jsonPath("$[0]").value("Fisioterapia"));
  }
 }
}
