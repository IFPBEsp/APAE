package br.org.apae.api.patient.application.internal;

import java.time.Duration;
import java.time.Year;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import br.org.apae.api.common.dto.patient.response.documents.DocumentWithUrlResponseDTO;
import br.org.apae.api.documents.interfaces.dto.DocumentDTO;
import br.org.apae.api.documents.interfaces.dto.GetPresignedDocumentUrlArgsDTO;
import br.org.apae.api.documents.interfaces.dto.ListDocumentsArgsDTO;
import br.org.apae.api.documents.interfaces.dto.RemoveDocumentArgsDTO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import br.org.apae.api.common.dto.patient.request.documents.CreateDocumentsDTO;
import br.org.apae.api.documents.application.interfaces.DocumentApplicationService;
import br.org.apae.api.documents.domain.enums.DocumentCategory;
import br.org.apae.api.documents.domain.enums.DocumentType;
import br.org.apae.api.documents.interfaces.dto.PutDocumentArgsDTO;
import br.org.apae.api.patient.domain.model.Patient;

@Service
public class PatientDocumentsService {

    private static final Logger log = LoggerFactory.getLogger(PatientDocumentsService.class);

    private static final Map<DocumentCategory, Set<DocumentType>> REPLACEABLE_DOCUMENT_TYPES;

    static {
        Map<DocumentCategory, Set<DocumentType>> replaceable = new LinkedHashMap<>();
        replaceable.put(DocumentCategory.MEDICAL, EnumSet.of(DocumentType.MEDICAL_REPORT));
        replaceable.put(DocumentCategory.PERSONAL, EnumSet.of(
                DocumentType.RG,
                DocumentType.CPF,
                DocumentType.BIRTH_CERTIFICATE,
                DocumentType.PROOF_OF_ADDRESS));
        REPLACEABLE_DOCUMENT_TYPES = Collections.unmodifiableMap(replaceable);
    }

    private final DocumentApplicationService documentService;

    public PatientDocumentsService(
            DocumentApplicationService documentService) {
        this.documentService = documentService;
    }

    public static boolean isReplaceable(DocumentCategory category, DocumentType type) {
        if (category == null || type == null) {
            return false;
        }
        return REPLACEABLE_DOCUMENT_TYPES.getOrDefault(category, Set.of()).contains(type);
    }

