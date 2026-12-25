package io.github.miuxingg.jv_messenger.modules.attachments;

/** Ảnh đã xóa metadata. width và height là kích thước khi hiển thị (đã tính hướng xoay). */
public record CleanImage(byte[] content, int width, int height, int orientation) {
}
