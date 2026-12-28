package br.org.apae.api.documents.application.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.time.Year;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.StreamSupport;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import br.org.apae.api.documents.domain.enums.DocumentCategory;
import br.org.apae.api.documents.domain.enums.DocumentType;
import br.org.apae.api.documents.interfaces.dto.DocumentDTO;
import br.org.apae.api.documents.interfaces.dto.GetDocumentArgsDTO;
import br.org.apae.api.documents.interfaces.dto.GetPresignedDocumentUrlArgsDTO;
import br.org.apae.api.documents.interfaces.dto.ListDocumentsArgsDTO;
import br.org.apae.api.documents.interfaces.dto.PutDocumentArgsDTO;
import br.org.apae.api.documents.interfaces.dto.RemoveDocumentArgsDTO;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.GetObjectResponse;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.ListObjectsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.Result;
import io.minio.http.Method;
import io.minio.messages.Item;

@ExtendWith(MockitoExtension.class)
class MinioDocumentApplicationServiceTest {

    private static final String BUCKET = "apae-geral";
    private static final String OWNER = "550e8400-e29b-41d4-a716-446655440000";
    private static final UUID DOCUMENT_ID = UUID.fromString("1f2e3d4c-5b6a-7988-9a0b-1c2d3e4f5061");
    private static final Year YEAR = Year.of(2026);

    @Mock
    private MinioClient client;

    @Mock
    private MinioClient publicClient;

    private MinioDocumentApplicationService service;

    @BeforeEach
    void setUp() {
        service = new MinioDocumentApplicationService(client, publicClient, BUCKET);
    }

    @Test
    @DisplayName("putDocument deve gravar no bucket compartilhado com prefixo do owner e sem criar buckets")
    void putDocument_ShouldUseSharedBucketAndOwnerPrefixWithoutCreatingBucket() throws Exception {
        byte[] content = "conteudo".getBytes();
        PutDocumentArgsDTO args = PutDocumentArgsDTO.builder()
                .owner(OWNER)
                .category(DocumentCategory.MEDICAL)
                .type(DocumentType.MEDICAL_REPORT)
                .year(YEAR)
                .contentType("application/pdf")
                .size(content.length)
                .stream(new ByteArrayInputStream(content))
                .build();

        DocumentDTO result = service.putDocument(args);

        ArgumentCaptor<PutObjectArgs> captor = ArgumentCaptor.forClass(PutObjectArgs.class);
        verify(client).putObject(captor.capture());
        verify(client, never()).makeBucket(any(MakeBucketArgs.class));
        verify(client, never()).bucketExists(any(BucketExistsArgs.class));

        PutObjectArgs captured = captor.getValue();
        assertEquals(BUCKET, captured.bucket());
        assertEquals(OWNER + "/" + result.name(), captured.object());
        assertTrue(result.name().startsWith("DOCUMENTO_MEDICO/2026/LAUDO/"));
        assertEquals(OWNER, result.owner());
    }

    @Test
    @DisplayName("getDocument deve ler do bucket compartilhado usando <owner>/<name>")
    void getDocument_ShouldUseSharedBucketAndOwnerPrefixedKey() throws Exception {
        GetObjectResponse response = mock(GetObjectResponse.class);
        when(client.getObject(any(GetObjectArgs.class))).thenReturn(response);

        String documentName = "DOCUMENTO_FALTA/2026/ANEXO_QUALQUER/" + DOCUMENT_ID;
        GetDocumentArgsDTO args = GetDocumentArgsDTO.builder()
                .owner(OWNER)
                .name(documentName)
                .build();

        InputStream result = service.getDocument(args);

        assertSame(response, result);
        ArgumentCaptor<GetObjectArgs> captor = ArgumentCaptor.forClass(GetObjectArgs.class);
        verify(client).getObject(captor.capture());

        assertEquals(BUCKET, captor.getValue().bucket());
        assertEquals(OWNER + "/" + documentName, captor.getValue().object());
    }

    @Test
    @DisplayName("removeDocument deve remover do bucket compartilhado usando <owner>/<name>")
    void removeDocument_ShouldUseSharedBucketAndOwnerPrefixedKey() throws Exception {
        RemoveDocumentArgsDTO args = RemoveDocumentArgsDTO.builder()
                .id(DOCUMENT_ID)
                .owner(OWNER)
                .category(DocumentCategory.PERSONAL)
                .type(DocumentType.RG)
                .year(YEAR)
                .build();

        service.removeDocument(args);

        ArgumentCaptor<RemoveObjectArgs> captor = ArgumentCaptor.forClass(RemoveObjectArgs.class);
        verify(client).removeObject(captor.capture());

        assertEquals(BUCKET, captor.getValue().bucket());
        assertEquals(OWNER + "/DOCUMENTO_PESSOAL/2026/RG/" + DOCUMENT_ID, captor.getValue().object());
    }