    private void storePatientDocument(
            Patient patient,
            DocumentCategory category,
            DocumentType type,
            MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return;
        }
        try {
            this.documentService.putDocument(
                    PutDocumentArgsDTO.builder()
                            .owner(patient.getId().toString())
                            .category(category)
                            .type(type)
                            .contentType(file.getContentType())
                            .stream(file.getInputStream())
                            .size(file.getSize())
                            .build());

        } catch (Exception error) {
            log.error("Falha ao salvar documento [{}/{}] do paciente {}", category, type, patient.getId(), error);
            throw new RuntimeException(
                    "Falha ao salvar documento " + type + " no armazenamento", error);
        }
    }

    private void storePersonalDocuments(Patient patient, CreateDocumentsDTO documents) {
        this.storePatientDocument(patient, DocumentCategory.PERSONAL, DocumentType.RG, documents.rg());
        this.storePatientDocument(patient, DocumentCategory.PERSONAL, DocumentType.CPF, documents.cpf());
        this.storePatientDocument(patient, DocumentCategory.PERSONAL, DocumentType.PROOF_OF_ADDRESS,
                documents.proof_of_address());
        this.storePatientDocument(patient, DocumentCategory.PERSONAL, DocumentType.BIRTH_CERTIFICATE,
                documents.birth_certificate());
        this.storePatientDocument(patient, DocumentCategory.PERSONAL, DocumentType.PHOTO, documents.photo());
    }

    private void storeMedicalDocuments(Patient patient, CreateDocumentsDTO documents) {
        if (documents.reports() != null) {
            for (MultipartFile report : documents.reports()) {
                this.storePatientDocument(patient, DocumentCategory.MEDICAL, DocumentType.MEDICAL_REPORT, report);
            }
        }
    }

    public void storePatientDocuments(Patient patient, CreateDocumentsDTO documents) {
        this.storePersonalDocuments(patient, documents);
        this.storeMedicalDocuments(patient, documents);
    }

    public void storePatientPhoto(Patient patient, MultipartFile photo) {
        try {
            Iterable<DocumentDTO> existingPhotos = this.documentService.listDocuments(
                    ListDocumentsArgsDTO.builder()
                            .owner(patient.getId().toString())
                            .category(DocumentCategory.PERSONAL)
                            .type(DocumentType.PHOTO)
                            .year(Year.now())
                            .build()
            );

            for (DocumentDTO doc : existingPhotos) {
                this.documentService.removeDocument(
                        RemoveDocumentArgsDTO.builder()
                                .owner(patient.getId().toString())
                                .name(doc.name())
                                .build()
                );
            }
        } catch (Exception e) {
            log.warn("Nao foi possivel remover foto anterior", e);
        }

        this.storePatientDocument(patient, DocumentCategory.PERSONAL, DocumentType.PHOTO, photo);
    }

    public String getPatientPhoto(UUID patientId) {
        try {
            Iterable<DocumentDTO> documents = this.documentService.listDocuments(
                    ListDocumentsArgsDTO.builder()
                            .owner(patientId.toString())
                            .category(DocumentCategory.PERSONAL)
                            .type(DocumentType.PHOTO)
                            .year(Year.now())
                            .build()
            );

            var iterator = documents.iterator();

            if (!iterator.hasNext()) {
                return null;
            }

            DocumentDTO photo = iterator.next();


            return this.documentService.getPresignedDocumentUrl(
                    GetPresignedDocumentUrlArgsDTO.builder()
                            .owner(patientId.toString())
                            .name(photo.name())
                            .expiry(1, TimeUnit.HOURS)
                            .build()
            );

        } catch (Exception e) {
            log.error("Falha ao buscar foto do paciente {}", patientId, e);
        }
        return null;
    }

    public DocumentWithUrlResponseDTO replaceDocument(UUID patientId, UUID documentId, MultipartFile file) {
        try {
            DocumentDTO target = findDocumentForReplacement(patientId, documentId);
            if (target == null) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Documento não encontrado");
            }

            if (!isReplaceable(target.category(), target.type())) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Tipo de documento não permitido para substituição");
            }

            DocumentDTO uploadedDocument = this.documentService.putDocument(
                    PutDocumentArgsDTO.builder()
                            .owner(patientId.toString())
                            .category(target.category())
                            .type(target.type())
                            .year(target.year())
                            .contentType(file.getContentType())
                            .stream(file.getInputStream())
                            .size(file.getSize())
                            .build()
            );

            removeReplacedDocumentOrRollback(target, uploadedDocument);

            DocumentWithUrlResponseDTO response = this.documentService.generatePresignedUrl(
                    uploadedDocument, Duration.ofHours(1));
            return response != null
                    ? response.withReplaceable(isReplaceable(uploadedDocument.category(), uploadedDocument.type()))
                    : null;
        } catch (ResponseStatusException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Erro ao substituir o documento", e);
        }
    }

    private DocumentDTO findDocumentForReplacement(UUID patientId, UUID documentId) throws Exception {
        for (DocumentCategory category : REPLACEABLE_DOCUMENT_TYPES.keySet()) {
            Iterable<DocumentDTO> documents = this.documentService.listDocuments(
                    ListDocumentsArgsDTO.builder()
                            .owner(patientId.toString())
                            .category(category)
                            .build()
            );

            for (DocumentDTO document : documents) {
                if (document != null && Objects.equals(document.id(), documentId)) {
                    return document;
                }
            }
        }
        return null;
    }

    private void removeReplacedDocumentOrRollback(DocumentDTO target, DocumentDTO uploadedDocument) {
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
    }
}