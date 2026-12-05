package br.org.apae.api.documents.application.internal;

import java.io.IOException;
import java.io.InputStream;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import br.org.apae.api.common.dto.patient.response.documents.DocumentWithUrlResponseDTO;
import br.org.apae.api.documents.application.interfaces.DocumentApplicationService;
import br.org.apae.api.documents.domain.builders.DocumentReferenceBuilder;
import br.org.apae.api.documents.domain.mappers.DocumentMetadataMapper;
import br.org.apae.api.documents.interfaces.dto.DocumentDTO;
import br.org.apae.api.documents.interfaces.dto.GetDocumentArgsDTO;
import br.org.apae.api.documents.interfaces.dto.GetPresignedDocumentUrlArgsDTO;
import br.org.apae.api.documents.interfaces.dto.ListDocumentsArgsDTO;
import br.org.apae.api.documents.interfaces.dto.PutDocumentArgsDTO;
import br.org.apae.api.documents.interfaces.dto.RemoveDocumentArgsDTO;
import br.org.apae.api.documents.interfaces.exceptions.ErrorResponseException;
import br.org.apae.api.documents.interfaces.exceptions.InsufficientDataException;
import br.org.apae.api.documents.interfaces.exceptions.InternalException;
import br.org.apae.api.documents.interfaces.exceptions.InvalidResponseException;
import br.org.apae.api.documents.interfaces.exceptions.ServerException;
import br.org.apae.api.documents.interfaces.exceptions.XmlParserException;
import io.minio.GetObjectArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.Result;
import io.minio.errors.MinioException;
import io.minio.http.Method;
import io.minio.messages.Item;

@Service
public class MinioDocumentApplicationService implements DocumentApplicationService {
    private final MinioClient client;
    private final MinioClient publicClient;
    private final String bucket;
    private static final Logger log = LoggerFactory.getLogger(MinioDocumentApplicationService.class);

    public MinioDocumentApplicationService(
            MinioClient client,
            @Qualifier("minioPublicClient") MinioClient publicClient,
            @Value("${minio.bucket}") String bucket) {
        this.client = client;
        this.publicClient = publicClient;
        this.bucket = bucket;
    }

    private static RuntimeException translateMinioException(MinioException exception) {
        if (exception instanceof io.minio.errors.InvalidResponseException)
            return new InvalidResponseException();
        if (exception instanceof io.minio.errors.ServerException)
            return new ServerException();
        if (exception instanceof io.minio.errors.ErrorResponseException)
            return new ErrorResponseException();
        if (exception instanceof io.minio.errors.XmlParserException)
            return new XmlParserException();
        return new InternalException();
    }

    @Override
    public DocumentDTO putDocument(PutDocumentArgsDTO dto)
            throws InsufficientDataException, IOException, InvalidKeyException, InvalidResponseException,
            NoSuchAlgorithmException {
        UUID id = UUID.randomUUID();
        String name = DocumentReferenceBuilder.buildDocumentName(
                dto.category(),
                dto.type(),
                dto.year(),
                id);
        String objectKey = DocumentReferenceBuilder.buildObjectKey(dto.owner(), name);
        Map<String, String> metadata = DocumentMetadataMapper.from(
                id,
                dto.category(),
                dto.type(),
                dto.owner(),
                dto.year(),
                dto.size());

        try {
            client.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucket)
                            .stream(dto.stream(), dto.size(), -1)
                            .contentType(dto.contentType())
                            .userMetadata(metadata)
                            .object(objectKey)
                            .build());

            return new DocumentDTO(
                    id, name,
                    dto.category(),
                    dto.type(),
                    dto.owner(),
                    dto.year());
        } catch (MinioException exception) {
            throw translateMinioException(exception);
        }
    }

    @Override
    public InputStream getDocument(GetDocumentArgsDTO dto)
            throws InsufficientDataException, IOException, InvalidKeyException, InvalidResponseException,
            NoSuchAlgorithmException {
        String objectKey = DocumentReferenceBuilder.buildObjectKey(dto.owner(), dto.name());
        try {
            return client.getObject(
                    GetObjectArgs.builder()
                            .bucket(bucket)
                            .object(objectKey)
                            .build());
        } catch (MinioException exception) {
            throw translateMinioException(exception);
        }
    }

    @Override
    public void removeDocument(RemoveDocumentArgsDTO dto)
            throws InsufficientDataException, IOException,
            InvalidKeyException, InvalidResponseException, NoSuchAlgorithmException {
        String objectKey = DocumentReferenceBuilder.buildObjectKey(dto.owner(), dto.name());
        try {
            client.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(bucket)
                            .object(objectKey)
                            .build());
        } catch (MinioException exception) {
            throw translateMinioException(exception);
        }
    }

    private static Iterable<DocumentDTO> mapDocuments(Iterable<Result<Item>> results)
            throws InsufficientDataException, IOException,
            InvalidKeyException, InvalidResponseException, NoSuchAlgorithmException {
        List<DocumentDTO> documents = new ArrayList<>();

        try {
            for (Result<Item> result : results) {
                Item item = result.get();
                documents.add(
                        DocumentMetadataMapper.from(
                                item.userMetadata()));
            }
        } catch (MinioException e) {
            throw translateMinioException(e);
        }

        return documents;

    }

    @Override
    public Iterable<DocumentDTO> listDocuments(ListDocumentsArgsDTO dto)
            throws InsufficientDataException, IOException,
            InvalidKeyException, InvalidResponseException, NoSuchAlgorithmException {
        String prefix = DocumentReferenceBuilder.buildOwnerPrefix(
                dto.owner(),
                dto.category(),
                dto.year(),
                dto.type());

        ListObjectsArgs args = ListObjectsArgs.builder()
                .bucket(bucket)
                .prefix(prefix)
                .includeUserMetadata(true)
                .recursive(true)
                .build();

        return mapDocuments(client.listObjects(args));
    }

    @Override
    public String getPresignedDocumentUrl(GetPresignedDocumentUrlArgsDTO dto)
            throws InsufficientDataException, IOException,
            InvalidKeyException, InvalidResponseException, NoSuchAlgorithmException {
        String objectKey = DocumentReferenceBuilder.buildObjectKey(dto.owner(), dto.name());
        try {
            return publicClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.GET)
                            .bucket(bucket)
                            .object(objectKey)
                            .expiry(dto.expiry())
                            .build());
        } catch (MinioException e) {
            throw translateMinioException(e);
        }
    }

    @Override
    public DocumentWithUrlResponseDTO generatePresignedUrl(DocumentDTO dto, Duration expiry) {
        try {
            GetPresignedDocumentUrlArgsDTO args = GetPresignedDocumentUrlArgsDTO.builder()
                    .name(dto.name())
                    .owner(dto.owner())
                    .category(dto.category())
                    .type(dto.type())
                    .year(dto.year())
                    .id(dto.id())
                    .expiry((int) expiry.toSeconds(), java.util.concurrent.TimeUnit.SECONDS)
                    .build();

            String url = this.getPresignedDocumentUrl(args);

            return new DocumentWithUrlResponseDTO(
                    dto.id(), dto.name(), dto.category(),
                    dto.type(), dto.owner(), dto.year(), url
            );

        } catch (Exception e) {
            log.error("Falha ao gerar URL para documento: {} - {}", dto.name(), e.getMessage(), e);
            return null;
        }
    }
}
