package br.org.apae.api.controllers.patient;

import br.org.apae.api.common.dto.patient.response.documents.DocumentWithUrlResponseDTO;
import br.org.apae.api.documents.application.interfaces.DocumentApplicationService;
import br.org.apae.api.documents.domain.enums.DocumentCategory;
import br.org.apae.api.documents.domain.enums.DocumentType;
import br.org.apae.api.documents.interfaces.dto.DocumentDTO;
import br.org.apae.api.documents.interfaces.dto.ListDocumentsArgsDTO;
import br.org.apae.api.documents.interfaces.dto.PutDocumentArgsDTO;
import br.org.apae.api.documents.interfaces.dto.RemoveDocumentArgsDTO;
import br.org.apae.api.patient.application.internal.PatientDomainService;
import br.org.apae.api.patient.interfaces.controllers.PatientDocumentsController;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Year;
import org.springframework.web.bind.annotation.RequestParam;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.StreamSupport;

@RestController
public class PatientDocumentsControllerImpl implements PatientDocumentsController {

    private static final Logger log = LoggerFactory.getLogger(PatientDocumentsControllerImpl.class);

    private final DocumentApplicationService documentService;
    private final PatientDomainService patientDomainService;

    public PatientDocumentsControllerImpl(DocumentApplicationService documentService,
                                          PatientDomainService patientDomainService) {
        this.documentService = documentService;
        this.patientDomainService = patientDomainService;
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

        try {
            DocumentDTO target = null;
            for (DocumentCategory category : List.of(DocumentCategory.MEDICAL, DocumentCategory.PERSONAL)) {
                Iterable<DocumentDTO> documents = this.documentService.listDocuments(
                        ListDocumentsArgsDTO.builder()
                                .owner(id.toString())
                                .category(category)
                                .build()
                );

                for (DocumentDTO document : documents) {
                    if (document != null && Objects.equals(document.id(), documentId)) {
                        target = document;
                        break;
                    }
                }
                if (target != null) break;
            }

            if (target == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Documento não encontrado");
            }

            boolean replaceableDocument =
                    (target.category() == DocumentCategory.MEDICAL
                            && target.type() == DocumentType.MEDICAL_REPORT)
                    || (target.category() == DocumentCategory.PERSONAL
                            && List.of(DocumentType.RG, DocumentType.CPF,
                                    DocumentType.BIRTH_CERTIFICATE, DocumentType.PROOF_OF_ADDRESS)
                                    .contains(target.type()));
            if (!replaceableDocument) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tipo de documento não permitido para substituição");
            }

            DocumentDTO uploadedDocument = this.documentService.putDocument(
                    PutDocumentArgsDTO.builder()
                            .owner(id.toString())
                            .category(target.category())
                            .type(target.type())
                            .year(target.year())
                            .contentType(file.getContentType())
                            .stream(file.getInputStream())
                            .size(file.getSize())
                            .build()
            );

            try {
                this.documentService.removeDocument(
                        RemoveDocumentArgsDTO.builder()
                                .id(target.id())
                                .owner(target.owner())
                                .category(target.category())
                                .type(target.type())
                                .year(target.year())
                                .build()
                );
            } catch (Exception removalError) {
                try {
                    this.documentService.removeDocument(
                            RemoveDocumentArgsDTO.builder()
                                    .id(uploadedDocument.id())
                                    .owner(uploadedDocument.owner())
                                    .category(uploadedDocument.category())
                                    .type(uploadedDocument.type())
                                    .year(uploadedDocument.year())
                                    .build()
                    );
                } catch (Exception rollbackError) {
                    log.error("Falha ao desfazer upload após erro de remoção", rollbackError);
                }

                throw new RuntimeException("Erro ao substituir o documento", removalError);
            }

            return ResponseEntity.ok(this.documentService.generatePresignedUrl(uploadedDocument, Duration.ofHours(1)));
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Erro ao substituir o documento", e);
        }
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
                    .map(dto -> {
                        return this.documentService.generatePresignedUrl(dto, Duration.ofHours(1));
                    })
                    .filter(Objects::nonNull)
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
