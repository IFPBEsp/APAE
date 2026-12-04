package br.org.apae.api.controllers.patient;

import br.org.apae.api.auth.application.internal.UserService;
import br.org.apae.api.auth.infrastructure.security.JwtProvider;
import br.org.apae.api.auth.infrastructure.security.RestAccessDeniedHandler;
import br.org.apae.api.auth.infrastructure.security.RestAuthenticationEntryPoint;
import br.org.apae.api.auth.infrastructure.security.SecurityConfiguration;
import br.org.apae.api.common.exceptions.handler.GlobalExceptionHandler;
import br.org.apae.api.common.dto.patient.response.documents.DocumentWithUrlResponseDTO;
import br.org.apae.api.documents.application.interfaces.DocumentApplicationService;
import br.org.apae.api.documents.domain.enums.DocumentCategory;
import br.org.apae.api.documents.domain.enums.DocumentType;
import br.org.apae.api.documents.interfaces.dto.DocumentDTO;
import br.org.apae.api.patient.application.internal.PatientDomainService;
import br.org.apae.api.patient.domain.exceptions.PatientNotFoundException;
import br.org.apae.api.helpers.AuthTestHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.data.web.config.EnableSpringDataWebSupport;
import org.springframework.data.web.config.SpringDataWebConfiguration;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Year;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.data.web.config.EnableSpringDataWebSupport.PageSerializationMode.VIA_DTO;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = PatientDocumentsControllerImpl.class)
@AutoConfigureMockMvc(addFilters = true)
@Import({
        SpringDataWebConfiguration.class,
        SecurityConfiguration.class,
        GlobalExceptionHandler.class
})
@Tag("patient")
@Tag("unit")
@Tag("controller")
@Tag("documents")
public class PatientDocumentsControllerTest {

    @TestConfiguration
    @EnableSpringDataWebSupport(pageSerializationMode = VIA_DTO)
    static class ContextConfiguration {}

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DocumentApplicationService documentService;

    @MockitoBean
    private PatientDomainService patientDomainService;

    @MockitoBean
    private JwtProvider jwtProvider;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private RestAuthenticationEntryPoint restAuthenticationEntryPoint;

    @MockitoBean
    private RestAccessDeniedHandler restAccessDeniedHandler;

    private static final String BASE_URL = "/patients/{id}/documents";

    @BeforeEach
    void setupAuth() {
        AuthTestHelper.mockAuthenticatedUser(jwtProvider, userService);
    }

    @AfterEach
    void tearDown() {
        Mockito.reset(documentService, jwtProvider, userService);
    }

    private DocumentDTO document(UUID patientId, DocumentCategory category) {
        return new DocumentDTO(
                UUID.randomUUID(),
                "document.pdf",
                category,
                DocumentType.MEDICAL_REPORT,
                patientId.toString(),
                Year.now());
    }

    static Stream<Arguments> documentsEndpoints() {
        return Stream.of(
                Arguments.of("/patients/{id}/documents/medicals", DocumentCategory.MEDICAL),
                Arguments.of("/patients/{id}/documents/personals", DocumentCategory.PERSONAL),
                Arguments.of("/patients/{id}/documents/schools", DocumentCategory.SCHOOL));
    }

    @Nested
    @DisplayName("Cenários de Criação")
    class Criacao {

            @Test
            @DisplayName("Deve fazer upload do documento com sucesso (201)")
            void shouldUploadDocumentSuccessfully() throws Exception {
            UUID patientId = UUID.randomUUID();
            MockMultipartFile file = new MockMultipartFile(
                    "file", "document.pdf", "application/pdf", "content".getBytes());

            mockMvc.perform(
                            multipart(BASE_URL, patientId)
                                    .file(file)
                                    .param("category", "MEDICAL")
                                    .param("type", "MEDICAL_REPORT")
                                    .header("Authorization", AuthTestHelper.bearerToken())
                                    .with(csrf()))
                    .andDo(new DebugResultHandler())
                    .andExpect(status().isCreated());
            }

            @Test
            @DisplayName("Deve retornar erro quando o serviço falhar durante o upload")
            void shouldReturnErrorWhenServiceFailsDuringUpload() throws Exception {
            UUID patientId = UUID.randomUUID();
            MockMultipartFile file = new MockMultipartFile(
                    "file", "document.pdf", "application/pdf", "content".getBytes());

            doThrow(new RuntimeException("Service error"))
                    .when(documentService)
                    .putDocument(any());

            mockMvc.perform(
                            multipart(BASE_URL, patientId)
                                    .file(file)
                                    .param("category", "MEDICAL")
                                    .param("type", "MEDICAL_REPORT")
                                    .header("Authorization", AuthTestHelper.bearerToken())
                                    .with(csrf()))
                    .andExpect(status().isInternalServerError());
            }