    @Test
    @DisplayName("listDocuments deve listar no bucket compartilhado pelo prefixo do owner sem chamar bucketExists")
    void listDocuments_ShouldUseSharedBucketAndOwnerPrefixWithoutBucketExists() throws Exception {
        Item item = mock(Item.class);
        when(item.userMetadata()).thenReturn(Map.of(
                "X-Amz-Meta-Id", DOCUMENT_ID.toString(),
                "X-Amz-Meta-Category", DocumentCategory.MEDICAL.toString(),
                "X-Amz-Meta-Type", DocumentType.MEDICAL_REPORT.toString(),
                "X-Amz-Meta-Owner", OWNER,
                "X-Amz-Meta-Year", YEAR.toString()));

        @SuppressWarnings("unchecked")
        Result<Item> itemResult = mock(Result.class);
        when(itemResult.get()).thenReturn(item);
        when(client.listObjects(any(ListObjectsArgs.class))).thenReturn(List.of(itemResult));

        ListDocumentsArgsDTO args = ListDocumentsArgsDTO.builder()
                .owner(OWNER)
                .category(DocumentCategory.MEDICAL)
                .year(YEAR)
                .build();

        Iterable<DocumentDTO> result = service.listDocuments(args);
        List<DocumentDTO> documents = StreamSupport.stream(result.spliterator(), false).toList();

        verify(client, never()).bucketExists(any(BucketExistsArgs.class));
        ArgumentCaptor<ListObjectsArgs> captor = ArgumentCaptor.forClass(ListObjectsArgs.class);
        verify(client).listObjects(captor.capture());

        assertEquals(BUCKET, captor.getValue().bucket());
        assertEquals(OWNER + "/DOCUMENTO_MEDICO/2026", captor.getValue().prefix());
        assertTrue(captor.getValue().recursive());
        assertTrue(captor.getValue().includeUserMetadata());

        assertEquals(1, documents.size());
        assertEquals(DOCUMENT_ID, documents.get(0).id());
        assertEquals("DOCUMENTO_MEDICO/2026/LAUDO/" + DOCUMENT_ID, documents.get(0).name());
    }

    @Test
    @DisplayName("listDocuments sem categoria deve restringir a busca ao prefixo <owner>/")
    void listDocuments_WithoutCategory_ShouldListWithOwnerPrefix() throws Exception {
        when(client.listObjects(any(ListObjectsArgs.class))).thenReturn(List.of());

        ListDocumentsArgsDTO args = ListDocumentsArgsDTO.builder()
                .owner(OWNER)
                .build();

        service.listDocuments(args);

        ArgumentCaptor<ListObjectsArgs> captor = ArgumentCaptor.forClass(ListObjectsArgs.class);
        verify(client).listObjects(captor.capture());

        assertEquals(BUCKET, captor.getValue().bucket());
        assertEquals(OWNER + "/", captor.getValue().prefix());
    }

    @Test
    @DisplayName("getPresignedDocumentUrl deve gerar URL no bucket compartilhado usando <owner>/<name>")
    void getPresignedDocumentUrl_ShouldUseSharedBucketAndOwnerPrefixedKey() throws Exception {
        String expectedUrl = "http://localhost:9000/apae-geral/" + OWNER + "/DOCUMENTO_PESSOAL/2026/FOTO/" + DOCUMENT_ID;
        when(publicClient.getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class))).thenReturn(expectedUrl);

        String documentName = "DOCUMENTO_PESSOAL/2026/FOTO/" + DOCUMENT_ID;
        GetPresignedDocumentUrlArgsDTO args = GetPresignedDocumentUrlArgsDTO.builder()
                .owner(OWNER)
                .name(documentName)
                .expiry(1, TimeUnit.HOURS)
                .build();

        String url = service.getPresignedDocumentUrl(args);

        assertEquals(expectedUrl, url);
        ArgumentCaptor<GetPresignedObjectUrlArgs> captor = ArgumentCaptor.forClass(GetPresignedObjectUrlArgs.class);
        verify(publicClient).getPresignedObjectUrl(captor.capture());

        assertEquals(Method.GET, captor.getValue().method());
        assertEquals(BUCKET, captor.getValue().bucket());
        assertEquals(OWNER + "/" + documentName, captor.getValue().object());
        assertEquals(3600, captor.getValue().expiry());
    }
}
