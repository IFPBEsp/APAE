package br.org.apae.api.documents.application.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.org.apae.api.documents.interfaces.dto.GetDocumentArgsDTO;
import br.org.apae.api.documents.interfaces.dto.ListDocumentsArgsDTO;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.ListObjectsArgs;
import io.minio.MinioClient;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class MinioDocumentApplicationServiceTest {
    private static final String OWNER = "c84890a0-18bb-4db1-ad66-0fe7505d04be";
    private static final String SHARED_BUCKET = "apae-geral";

    private final MinioClient client = mock(MinioClient.class);
    private final MinioClient publicClient = mock(MinioClient.class);

    @Test
    void readsExistingDocumentFromOwnerPrefixInSharedBucket() throws Exception {
        var service = new MinioDocumentApplicationService(client, publicClient, SHARED_BUCKET);
        String name = "documents/2026/record.pdf";

        service.getDocument(GetDocumentArgsDTO.builder().owner(OWNER).name(name).build());

        var arguments = ArgumentCaptor.forClass(GetObjectArgs.class);
        verify(client).getObject(arguments.capture());
        assertEquals(SHARED_BUCKET, arguments.getValue().bucket());
        assertEquals(OWNER + "/" + name, arguments.getValue().object());
    }

    @Test
    void listsOnlyTheCurrentOwnerEvenWithoutCategoryFilter() throws Exception {
        var service = new MinioDocumentApplicationService(client, publicClient, SHARED_BUCKET);
        when(client.bucketExists(any(BucketExistsArgs.class))).thenReturn(true);
        when(client.listObjects(any(ListObjectsArgs.class))).thenReturn(List.of());

        service.listDocuments(ListDocumentsArgsDTO.builder().owner(OWNER).build());

        var arguments = ArgumentCaptor.forClass(ListObjectsArgs.class);
        verify(client).listObjects(arguments.capture());
        assertEquals(SHARED_BUCKET, arguments.getValue().bucket());
        assertEquals(OWNER + "/", arguments.getValue().prefix());
    }

    @Test
    void keepsExistingBucketAndKeyWhenSharedBucketIsUnset() throws Exception {
        var service = new MinioDocumentApplicationService(client, publicClient, "");
        String name = "documents/2026/record.pdf";

        service.getDocument(GetDocumentArgsDTO.builder().owner(OWNER).name(name).build());

        var arguments = ArgumentCaptor.forClass(GetObjectArgs.class);
        verify(client).getObject(arguments.capture());
        assertEquals(OWNER, arguments.getValue().bucket());
        assertEquals(name, arguments.getValue().object());
    }
}
