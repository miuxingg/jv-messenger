package io.github.miuxingg.jv_messenger.modules.attachments;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Semaphore;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.miuxingg.jv_messenger.config.AttachmentProperties;
import io.github.miuxingg.jv_messenger.modules.attachments.dto.AttachmentResponse;
import io.github.miuxingg.jv_messenger.modules.attachments.dto.CreateAttachmentRequest;
import io.github.miuxingg.jv_messenger.modules.attachments.dto.CreateAttachmentResponse;
import io.github.miuxingg.jv_messenger.modules.messenger.ConversationMemberRepository;
import io.github.miuxingg.jv_messenger.modules.messenger.entities.ConversationMemberId;
import io.github.miuxingg.jv_messenger.modules.messenger.entities.MessageEntity;
import io.github.miuxingg.jv_messenger.modules.users.UserRepository;
import io.github.miuxingg.jv_messenger.shared.exception.AppException;
import io.github.miuxingg.jv_messenger.shared.exception.ErrorCode;
import io.github.miuxingg.jv_messenger.shared.storage.FileChangedException;
import io.github.miuxingg.jv_messenger.shared.storage.PresignedUrl;
import io.github.miuxingg.jv_messenger.shared.storage.StorageService;
import io.github.miuxingg.jv_messenger.shared.storage.StoredObject;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AttachmentService {
    private static final Logger log = LoggerFactory.getLogger(AttachmentService.class);

    private final AttachmentRepository attachmentRepository;
    private final ConversationMemberRepository conversationMemberRepository;
    private final UserRepository userRepository;
    private final StorageService storage;
    private final AttachmentProperties props;

    // Mỗi ảnh được tải trọn vào bộ nhớ, nên giới hạn số ảnh xử lý cùng lúc
    private final Semaphore imageSlots = new Semaphore(4);

    @Transactional
    public CreateAttachmentResponse create(UUID userId, CreateAttachmentRequest req) {
        String mimeType = req.mimeType().toLowerCase(Locale.ROOT);
        requireAllowedSize(ImageFormat.isImage(mimeType), req.sizeBytes());

        AttachmentEntity attachment = attachmentRepository.save(new AttachmentEntity(
                userRepository.getReferenceById(userId), req.fileName(), mimeType, req.sizeBytes()));
        PresignedUrl upload = storage.presignUpload(attachment.uploadKey(), mimeType, req.sizeBytes());
        return new CreateAttachmentResponse(attachment.getId(), upload.url(), mimeType, upload.expiresAt());
    }

    /**
     * Kiểm tra file đã upload rồi chuyển từ tmp/ sang files/.
     * Không dùng @Transactional, để không giữ kết nối DB trong lúc chờ storage.
     */
    public AttachmentResponse complete(UUID userId, UUID attachmentId) {
        AttachmentEntity attachment = findOwn(userId, attachmentId);
        if (attachment.getStatus() == AttachmentStatus.READY) { // gọi lại thì trả kết quả cũ
            return toResponse(attachment);
        }
        if (attachmentRepository.changeStatus(attachmentId, AttachmentStatus.PENDING,
                AttachmentStatus.PROCESSING) == 0) {
            throw new AppException(ErrorCode.ATTACHMENT_PROCESSING);
        }

        try {
            process(attachment);
        } catch (FileChangedException ex) {
            throw new AppException(ErrorCode.ATTACHMENT_NOT_UPLOADED);
        } finally {
            // Chỉ có tác dụng khi xử lý lỗi: cho phép client thử lại
            attachmentRepository.changeStatus(attachmentId, AttachmentStatus.PROCESSING, AttachmentStatus.PENDING);
        }

        deleteUpload(attachment);
        return toResponse(findOwn(userId, attachmentId));
    }

    private void process(AttachmentEntity attachment) {
        String uploadKey = attachment.uploadKey();
        StoredObject upload = storage.find(uploadKey)
                .orElseThrow(() -> new AppException(ErrorCode.ATTACHMENT_NOT_UPLOADED));
        if (upload.sizeBytes() != attachment.getSizeBytes()) {
            throw new AppException(ErrorCode.ATTACHMENT_INVALID, "File size does not match");
        }

        Optional<ImageFormat> format = ImageFormat
                .detect(storage.read(uploadKey, upload.etag(), ImageFormat.HEADER_SIZE));
        if (format.isPresent()) {
            requireAllowedSize(true, upload.sizeBytes());
            processImage(attachment, upload, format.get());
        } else if (attachment.getType() == AttachmentType.IMAGE) {
            throw new AppException(ErrorCode.ATTACHMENT_INVALID, "File is not a valid image");
        } else {
            storage.copy(uploadKey, upload.etag(), attachment.getStorageKey());
            attachmentRepository.markReady(attachment.getId(), attachment.getMimeType(), upload.sizeBytes(),
                    null, null, null);
        }
    }

    private void processImage(AttachmentEntity attachment, StoredObject upload, ImageFormat format) {
        imageSlots.acquireUninterruptibly();
        try {
            byte[] original = storage.read(attachment.uploadKey(), upload.etag(), upload.sizeBytes());
            CleanImage image;
            try {
                image = ImageCleaner.clean(format, original);
            } catch (IllegalArgumentException ex) {
                throw new AppException(ErrorCode.ATTACHMENT_INVALID, "File is not a valid image");
            }
            storage.put(attachment.getStorageKey(), format.getMimeType(), image.content());

            String thumbnailKey = ThumbnailMaker.create(image).map(thumbnail -> {
                String key = attachment.newThumbnailKey();
                storage.put(key, thumbnail.mimeType(), thumbnail.content());
                return key;
            }).orElse(null);

            attachmentRepository.markReady(attachment.getId(), format.getMimeType(), image.content().length,
                    image.width(), image.height(), thumbnailKey);
        } finally {
            imageSlots.release();
        }
    }

    // Nếu lỗi thì bỏ qua: lifecycle rule của bucket sẽ xóa tmp/
    private void deleteUpload(AttachmentEntity attachment) {
        try {
            storage.delete(attachment.uploadKey());
        } catch (RuntimeException ex) {
            log.warn("Cannot delete {}", attachment.uploadKey());
        }
    }

    /** Lấy URL mới khi URL cũ hết hạn. */
    @Transactional(readOnly = true)
    public AttachmentResponse findOne(UUID userId, UUID attachmentId) {
        AttachmentEntity attachment = attachmentRepository.findReadyWithMessage(attachmentId)
                .filter(a -> canView(userId, a))
                .orElseThrow(() -> new AppException(ErrorCode.ATTACHMENT_NOT_FOUND));
        return toResponse(attachment);
    }

    private boolean canView(UUID userId, AttachmentEntity attachment) {
        MessageEntity message = attachment.getMessage();
        if (message == null) { // chưa gửi: chỉ người upload xem được
            return attachment.getUploader().getId().equals(userId);
        }
        return message.getDeletedAt() == null && conversationMemberRepository.existsByIdAndLeftAtIsNull(
                new ConversationMemberId(userId, message.getConversation().getId()));
    }

    /** Gắn file vào tin nhắn. Phải gọi trong transaction gửi tin. */
    public void attachToMessage(UUID userId, MessageEntity message, List<UUID> attachmentIds) {
        List<UUID> ids = attachmentIds.stream().distinct().toList();
        Map<UUID, AttachmentEntity> found = attachmentRepository.findAllForUpdate(ids).stream()
                .collect(Collectors.toMap(AttachmentEntity::getId, Function.identity()));

        for (int i = 0; i < ids.size(); i++) {
            AttachmentEntity attachment = found.get(ids.get(i));
            if (attachment == null || !attachment.getUploader().getId().equals(userId)) {
                throw new AppException(ErrorCode.ATTACHMENT_NOT_FOUND);
            }
            if (attachment.getStatus() != AttachmentStatus.READY || attachment.getMessage() != null) {
                throw new AppException(ErrorCode.ATTACHMENT_NOT_USABLE);
            }
            attachment.attachTo(message, i);
        }
    }

    /** Gỡ file khỏi tin đã xóa. AttachmentCleaner sẽ xóa file thật sau. */
    public void detachFromMessage(UUID messageId) {
        attachmentRepository.detachFromMessage(messageId);
    }

    /** Tải file của nhiều tin trong 1 query, tránh N+1. */
    public Map<UUID, List<AttachmentResponse>> findByMessageIds(Collection<UUID> messageIds) {
        if (messageIds.isEmpty()) {
            return Map.of();
        }
        return attachmentRepository.findByMessageIds(messageIds).stream()
                .collect(Collectors.groupingBy(a -> a.getMessage().getId(),
                        Collectors.mapping(this::toResponse, Collectors.toList())));
    }

    private AttachmentEntity findOwn(UUID userId, UUID attachmentId) {
        return attachmentRepository.findByIdAndUploaderId(attachmentId, userId)
                .orElseThrow(() -> new AppException(ErrorCode.ATTACHMENT_NOT_FOUND));
    }

    private void requireAllowedSize(boolean image, long sizeBytes) {
        if (sizeBytes > (image ? props.maxImageSize() : props.maxFileSize()).toBytes()) {
            throw new AppException(ErrorCode.ATTACHMENT_TOO_LARGE);
        }
    }

    // Ký URL là phép tính tại chỗ, không gọi storage
    private AttachmentResponse toResponse(AttachmentEntity a) {
        PresignedUrl url = a.getType() == AttachmentType.IMAGE
                ? storage.presignInline(a.getStorageKey())
                : storage.presignDownload(a.getStorageKey(), a.getFileName());
        String thumbnailUrl = a.getThumbnailKey() == null ? null : storage.presignInline(a.getThumbnailKey()).url();
        return new AttachmentResponse(a.getId(), a.getType(), a.getFileName(), a.getMimeType(), a.getSizeBytes(),
                a.getWidth(), a.getHeight(), url.url(), thumbnailUrl, url.expiresAt());
    }
}
