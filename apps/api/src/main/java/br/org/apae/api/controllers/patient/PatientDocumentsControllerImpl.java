package br.org.apae.api.controllers.patient;

import br.org.apae.api.common.dto.patient.response.documents.DocumentWithUrlResponseDTO;
import br.org.apae.api.documents.application.interfaces.DocumentApplicationService;
import br.org.apae.api.documents.domain.enums.DocumentCategory;
import br.org.apae.api.documents.domain.enums.DocumentType;
import br.org.apae.api.documents.interfaces.dto.DocumentDTO;
import br.org.apae.api.documents.interfaces.dto.ListDocumentsArgsDTO;
import br.org.apae.api.documents.interfaces.dto.PutDocumentArgsDTO;
import br.org.apae.api.patient.application.internal.PatientDocumentsService;
import br.org.apae.api.patient.application.internal.PatientDomainService;
import br.org.apae.api.patient.interfaces.controllers.PatientDocumentsController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.time.Year;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.StreamSupport;

@RestController
public class PatientDocumentsControllerImpl implements PatientDocumentsController {

    private final DocumentApplicationService documentService;
    private final PatientDomainService patientDomainService;
    private final PatientDocumentsService patientDocumentsService;

    public PatientDocumentsControllerImpl(DocumentApplicationService documentService,
                                          PatientDomainService patientDomainService,
                                          PatientDocumentsService patientDocumentsService) {
        this.documentService = documentService;
        this.patientDomainService = patientDomainService;
        this.patientDocumentsService = patientDocumentsService;
    }

    @Override
    public ResponseEntity<DocumentDTO> uploadDocument(UUID id, MultipartFile file, String category, String type, @RequestParam(required = false) Integer year) {
        this.patientDomainService.getByIdOrThrow(id);

        DocumentCategory docCategory = parseCategory(category);
        DocumentType docType = parseType(type);
        Year docYear = year != null ? Year.of(year) : Year.now();

        try {
            PutDocumentArgsDTO args = PutDocumentArgsDTO.builder()
                    .owner(id.toString())
                    .category(docCategory)
                    .type(docType)
                    .year(docYear)
                    .contentType(file.getContentType())
                    .stream(file.getInputStream())
                    .size(file.getSize())
                    .build();

            DocumentDTO documentDTO = this.documentService.putDocument(args);

            return ResponseEntity.status(HttpStatus.CREATED).body(documentDTO);
        } catch (Exception e) {
            throw new RuntimeException("Erro ao fazer upload do documento", e);
        }
    }

    private DocumentCategory parseCategory(String category) {
        for (DocumentCategory value : DocumentCategory.values()) {
            if (value.name().equals(category)) {
                return value;
            }
        }
        throw new IllegalArgumentException("Categoria de documento inválida: " + category);
    }

    private DocumentType parseType(String type) {
        for (DocumentType value : DocumentType.values()) {
            if (value.name().equals(type)) {
                return value;
            }
        }
        throw new IllegalArgumentException("Tipo de documento inválido: " + type);
    }

    @Override
    public ResponseEntity<DocumentWithUrlResponseDTO> replaceDocument(UUID id, UUID documentId, MultipartFile file) {
        this.patientDomainService.getByIdOrThrow(id);
        return ResponseEntity.ok(this.patientDocumentsService.replaceDocument(id, documentId, file));
    }


    private List<DocumentWithUrlResponseDTO> findDocumentsByCategory(UUID ownerId, DocumentCategory category, Year year) {
        this.patientDomainService.getByIdOrThrow(ownerId);

        try {
            Iterable<DocumentDTO> documents = this.documentService.listDocuments(
                    ListDocumentsArgsDTO.builder()
                            .owner(ownerId.toString())
                            .category(category)
                            .year(year)
                            .build()
            );

            return StreamSupport.stream(documents.spliterator(), false)
                    .map(dto -> this.documentService.generatePresignedUrl(dto, Duration.ofHours(1)))
                    .filter(Objects::nonNull)
                    .map(doc -> doc.withReplaceable(
                            PatientDocumentsService.isReplaceable(doc.category(), doc.type())))
                    .toList();
        } catch (Exception e) {
            throw new RuntimeException("Erro ao buscar documentos: " + e.getClass().getSimpleName() + " - " + e.getMessage(), e);
        }
    }

    @Override
    public ResponseEntity<List<DocumentWithUrlResponseDTO>> findMedicalDocuments(UUID id, @RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(findDocumentsByCategory(id, DocumentCategory.MEDICAL, year != null ? Year.of(year) : null));
    }

    @Override
    public ResponseEntity<List<DocumentWithUrlResponseDTO>> findPersonalDocuments(UUID id, @RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(findDocumentsByCategory(id, DocumentCategory.PERSONAL, year != null ? Year.of(year) : null));
    }

    @Override
    public ResponseEntity<List<DocumentWithUrlResponseDTO>> findSchoolDocuments(UUID id, @RequestParam(required = false) Integer year) {
        return ResponseEntity.ok(findDocumentsByCategory(id, DocumentCategory.SCHOOL, year != null ? Year.of(year) : null));
    }

    @Override
    public ResponseEntity<DocumentWithUrlResponseDTO> findDocumentByName(UUID id, String documentName) {
        this.patientDomainService.getByIdOrThrow(id);

        DocumentDTO dto = new DocumentDTO(
                null,
                documentName,
                DocumentCategory.ABSENCE,
                DocumentType.ATTACHMENTANY,
                id.toString(),
                Year.now()
        );

        DocumentWithUrlResponseDTO result = this.documentService.generatePresignedUrl(dto, Duration.ofHours(1));
        if (result == null) {
            throw new RuntimeException("Erro ao gerar URL do documento");
        }
        return ResponseEntity.ok(result);
    }
}
