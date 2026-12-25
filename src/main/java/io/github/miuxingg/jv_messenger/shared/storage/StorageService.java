package io.github.miuxingg.jv_messenger.shared.storage;

import java.util.Optional;

/** Nơi lưu file. Code nghiệp vụ chỉ dùng interface này, không gọi thẳng R2/S3. */
public interface StorageService {

    /** URL để client PUT file. Client phải gửi đúng Content-Type và dung lượng đã ký. */
    PresignedUrl presignUpload(String key, String contentType, long sizeBytes);

    /** URL để hiển thị trực tiếp, chỉ dùng cho ảnh đã kiểm tra. */
    PresignedUrl presignInline(String key);

    /** URL luôn khiến trình duyệt tải file về, không mở. */
    PresignedUrl presignDownload(String key, String fileName);

    Optional<StoredObject> find(String key);

    /** Đọc tối đa maxBytes đầu tiên. Ném FileChangedException nếu file không còn khớp etag. */
    byte[] read(String key, String etag, long maxBytes);

    /** Copy file. Ném FileChangedException nếu file nguồn không còn khớp etag. */
    void copy(String sourceKey, String etag, String targetKey);

    void put(String key, String contentType, byte[] content);

    /** Không báo lỗi nếu file không tồn tại. */
    void delete(String key);
}
