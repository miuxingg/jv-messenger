package io.github.miuxingg.jv_messenger.shared.storage;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ContentDisposition;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

import io.github.miuxingg.jv_messenger.config.StorageProperties;
import io.github.miuxingg.jv_messenger.shared.exception.AppException;
import io.github.miuxingg.jv_messenger.shared.exception.ErrorCode;
import jakarta.annotation.PreDestroy;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;

/** Lưu file trên Cloudflare R2 qua API tương thích S3. */
@Service
public class S3StorageService implements StorageService {
    private static final Logger log = LoggerFactory.getLogger(S3StorageService.class);

    private final StorageProperties props;
    // null khi chưa cấu hình: app vẫn chạy, chỉ các API file báo lỗi 503
    private final S3Client client;
    private final S3Presigner presigner;

    public S3StorageService(StorageProperties props) {
        this.props = props;
        if (!props.isConfigured()) {
            log.warn("File storage is not configured (app.storage.*), attachments are disabled");
            this.client = null;
            this.presigner = null;
            return;
        }

        URI endpoint = URI.create(props.endpoint());
        Region region = Region.of("auto"); // SDK bắt buộc phải có, R2 không dùng
        var credentials = StaticCredentialsProvider.create(
                AwsBasicCredentials.create(props.accessKey(), props.secretKey()));
        S3Configuration s3Config = S3Configuration.builder()
                .pathStyleAccessEnabled(true)
                .chunkedEncodingEnabled(false) // nếu bật, R2 trả 403 SignatureDoesNotMatch
                .build();

        this.client = S3Client.builder()
                .endpointOverride(endpoint)
                .region(region)
                .credentialsProvider(credentials)
                .serviceConfiguration(s3Config)
                .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                .overrideConfiguration(c -> c.apiCallTimeout(Duration.ofSeconds(60)))
                .build();
        this.presigner = S3Presigner.builder()
                .endpointOverride(endpoint)
                .region(region)
                .credentialsProvider(credentials)
                .serviceConfiguration(s3Config)
                .build();
    }

    @Override
    public PresignedUrl presignUpload(String key, String contentType, long sizeBytes) {
        requireConfigured();
        PresignedPutObjectRequest signed = presigner.presignPutObject(p -> p
                .signatureDuration(props.uploadUrlTtl())
                .putObjectRequest(r -> r.bucket(props.bucket()).key(key)
                        .contentType(contentType).contentLength(sizeBytes)));
        return new PresignedUrl(signed.url().toString(), signed.expiration());
    }

    @Override
    public PresignedUrl presignInline(String key) {
        return presignGet(GetObjectRequest.builder()
                .bucket(props.bucket()).key(key)
                .responseContentDisposition("inline")
                .build());
    }

    @Override
    public PresignedUrl presignDownload(String key, String fileName) {
        return presignGet(GetObjectRequest.builder()
                .bucket(props.bucket()).key(key)
                .responseContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE)
                .responseContentDisposition(ContentDisposition.attachment()
                        .filename(fileName, StandardCharsets.UTF_8).build().toString())
                .build());
    }

    private PresignedUrl presignGet(GetObjectRequest request) {
        requireConfigured();
        PresignedGetObjectRequest signed = presigner.presignGetObject(p -> p
                .signatureDuration(props.downloadUrlTtl())
                .getObjectRequest(request));
        return new PresignedUrl(signed.url().toString(), signed.expiration());
    }

    @Override
    public Optional<StoredObject> find(String key) {
        return call(key, () -> {
            try {
                HeadObjectResponse head = client.headObject(r -> r.bucket(props.bucket()).key(key));
                return Optional.of(new StoredObject(head.eTag(), head.contentLength()));
            } catch (S3Exception ex) {
                if (ex.statusCode() == 404) {
                    return Optional.empty();
                }
                throw ex;
            }
        });
    }

    @Override
    public byte[] read(String key, String etag, long maxBytes) {
        return call(key, () -> client.getObjectAsBytes(r -> r
                .bucket(props.bucket()).key(key).ifMatch(etag)
                .range("bytes=0-" + (maxBytes - 1))).asByteArray());
    }

    @Override
    public void copy(String sourceKey, String etag, String targetKey) {
        call(sourceKey, () -> client.copyObject(r -> r
                .sourceBucket(props.bucket()).sourceKey(sourceKey).copySourceIfMatch(etag)
                .destinationBucket(props.bucket()).destinationKey(targetKey)));
    }

    @Override
    public void put(String key, String contentType, byte[] content) {
        call(key, () -> client.putObject(r -> r
                .bucket(props.bucket()).key(key).contentType(contentType),
                RequestBody.fromBytes(content)));
    }

    @Override
    public void delete(String key) {
        call(key, () -> client.deleteObject(r -> r.bucket(props.bucket()).key(key)));
    }

    private <T> T call(String key, Supplier<T> action) {
        requireConfigured();
        try {
            return action.get();
        } catch (SdkException ex) {
            // 404: file đã bị xóa, 412: etag không khớp
            if (ex instanceof S3Exception s3 && (s3.statusCode() == 404 || s3.statusCode() == 412)) {
                throw new FileChangedException(key);
            }
            log.error("Storage request failed for {}", key, ex);
            throw new AppException(ErrorCode.STORAGE_UNAVAILABLE);
        }
    }

    private void requireConfigured() {
        if (client == null) {
            throw new AppException(ErrorCode.STORAGE_UNAVAILABLE);
        }
    }

    @PreDestroy
    void close() {
        if (client != null) {
            client.close();
            presigner.close();
        }
    }
}
