package io.github.miuxingg.jv_messenger.modules.attachments;

import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import io.github.miuxingg.jv_messenger.config.AttachmentProperties;
import io.github.miuxingg.jv_messenger.shared.storage.StorageService;
import lombok.RequiredArgsConstructor;

/** Xóa file upload rồi nhưng không gửi, và file của tin nhắn đã xóa. */
@Component
@RequiredArgsConstructor
public class AttachmentCleaner {
    private static final Logger log = LoggerFactory.getLogger(AttachmentCleaner.class);
    private static final int BATCH_SIZE = 20;

    private final AttachmentRepository attachmentRepository;
    private final StorageService storage;
    private final AttachmentProperties props;
    private final TransactionTemplate transaction;

    @Scheduled(initialDelayString = "PT5M", fixedDelayString = "PT1H")
    public void deleteUnused() {
        try {
            int deleted;
            do {
                deleted = transaction.execute(status -> deleteBatch());
            } while (deleted == BATCH_SIZE);
        } catch (RuntimeException ex) {
            log.warn("Attachment cleanup stopped, will retry on the next run", ex);
        }
    }

    // Xóa file trước, xóa dòng sau: nếu lỗi giữa chừng thì lần chạy sau làm lại được
    private int deleteBatch() {
        List<AttachmentEntity> unused = attachmentRepository
                .findUnusedForUpdate(Instant.now().minus(props.unusedTtl()), BATCH_SIZE);
        for (AttachmentEntity attachment : unused) {
            storage.delete(attachment.uploadKey());
            storage.delete(attachment.getStorageKey());
            storage.delete(attachment.newThumbnailKey());
        }
        attachmentRepository.deleteAll(unused);
        return unused.size();
    }
}
