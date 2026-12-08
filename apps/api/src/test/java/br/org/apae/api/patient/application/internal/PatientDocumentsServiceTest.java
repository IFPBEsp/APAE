
package br.org.apae.api.patient.application.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Year;
import java.util.List;
import java.util.UUID;

import br.org.apae.api.common.dto.patient.response.documents.DocumentWithUrlResponseDTO;
import br.org.apae.api.documents.application.interfaces.DocumentApplicationService;
import br.org.apae.api.documents.domain.enums.DocumentCategory;
import br.org.apae.api.documents.domain.enums.DocumentType;
import br.org.apae.api.documents.interfaces.dto.DocumentDTO;
import br.org.apae.api.documents.interfaces.dto.GetPresignedDocumentUrlArgsDTO;
import br.org.apae.api.documents.interfaces.dto.ListDocumentsArgsDTO;
import br.org.apae.api.documents.interfaces.dto.PutDocumentArgsDTO;
import br.org.apae.api.documents.interfaces.dto.RemoveDocumentArgsDTO;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class PatientDocumentsServiceTest {

    @Mock
    private DocumentApplicationService documentService;

    @InjectMocks
    private PatientDocumentsService patientDocumentsService;

    private UUID patientId;

    @BeforeEach
    void setUp() {
        patientId = UUID.randomUUID();
    }

    @Test
    void shouldReturnNullWhenPatientHasNoPhoto() throws Exception {
        when(documentService.listDocuments(any(ListDocumentsArgsDTO.class)))
                .thenReturn(List.of());

        String result = patientDocumentsService.getPatientPhoto(patientId);

        assertNull(result);

        verify(documentService).listDocuments(any(ListDocumentsArgsDTO.class));
        verify(documentService, never())
                .getPresignedDocumentUrl(any(GetPresignedDocumentUrlArgsDTO.class));
    }

    
    @Test
    void shouldReturnPhotoUrlWhenPatientHasPhoto() throws Exception {
        DocumentDTO photo = new DocumentDTO(
                UUID.randomUUID(),
                "foto.png",
                DocumentCategory.PERSONAL,
                DocumentType.PHOTO,
                patientId.toString(),
                Year.now()
        );

        when(documentService.listDocuments(any(ListDocumentsArgsDTO.class)))
                .thenReturn(List.of(photo));

        when(documentService.getPresignedDocumentUrl(
                any(GetPresignedDocumentUrlArgsDTO.class)))
                .thenReturn("https://storage.example.com/foto.png");

        String result = patientDocumentsService.getPatientPhoto(patientId);

        assertEquals("https://storage.example.com/foto.png", result);

        verify(documentService).getPresignedDocumentUrl(
                org.mockito.ArgumentMatchers.argThat(args ->
                        args.owner().equals(patientId.toString())
                                && args.name().equals("foto.png")
                                && args.expiry() == 3600
                )
        );
    }


    @Test
    void shouldReturnNullWhenSearchingPhotoFails() throws Exception {
        when(documentService.listDocuments(any(ListDocumentsArgsDTO.class)))
                .thenThrow(new RuntimeException("Erro na busca"));

        String result = patientDocumentsService.getPatientPhoto(patientId);

        assertNull(result);

        verify(documentService, never())
                .getPresignedDocumentUrl(any(GetPresignedDocumentUrlArgsDTO.class));
    }

    @Test
    void shouldReturnNullWhenGeneratingPhotoUrlFails() throws Exception {
        DocumentDTO photo = new DocumentDTO(
                UUID.randomUUID(),
                "foto.png",
                DocumentCategory.PERSONAL,
                DocumentType.PHOTO,
                patientId.toString(),
                Year.now()
        );

        when(documentService.listDocuments(any(ListDocumentsArgsDTO.class)))
                .thenReturn(List.of(photo));

        when(documentService.getPresignedDocumentUrl(
                any(GetPresignedDocumentUrlArgsDTO.class)))
                .thenThrow(new RuntimeException("Erro ao gerar URL"));

        String result = patientDocumentsService.getPatientPhoto(patientId);

        assertNull(result);

        verify(documentService).getPresignedDocumentUrl(
                any(GetPresignedDocumentUrlArgsDTO.class));
    }

    @Test
    @DisplayName("isReplaceable deve identificar exatamente os tipos permitidos por categoria")
    void isReplaceable_ShouldMatchAllowedCategoryAndTypes() {
        assertTrue(PatientDocumentsService.isReplaceable(DocumentCategory.MEDICAL, DocumentType.MEDICAL_REPORT));
        assertTrue(PatientDocumentsService.isReplaceable(DocumentCategory.PERSONAL, DocumentType.RG));
        assertTrue(PatientDocumentsService.isReplaceable(DocumentCategory.PERSONAL, DocumentType.CPF));
        assertTrue(PatientDocumentsService.isReplaceable(DocumentCategory.PERSONAL, DocumentType.BIRTH_CERTIFICATE));
        assertTrue(PatientDocumentsService.isReplaceable(DocumentCategory.PERSONAL, DocumentType.PROOF_OF_ADDRESS));

        assertFalse(PatientDocumentsService.isReplaceable(DocumentCategory.PERSONAL, DocumentType.PHOTO));
        assertFalse(PatientDocumentsService.isReplaceable(DocumentCategory.MEDICAL, DocumentType.EXAMINATION));
        assertFalse(PatientDocumentsService.isReplaceable(DocumentCategory.SCHOOL, DocumentType.OTHER));
        assertFalse(PatientDocumentsService.isReplaceable(DocumentCategory.PERSONAL, DocumentType.MEDICAL_REPORT));
        assertFalse(PatientDocumentsService.isReplaceable(null, DocumentType.RG));
        assertFalse(PatientDocumentsService.isReplaceable(DocumentCategory.PERSONAL, null));
    }

    @Test
    @DisplayName("replaceDocument deve substituir documento permitido, remover o antigo e retornar replaceable=true")
    void replaceDocument_ShouldReplaceAllowedDocumentSuccessfully() throws Exception {
        UUID documentId = UUID.randomUUID();
        UUID newDocumentId = UUID.randomUUID();
        Year docYear = Year.of(2025);
        DocumentDTO existing = new DocumentDTO(
                documentId, "DOCUMENTO_PESSOAL/2025/RG/" + documentId,
                DocumentCategory.PERSONAL, DocumentType.RG, patientId.toString(), docYear);
        DocumentDTO uploaded = new DocumentDTO(
                newDocumentId, "DOCUMENTO_PESSOAL/2025/RG/" + newDocumentId,
                DocumentCategory.PERSONAL, DocumentType.RG, patientId.toString(), docYear);

        when(documentService.listDocuments(argThat(args -> args != null && args.category() == DocumentCategory.MEDICAL)))
                .thenReturn(List.of());
        when(documentService.listDocuments(argThat(args -> args != null && args.category() == DocumentCategory.PERSONAL)))
                .thenReturn(List.of(existing));
        when(documentService.putDocument(any(PutDocumentArgsDTO.class))).thenReturn(uploaded);
        doNothing().when(documentService).removeDocument(any(RemoveDocumentArgsDTO.class));
        when(documentService.generatePresignedUrl(uploaded, Duration.ofHours(1)))
                .thenReturn(new DocumentWithUrlResponseDTO(
                        uploaded.id(), uploaded.name(), uploaded.category(),
                        uploaded.type(), uploaded.owner(), uploaded.year(), "https://storage/new-rg.pdf"));

        MockMultipartFile file = new MockMultipartFile(
                "file", "new-rg.pdf", "application/pdf", "novo-conteudo".getBytes());

        DocumentWithUrlResponseDTO result = patientDocumentsService.replaceDocument(patientId, documentId, file);

        assertNotNull(result);
        assertEquals(newDocumentId, result.id());
        assertEquals("https://storage/new-rg.pdf", result.url());
        assertTrue(result.replaceable());

        verify(documentService).putDocument(argThat(args ->
                args.owner().equals(patientId.toString())
                        && args.category() == DocumentCategory.PERSONAL
                        && args.type() == DocumentType.RG
                        && args.year().equals(docYear)
                        && args.size() == "novo-conteudo".getBytes().length));
        verify(documentService).removeDocument(argThat(args ->
                args.id().equals(documentId) && args.category() == DocumentCategory.PERSONAL));
    }

    @Test
    @DisplayName("replaceDocument deve recusar tipo não permitido com 400 sem enviar nem remover arquivos")
    void replaceDocument_ShouldRejectNonReplaceableDocumentType() throws Exception {
        UUID documentId = UUID.randomUUID();
        DocumentDTO photo = new DocumentDTO(
                documentId, "DOCUMENTO_PESSOAL/2026/FOTO/" + documentId,
                DocumentCategory.PERSONAL, DocumentType.PHOTO, patientId.toString(), Year.of(2026));

        when(documentService.listDocuments(argThat(args -> args != null && args.category() == DocumentCategory.MEDICAL)))
                .thenReturn(List.of());
        when(documentService.listDocuments(argThat(args -> args != null && args.category() == DocumentCategory.PERSONAL)))
                .thenReturn(List.of(photo));

        MockMultipartFile file = new MockMultipartFile(
                "file", "replacement.pdf", "application/pdf", "conteudo".getBytes());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> patientDocumentsService.replaceDocument(patientId, documentId, file));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertEquals("Tipo de documento não permitido para substituição", exception.getReason());
        verify(documentService, never()).putDocument(any());
        verify(documentService, never()).removeDocument(any());
    }

    @Test
    @DisplayName("replaceDocument deve retornar 404 quando o documento não existir")
    void replaceDocument_ShouldThrowNotFoundWhenDocumentDoesNotExist() throws Exception {
        UUID documentId = UUID.randomUUID();
        when(documentService.listDocuments(any(ListDocumentsArgsDTO.class))).thenReturn(List.of());

        MockMultipartFile file = new MockMultipartFile(
                "file", "new-report.pdf", "application/pdf", "conteudo".getBytes());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> patientDocumentsService.replaceDocument(patientId, documentId, file));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertEquals("Documento não encontrado", exception.getReason());
        verify(documentService, never()).putDocument(any());
        verify(documentService, never()).removeDocument(any());
    }

    @Test
    @DisplayName("replaceDocument deve desfazer o upload (rollback) quando a remoção do antigo falhar")
    void replaceDocument_ShouldRollbackUploadedDocumentWhenRemovalFails() throws Exception {
        UUID oldDocumentId = UUID.randomUUID();
        UUID uploadedDocumentId = UUID.randomUUID();
        Year docYear = Year.of(2026);
        DocumentDTO existing = new DocumentDTO(
                oldDocumentId, "DOCUMENTO_MEDICO/2026/LAUDO/" + oldDocumentId,
                DocumentCategory.MEDICAL, DocumentType.MEDICAL_REPORT, patientId.toString(), docYear);
        DocumentDTO uploaded = new DocumentDTO(
                uploadedDocumentId, "DOCUMENTO_MEDICO/2026/LAUDO/" + uploadedDocumentId,
                DocumentCategory.MEDICAL, DocumentType.MEDICAL_REPORT, patientId.toString(), docYear);

        when(documentService.listDocuments(argThat(args -> args != null && args.category() == DocumentCategory.MEDICAL)))
                .thenReturn(List.of(existing));
        when(documentService.putDocument(any(PutDocumentArgsDTO.class))).thenReturn(uploaded);
        doThrow(new RuntimeException("Falha ao remover antigo"))
                .when(documentService)
                .removeDocument(argThat(args -> args != null && oldDocumentId.equals(args.id())));
        doNothing()
                .when(documentService)
                .removeDocument(argThat(args -> args != null && uploadedDocumentId.equals(args.id())));

        MockMultipartFile file = new MockMultipartFile(
                "file", "new-report.pdf", "application/pdf", "conteudo".getBytes());

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> patientDocumentsService.replaceDocument(patientId, oldDocumentId, file));

        assertEquals("Erro ao substituir o documento", exception.getMessage());
        verify(documentService).removeDocument(argThat(args -> args != null && oldDocumentId.equals(args.id())));
        verify(documentService).removeDocument(argThat(args -> args != null && uploadedDocumentId.equals(args.id())));
        verify(documentService, never()).generatePresignedUrl(any(), any());
    }
}
