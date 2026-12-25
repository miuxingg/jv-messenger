package io.github.miuxingg.jv_messenger.modules.attachments;

public enum AttachmentStatus {
    PENDING, // đã cấp URL upload, chưa kiểm tra file
    PROCESSING, // đang kiểm tra file
    READY // dùng được để gửi tin
}
