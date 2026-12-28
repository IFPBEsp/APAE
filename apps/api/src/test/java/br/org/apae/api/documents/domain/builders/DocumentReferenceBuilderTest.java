package br.org.apae.api.documents.domain.builders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Year;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import br.org.apae.api.documents.domain.enums.DocumentCategory;
import br.org.apae.api.documents.domain.enums.DocumentType;

class DocumentReferenceBuilderTest {

    private static final String OWNER = "550e8400-e29b-41d4-a716-446655440000";
    private static final UUID DOCUMENT_ID = UUID.fromString("1f2e3d4c-5b6a-7988-9a0b-1c2d3e4f5061");
    private static final Year YEAR = Year.of(2026);

    @Test
    @DisplayName("buildObjectKey deve prefixar o identificador do proprietário na chave relativa")
    void buildObjectKey_ShouldPrefixOwnerToRelativeName() {
        String relativeName = "DOCUMENTO_MEDICO/2026/LAUDO/" + DOCUMENT_ID;

        String objectKey = DocumentReferenceBuilder.buildObjectKey(OWNER, relativeName);

        assertEquals(OWNER + "/" + relativeName, objectKey);
    }

    @Test
    @DisplayName("buildObjectKey não deve duplicar o prefixo quando o nome já começar com owner/")
    void buildObjectKey_ShouldNotDuplicateOwnerPrefix() {
        String alreadyPrefixed = OWNER + "/DOCUMENTO_MEDICO/2026/LAUDO/" + DOCUMENT_ID;

        String objectKey = DocumentReferenceBuilder.buildObjectKey(OWNER, alreadyPrefixed);

        assertEquals(alreadyPrefixed, objectKey);
    }

    @Test
    @DisplayName("buildObjectKey deve normalizar barras extras no owner e no nome")
    void buildObjectKey_ShouldNormalizeExtraSlashes() {
        String objectKey = DocumentReferenceBuilder.buildObjectKey(
                "/" + OWNER + "/",
                "/DOCUMENTO_PESSOAL/2026/RG/" + DOCUMENT_ID);

        assertEquals(OWNER + "/DOCUMENTO_PESSOAL/2026/RG/" + DOCUMENT_ID, objectKey);
    }

    @Test
    @DisplayName("buildObjectKey com metadados deve montar <owner>/DOCUMENTO_<categoria>/<ano>/<tipo>/<id>")
    void buildObjectKey_WithMetadata_ShouldBuildFullKey() {
        String objectKey = DocumentReferenceBuilder.buildObjectKey(
                OWNER,
                DocumentCategory.ABSENCE,
                DocumentType.ATTACHMENTANY,
                YEAR,
                DOCUMENT_ID);

        assertEquals(OWNER + "/DOCUMENTO_FALTA/2026/ANEXO_QUALQUER/" + DOCUMENT_ID, objectKey);
    }

    @Test
    @DisplayName("buildOwnerPrefix deve retornar <owner>/ quando não houver filtros adicionais")
    void buildOwnerPrefix_WithoutFilters_ShouldReturnOwnerWithTrailingSlash() {
        assertEquals(OWNER + "/", DocumentReferenceBuilder.buildOwnerPrefix(OWNER));
        assertEquals(OWNER + "/", DocumentReferenceBuilder.buildOwnerPrefix(OWNER, null, null, null));
    }

    @Test
    @DisplayName("buildOwnerPrefix deve compor categoria, ano e tipo sob o prefixo do proprietário")
    void buildOwnerPrefix_WithFilters_ShouldIncludeOwnerAndDocumentPrefix() {
        assertEquals(
                OWNER + "/DOCUMENTO_MEDICO",
                DocumentReferenceBuilder.buildOwnerPrefix(OWNER, DocumentCategory.MEDICAL, null, null));
        assertEquals(
                OWNER + "/DOCUMENTO_MEDICO/2026",
                DocumentReferenceBuilder.buildOwnerPrefix(OWNER, DocumentCategory.MEDICAL, YEAR, null));
        assertEquals(
                OWNER + "/DOCUMENTO_MEDICO/2026/LAUDO",
                DocumentReferenceBuilder.buildOwnerPrefix(
                        OWNER, DocumentCategory.MEDICAL, YEAR, DocumentType.MEDICAL_REPORT));
    }

    @Test
    @DisplayName("buildObjectKey e buildOwnerPrefix devem rejeitar owner ou nome vazios")
    void shouldRejectBlankOwnerOrDocumentName() {
        assertThrows(IllegalArgumentException.class,
                () -> DocumentReferenceBuilder.buildOwnerPrefix("   "));
        assertThrows(IllegalArgumentException.class,
                () -> DocumentReferenceBuilder.buildOwnerPrefix("/"));
        assertThrows(IllegalArgumentException.class,
                () -> DocumentReferenceBuilder.buildObjectKey(OWNER, "  "));
        assertThrows(IllegalArgumentException.class,
                () -> DocumentReferenceBuilder.buildObjectKey(null, "DOCUMENTO_PESSOAL/2026/RG/" + DOCUMENT_ID));
    }
}
