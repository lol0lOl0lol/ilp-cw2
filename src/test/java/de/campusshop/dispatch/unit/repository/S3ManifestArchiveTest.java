package de.campusshop.dispatch.unit.repository;

import de.campusshop.dispatch.repository.*;

import de.campusshop.dispatch.config.DispatchProperties;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;
import java.nio.charset.StandardCharsets;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class S3ManifestArchiveTest {
    private static final String BUCKET = "test-archive-bucket";
    private static final String KEY = "manifests/carrier/shipment.json";
    @Mock private S3Client s3;
    private S3ManifestArchive archive;

    @BeforeEach
    void setUp() {
        archive = new S3ManifestArchive(s3, new DispatchProperties(
                new DispatchProperties.Archive(BUCKET), null, null));
    }

    @Nested @DisplayName("A — Archive adapter")
    class Archiving {
        @Test
        void writesTheOriginalBytesWithTheConfiguredLocationAndContentType() throws Exception {
            byte[] raw = "{\n  \"extra\": \"运单\", \"spaces\": \"a  b\"\n}\n".getBytes(StandardCharsets.UTF_8);
            archive.archive(KEY, raw);
            var request = ArgumentCaptor.forClass(PutObjectRequest.class);
            var body = ArgumentCaptor.forClass(RequestBody.class);
            verify(s3).putObject(request.capture(), body.capture());
            assertThat(request.getValue().bucket()).isEqualTo(BUCKET);
            assertThat(request.getValue().key()).isEqualTo(KEY);
            assertThat(request.getValue().contentType()).isEqualTo("application/json");
            try (var stream = body.getValue().contentStreamProvider().newStream()) {
                assertThat(stream.readAllBytes()).containsExactly(raw);
            }
            verifyNoMoreInteractions(s3);
        }

        @Test
        void fetchesUnchangedBytesFromTheConfiguredLocation() {
            byte[] raw = "original\nbytes".getBytes(StandardCharsets.UTF_8);
            when(s3.getObjectAsBytes(any(GetObjectRequest.class))).thenReturn(
                    ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), raw));
            assertThat(archive.fetch(KEY)).hasValueSatisfying(bytes -> assertThat(bytes).containsExactly(raw));
            var request = ArgumentCaptor.forClass(GetObjectRequest.class);
            verify(s3).getObjectAsBytes(request.capture());
            assertThat(request.getValue().bucket()).isEqualTo(BUCKET);
            assertThat(request.getValue().key()).isEqualTo(KEY);
        }

        @Test
        void missingKeyReturnsAnEmptyResult() {
            when(s3.getObjectAsBytes(any(GetObjectRequest.class))).thenThrow(
                    NoSuchKeyException.builder().message("missing").statusCode(404).build());
            assertThat(archive.fetch(KEY)).isEmpty();
        }

        @ParameterizedTest @ValueSource(strings = {"write", "read"})
        void unexpectedArchiveFailuresPropagate(String operation) {
            var failure = S3Exception.builder().message("unavailable").statusCode(503).build();
            if (operation.equals("write")) {
                when(s3.putObject(any(PutObjectRequest.class), any(RequestBody.class))).thenThrow(failure);
                assertThatThrownBy(() -> archive.archive(KEY, new byte[]{1})).isSameAs(failure);
            } else {
                when(s3.getObjectAsBytes(any(GetObjectRequest.class))).thenThrow(failure);
                assertThatThrownBy(() -> archive.fetch(KEY)).isSameAs(failure);
            }
        }
    }

    @Nested @DisplayName("A4 — Compensating archive removal adapter")
    class Deletion {
        @Test
        void deletesOnlyTheRequestedObject() {
            archive.remove(KEY);
            var request = ArgumentCaptor.forClass(DeleteObjectRequest.class);
            verify(s3).deleteObject(request.capture());
            assertThat(request.getValue().bucket()).isEqualTo(BUCKET);
            assertThat(request.getValue().key()).isEqualTo(KEY);
            verifyNoMoreInteractions(s3);
        }

        @Test
        void deletionFailurePropagates() {
            var failure = S3Exception.builder().message("delete failed").statusCode(503).build();
            when(s3.deleteObject(any(DeleteObjectRequest.class))).thenThrow(failure);
            assertThatThrownBy(() -> archive.remove(KEY)).isSameAs(failure);
        }
    }
}
