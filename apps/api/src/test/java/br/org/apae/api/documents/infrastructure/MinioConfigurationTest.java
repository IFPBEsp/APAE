package br.org.apae.api.documents.infrastructure;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.test.util.ReflectionTestUtils;

import io.minio.BucketExistsArgs;
import io.minio.MinioClient;

@ExtendWith(MockitoExtension.class)
class MinioConfigurationTest {

    @Mock
    private MinioClient minioClient;

    private MinioConfiguration configuration;

    @BeforeEach
    void setUp() {
        configuration = new MinioConfiguration();
        ReflectionTestUtils.setField(configuration, "url", "http://minio:9000");
        ReflectionTestUtils.setField(configuration, "bucket", "apae-geral");
    }

    @Test
    @DisplayName("minioConnectionCheck deve validar apenas o bucket configurado sem chamar listBuckets")
    void minioConnectionCheck_ShouldCheckConfiguredBucketWithoutListingAllBuckets() throws Exception {
        when(minioClient.bucketExists(any(BucketExistsArgs.class))).thenReturn(true);

        ApplicationRunner runner = configuration.minioConnectionCheck(minioClient);

        assertDoesNotThrow(() -> runner.run(new DefaultApplicationArguments()));

        ArgumentCaptor<BucketExistsArgs> captor = ArgumentCaptor.forClass(BucketExistsArgs.class);
        verify(minioClient).bucketExists(captor.capture());
        verify(minioClient, never()).listBuckets();
        assertEquals("apae-geral", captor.getValue().bucket());
    }

    @Test
    @DisplayName("minioConnectionCheck deve falhar quando o bucket configurado não existir")
    void minioConnectionCheck_ShouldThrowWhenBucketDoesNotExist() throws Exception {
        when(minioClient.bucketExists(any(BucketExistsArgs.class))).thenReturn(false);

        ApplicationRunner runner = configuration.minioConnectionCheck(minioClient);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> runner.run(new DefaultApplicationArguments()));

        assertTrue(exception.getMessage().contains("apae-geral"));
        verify(minioClient, never()).listBuckets();
    }

    @Test
    @DisplayName("minioConnectionCheck deve falhar com mensagem clara quando o MinIO recusar ou estiver indisponível")
    void minioConnectionCheck_ShouldThrowWhenMinioClientFails() throws Exception {
        when(minioClient.bucketExists(any(BucketExistsArgs.class)))
                .thenThrow(new RuntimeException("Access Denied"));

        ApplicationRunner runner = configuration.minioConnectionCheck(minioClient);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> runner.run(new DefaultApplicationArguments()));

        assertTrue(exception.getMessage().contains("apae-geral"));
        assertTrue(exception.getMessage().contains("MINIO_BUCKET"));
        verify(minioClient, never()).listBuckets();
    }
}
