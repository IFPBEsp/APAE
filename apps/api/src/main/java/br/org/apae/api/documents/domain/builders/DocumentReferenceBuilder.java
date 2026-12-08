package br.org.apae.api.documents.domain.builders;

import java.time.Year;
import java.util.UUID;

import br.org.apae.api.documents.domain.enums.DocumentCategory;
import br.org.apae.api.documents.domain.enums.DocumentType;

public class DocumentReferenceBuilder {
    private static final String REFERENCE_PREFIX = "DOCUMENTO";

    private DocumentReferenceBuilder() {
    }

    public static String buildDocumentPath(
            DocumentCategory category,
            DocumentType type,
            Year year) {
        return String.format("%s_%s/%s/%s",
                REFERENCE_PREFIX,
                category.toString(),
                year.toString(),
                type.toString());
    }

    public static String buildDocumentName(
            DocumentCategory category,
            DocumentType type,
            Year year,
            UUID id) {
        return String.format("%s/%s",
                buildDocumentPath(category, type, year), id.toString());
    }

    public static String buildDocumentPrefix(DocumentCategory category) {
        return String.format("%s_%s", REFERENCE_PREFIX, category);
    }

    public static String buildDocumentPrefix(DocumentCategory category, Year year) {
        if (year == null)
            return buildDocumentPrefix(category);
        return String.format("%s_%s/%s", REFERENCE_PREFIX, category, year);
    }

    public static String buildDocumentPrefix(DocumentCategory category, Year year, DocumentType type) {
        if (year == null || type == null)
            return buildDocumentPrefix(category, year);
        return String.format("%s_%s/%s/%s", REFERENCE_PREFIX, category, year, type);
    }

    public static String buildObjectKey(String owner, String documentName) {
        String normalizedOwner = normalizeOwner(owner);
        if (documentName == null || documentName.isBlank()) {
            throw new IllegalArgumentException("Nome do documento não pode ser nulo ou vazio");
        }
        String normalizedName = documentName.replaceAll("^/+", "");
        String ownerPrefix = normalizedOwner + "/";
        if (normalizedName.startsWith(ownerPrefix)) {
            return normalizedName;
        }
        return ownerPrefix + normalizedName;
    }

    public static String buildObjectKey(
            String owner,
            DocumentCategory category,
            DocumentType type,
            Year year,
            UUID id) {
        return buildObjectKey(owner, buildDocumentName(category, type, year, id));
    }

    public static String buildOwnerPrefix(String owner) {
        return normalizeOwner(owner) + "/";
    }

    public static String buildOwnerPrefix(
            String owner,
            DocumentCategory category,
            Year year,
            DocumentType type) {
        if (category == null) {
            return buildOwnerPrefix(owner);
        }
        return buildOwnerPrefix(owner) + buildDocumentPrefix(category, year, type);
    }

    private static String normalizeOwner(String owner) {
        if (owner == null || owner.isBlank()) {
            throw new IllegalArgumentException("Proprietário do documento não pode ser nulo ou vazio");
        }
        String normalized = owner.trim().replaceAll("^/+|/+$", "");
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Proprietário do documento não pode ser nulo ou vazio");
        }
        return normalized;
    }
}