            @Test
            @DisplayName("Deve retornar 400 ao enviar documento em formato não permitido (.txt)")
            void shouldReturnBadRequestWhenUploadingDocumentWithInvalidFormat() throws Exception {
            UUID patientId = UUID.randomUUID();
            MockMultipartFile invalidFile = new MockMultipartFile(
                    "file", "teste.txt", "text/plain", "conteudo".getBytes());

            mockMvc.perform(
                            multipart(BASE_URL, patientId)
                                    .file(invalidFile)
                                    .param("category", "MEDICAL")
                                    .param("type", "MEDICAL_REPORT")
                                    .header("Authorization", AuthTestHelper.bearerToken())
                                    .with(csrf()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fields[0].field").value("file"))
                    .andExpect(jsonPath("$.fields[0].message").value(
                            "Formato de arquivo 'text/plain' não permitido. Formatos permitidos: PDF, JPG, PNG, DOCX, WEBP"));

            verify(documentService, never()).putDocument(any());
            }

    }

    @Nested
    @DisplayName("Cenários de Busca e Listagem")
    class BuscaEListagem {

            @ParameterizedTest(name = "Deve retornar documentos com sucesso para o endpoint {0}")
            @MethodSource("br.org.apae.api.controllers.patient.PatientDocumentsControllerTest#documentsEndpoints")
            void shouldReturnDocumentsSuccessfully(String endpoint, DocumentCategory category) throws Exception {
            UUID patientId = UUID.randomUUID();

            when(documentService.listDocuments(any())).thenReturn(List.of(document(patientId, category)));
            DocumentWithUrlResponseDTO urlResponse = new DocumentWithUrlResponseDTO(
                    UUID.randomUUID(), "document.pdf", category,
                    DocumentType.MEDICAL_REPORT, patientId.toString(), Year.now(), "http://presigned-url");
            when(documentService.generatePresignedUrl(any(), any())).thenReturn(urlResponse);

            mockMvc.perform(get(endpoint, patientId)
                            .header("Authorization", AuthTestHelper.bearerToken()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].url").value("http://presigned-url"));
            }

            @ParameterizedTest(name = "Deve cobrir a exceção quando a geração da URL pre-assinada falhar para o endpoint {0}")
            @MethodSource("br.org.apae.api.controllers.patient.PatientDocumentsControllerTest#documentsEndpoints")
            void shouldCoverCatchWhenPresignedUrlFails(String endpoint, DocumentCategory category) throws Exception {
            UUID patientId = UUID.randomUUID();

            when(documentService.listDocuments(any())).thenReturn(List.of(document(patientId, category)));
            when(documentService.generatePresignedUrl(any(), any())).thenReturn(null);

            mockMvc.perform(get(endpoint, patientId)
                            .header("Authorization", AuthTestHelper.bearerToken()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
            }

            @Test
            @DisplayName("Deve substituir um documento com sucesso (200)")
            void shouldReplaceDocumentSuccessfully() throws Exception {
            UUID patientId = UUID.randomUUID();
            UUID documentId = UUID.randomUUID();
            DocumentDTO existingDoc = new DocumentDTO(
                    documentId, "old-document.pdf", DocumentCategory.MEDICAL,
                    DocumentType.MEDICAL_REPORT, patientId.toString(), Year.now());
            DocumentDTO replacedDoc = new DocumentDTO(
                    UUID.randomUUID(), "new-document.pdf", DocumentCategory.MEDICAL,
                    DocumentType.MEDICAL_REPORT, patientId.toString(), Year.now());

            when(documentService.listDocuments(any())).thenReturn(List.of(existingDoc));
            when(documentService.putDocument(any())).thenReturn(replacedDoc);
            doNothing().when(documentService).removeDocument(any());
            DocumentWithUrlResponseDTO urlResponse = new DocumentWithUrlResponseDTO(
                    replacedDoc.id(), replacedDoc.name(), replacedDoc.category(),
                    replacedDoc.type(), patientId.toString(), replacedDoc.year(), "http://presigned-url");
            when(documentService.generatePresignedUrl(any(), any())).thenReturn(urlResponse);

            MockMultipartFile file = new MockMultipartFile(
                    "file", "new-document.pdf", "application/pdf", "content".getBytes());

            mockMvc.perform(multipart(BASE_URL + "/{documentId}", patientId, documentId)
                            .file(file)
                            .with(request -> { request.setMethod("PATCH"); return request; })
                            .header("Authorization", AuthTestHelper.bearerToken())
                            .with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.url").value("http://presigned-url"));
            }

            @Test
            @DisplayName("Deve substituir um documento pessoal com sucesso (200)")
            void shouldReplacePersonalDocumentSuccessfully() throws Exception {
            UUID patientId = UUID.randomUUID();
            UUID documentId = UUID.randomUUID();
            DocumentDTO existingDoc = new DocumentDTO(
                    documentId, "old-rg.pdf", DocumentCategory.PERSONAL,
                    DocumentType.RG, patientId.toString(), Year.now());
            DocumentDTO replacedDoc = new DocumentDTO(
                    UUID.randomUUID(), "new-rg.pdf", DocumentCategory.PERSONAL,
                    DocumentType.RG, patientId.toString(), Year.now());

            when(documentService.listDocuments(argThat(args -> args != null && args.category() == DocumentCategory.MEDICAL)))
                    .thenReturn(List.of());
            when(documentService.listDocuments(argThat(args -> args != null && args.category() == DocumentCategory.PERSONAL)))
                    .thenReturn(List.of(existingDoc));
            when(documentService.putDocument(any())).thenReturn(replacedDoc);
            doNothing().when(documentService).removeDocument(any());
            when(documentService.generatePresignedUrl(any(), any())).thenReturn(
                    new DocumentWithUrlResponseDTO(replacedDoc.id(), replacedDoc.name(),
                            replacedDoc.category(), replacedDoc.type(), patientId.toString(),
                            replacedDoc.year(), "http://presigned-url"));

            MockMultipartFile file = new MockMultipartFile(
                    "file", "new-rg.pdf", "application/pdf", "content".getBytes());

            mockMvc.perform(multipart(BASE_URL + "/{documentId}", patientId, documentId)
                            .file(file)
                            .with(request -> { request.setMethod("PATCH"); return request; })
                            .header("Authorization", AuthTestHelper.bearerToken())
                            .with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.category").value("PERSONAL"))
                    .andExpect(jsonPath("$.type").value("RG"))
                    .andExpect(jsonPath("$.url").value("http://presigned-url"));

            verify(documentService).removeDocument(argThat(args ->
                    args.id().equals(documentId) && args.category() == DocumentCategory.PERSONAL));
            }

            @Test
            @DisplayName("Deve retornar 400 ao tentar substituir a foto do paciente")
            void shouldRejectReplacingPatientPhoto() throws Exception {
            UUID patientId = UUID.randomUUID();
            UUID documentId = UUID.randomUUID();
            DocumentDTO photo = new DocumentDTO(
                    documentId, "patient-photo.png", DocumentCategory.PERSONAL,
                    DocumentType.PHOTO, patientId.toString(), Year.now());

            when(documentService.listDocuments(argThat(args -> args != null && args.category() == DocumentCategory.MEDICAL)))
                    .thenReturn(List.of());
            when(documentService.listDocuments(argThat(args -> args != null && args.category() == DocumentCategory.PERSONAL)))
                    .thenReturn(List.of(photo));

            MockMultipartFile file = new MockMultipartFile(
                    "file", "replacement.pdf", "application/pdf", "content".getBytes());

            mockMvc.perform(multipart(BASE_URL + "/{documentId}", patientId, documentId)
                            .file(file)
                            .with(request -> { request.setMethod("PATCH"); return request; })
                            .header("Authorization", AuthTestHelper.bearerToken())
                            .with(csrf()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.message").value(
                            "Tipo de documento não permitido para substituição"));

            verify(documentService, never()).putDocument(any());
            verify(documentService, never()).removeDocument(any());
            }

            @Test
            @DisplayName("Deve retornar 400 ao substituir documento por arquivo em formato não permitido (.txt)")
            void shouldReturnBadRequestWhenReplacingDocumentWithInvalidFormat() throws Exception {
            UUID patientId = UUID.randomUUID();
            UUID documentId = UUID.randomUUID();
            MockMultipartFile invalidFile = new MockMultipartFile(
                    "file", "teste.txt", "text/plain", "content".getBytes());

            mockMvc.perform(multipart(BASE_URL + "/{documentId}", patientId, documentId)
                            .file(invalidFile)
                            .with(request -> { request.setMethod("PATCH"); return request; })
                            .header("Authorization", AuthTestHelper.bearerToken())
                            .with(csrf()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fields[0].field").value("file"))
                    .andExpect(jsonPath("$.fields[0].message").value(
                            "Formato de arquivo 'text/plain' não permitido. Formatos permitidos: PDF, JPG, PNG, DOCX, WEBP"));

            verify(documentService, never()).putDocument(any());
            }

            @Test
            @DisplayName("Deve retornar 404 ao substituir documento inexistente (ResponseStatusException tratada pelo GlobalExceptionHandler)")
            void shouldReturnErrorWhenReplacingNonExistentDocument() throws Exception {
            UUID patientId = UUID.randomUUID();
            UUID documentId = UUID.randomUUID();

            when(documentService.listDocuments(any())).thenReturn(List.of());

            MockMultipartFile file = new MockMultipartFile(
                    "file", "new-document.pdf", "application/pdf", "content".getBytes());

            mockMvc.perform(multipart(BASE_URL + "/{documentId}", patientId, documentId)
                            .file(file)
                            .with(request -> { request.setMethod("PATCH"); return request; })
                            .header("Authorization", AuthTestHelper.bearerToken())
                            .with(csrf()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.message").value("Documento não encontrado"));
            }

            @Test
            @DisplayName("Deve buscar documento pelo nome com sucesso (200)")
            void shouldFindDocumentByNameSuccessfully() throws Exception {
            UUID patientId = UUID.randomUUID();
            String documentName = "laudo-medico.pdf";

            DocumentWithUrlResponseDTO urlResponse = new DocumentWithUrlResponseDTO(
                    null, documentName, DocumentCategory.ABSENCE,
                    DocumentType.ATTACHMENTANY, patientId.toString(), Year.now(), "http://presigned-url");
            when(documentService.generatePresignedUrl(any(), any())).thenReturn(urlResponse);

            mockMvc.perform(get(BASE_URL + "/download", patientId)
                            .header("Authorization", AuthTestHelper.bearerToken())
                            .param("documentName", documentName))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.name").value(documentName))
                    .andExpect(jsonPath("$.url").value("http://presigned-url"));
            }

            @Test
            @DisplayName("Deve retornar erro ao buscar documento quando o serviço falhar")
            void shouldReturnErrorWhenFindByNameServiceFails() throws Exception {
            UUID patientId = UUID.randomUUID();

            when(documentService.generatePresignedUrl(any(), any())).thenReturn(null);

            mockMvc.perform(get(BASE_URL + "/download", patientId)
                            .header("Authorization", AuthTestHelper.bearerToken())
                            .param("documentName", "laudo.pdf"))
                    .andExpect(status().isInternalServerError());
            }
    }

    @Nested
    @DisplayName("Cenários de Login")
    class Login {

            @Test
            @DisplayName("Deve falhar ao tentar fazer upload com categoria inválida (Retornar 400)")
            void shouldFailWhenCategoryIsInvalid() throws Exception {
            UUID patientId = UUID.randomUUID();
            MockMultipartFile file = new MockMultipartFile(
                    "file", "document.pdf", "application/pdf", "content".getBytes());

            mockMvc.perform(
                            multipart(BASE_URL, patientId)
                                    .file(file)
                                    .param("category", "INVALID")
                                    .param("type", "MEDICAL_REPORT")
                                    .header("Authorization", AuthTestHelper.bearerToken())
                                    .with(csrf()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Categoria de documento inválida: INVALID"));
            }

            @Test
            @DisplayName("Deve falhar ao tentar fazer upload com tipo inválido (Retornar 400)")
            void shouldFailWhenTypeIsInvalid() throws Exception {
            UUID patientId = UUID.randomUUID();
            MockMultipartFile file = new MockMultipartFile(
                    "file", "document.pdf", "application/pdf", "content".getBytes());

            mockMvc.perform(
                            multipart(BASE_URL, patientId)
                                    .file(file)
                                    .param("category", "MEDICAL")
                                    .param("type", "INVALID")
                                    .header("Authorization", AuthTestHelper.bearerToken())
                                    .with(csrf()))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value("Tipo de documento inválido: INVALID"));
            }

            @Test
            @DisplayName("Deve retornar 404 quando o paciente não for encontrado ao enviar documento")
            void shouldReturnNotFoundWhenUploadingDocumentForNonExistentPatient() throws Exception {
            UUID patientId = UUID.randomUUID();
            MockMultipartFile file = new MockMultipartFile(
                    "file", "document.pdf", "application/pdf", "content".getBytes());

            when(patientDomainService.getByIdOrThrow(patientId)).thenThrow(new PatientNotFoundException());

            mockMvc.perform(
                            multipart(BASE_URL, patientId)
                                    .file(file)
                                    .param("category", "MEDICAL")
                                    .param("type", "MEDICAL_REPORT")
                                    .header("Authorization", AuthTestHelper.bearerToken())
                                    .with(csrf()))
                    .andExpect(status().isNotFound());

            verify(documentService, never()).putDocument(any());
            }

            @ParameterizedTest(name = "Deve retornar 404 quando o paciente não for encontrado para o endpoint {0}")
            @MethodSource("br.org.apae.api.controllers.patient.PatientDocumentsControllerTest#documentsEndpoints")
            void shouldReturnErrorWhenPatientNotFound(String endpoint, DocumentCategory category) throws Exception {
            UUID patientId = UUID.randomUUID();

            when(patientDomainService.getByIdOrThrow(patientId)).thenThrow(new PatientNotFoundException());

            mockMvc.perform(get(endpoint, patientId)
                            .header("Authorization", AuthTestHelper.bearerToken()))
                    .andExpect(status().isNotFound());
            }

    }

}
