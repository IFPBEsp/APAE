package br.org.apae.api.patient.application.internal;

import br.org.apae.api.documents.application.interfaces.DocumentApplicationService;
import br.org.apae.api.documents.domain.enums.DocumentCategory;
import br.org.apae.api.documents.domain.enums.DocumentType;
import br.org.apae.api.documents.interfaces.dto.DocumentDTO;
import br.org.apae.api.documents.interfaces.dto.GetDocumentArgsDTO;
import br.org.apae.api.documents.interfaces.dto.ListDocumentsArgsDTO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.time.Year;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PatientDocumentsApplicationServiceImplTest {
    @Mock DocumentApplicationService documentService;
    @InjectMocks PatientDocumentsApplicationServiceImpl service;

    @Test
    void listsPatientDocumentsWithOwnerAndCategory() throws Exception {
        UUID patientId = UUID.randomUUID();
        DocumentCategory category = DocumentCategory.values()[0];
        DocumentDTO document = new DocumentDTO(UUID.randomUUID(), "doc.pdf", category,
                DocumentType.values()[0], patientId.toString(), Year.of(2025));
        when(documentService.listDocuments(org.mockito.ArgumentMatchers.any(ListDocumentsArgsDTO.class)))
                .thenReturn(List.of(document));

        assertEquals(List.of(document), service.findPatientDocuments(patientId, category));
        ArgumentCaptor<ListDocumentsArgsDTO> args = ArgumentCaptor.forClass(ListDocumentsArgsDTO.class);
        verify(documentService).listDocuments(args.capture());
        assertEquals(patientId.toString(), args.getValue().owner());
        assertEquals(category, args.getValue().category());
    }

    @Test
    void returnsEmptyListWhenDocumentListingFails() throws Exception {
        when(documentService.listDocuments(org.mockito.ArgumentMatchers.any(ListDocumentsArgsDTO.class)))
                .thenThrow(new RuntimeException("failure"));
        assertEquals(List.of(), service.findPatientDocuments(UUID.randomUUID(), DocumentCategory.values()[0]));
    }

    @Test
    void getsNamedDocumentAndReturnsNullWhenLookupFails() throws Exception {
        UUID patientId = UUID.randomUUID();
        InputStream content = new ByteArrayInputStream(new byte[] {1, 2});
        when(documentService.getDocument(org.mockito.ArgumentMatchers.any(GetDocumentArgsDTO.class))).thenReturn(content);
        assertSame(content, service.findPatientDocumentByName(patientId, "doc.pdf"));
        ArgumentCaptor<GetDocumentArgsDTO> args = ArgumentCaptor.forClass(GetDocumentArgsDTO.class);
        verify(documentService).getDocument(args.capture());
        assertEquals("doc.pdf", args.getValue().name());
        assertEquals(patientId.toString(), args.getValue().owner());

        when(documentService.getDocument(org.mockito.ArgumentMatchers.any(GetDocumentArgsDTO.class)))
                .thenThrow(new RuntimeException("failure"));
        assertNull(service.findPatientDocumentByName(patientId, "missing.pdf"));
    }
}
