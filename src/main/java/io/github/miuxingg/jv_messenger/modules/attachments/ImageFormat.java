package io.github.miuxingg.jv_messenger.modules.attachments;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

/** Các loại ảnh được hiển thị trực tiếp. Loại khác (SVG, HTML, HEIC...) là file tải về. */
public enum ImageFormat {
    JPEG("image/jpeg"), PNG("image/png"), GIF("image/gif"), WEBP("image/webp");

    /** Số byte đầu cần đọc để nhận ra loại ảnh. */
    public static final int HEADER_SIZE = 12;

    private final String mimeType;

    ImageFormat(String mimeType) {
        this.mimeType = mimeType;
    }

    public String getMimeType() {
        return mimeType;
    }

    public static boolean isImage(String mimeType) {
        return Arrays.stream(values()).anyMatch(f -> f.mimeType.equals(mimeType));
    }

    /** Dựa vào nội dung thật, không dựa vào loại hay tên file mà client khai báo. */
    public static Optional<ImageFormat> detect(byte[] b) {
        if (matches(b, 0, "\u00FF\u00D8\u00FF")) {
            return Optional.of(JPEG);
        }
        if (matches(b, 0, "\u0089PNG\r\n\u001A\n")) {
            return Optional.of(PNG);
        }
        if (matches(b, 0, "GIF87a") || matches(b, 0, "GIF89a")) {
            return Optional.of(GIF);
        }
        if (matches(b, 0, "RIFF") && matches(b, 8, "WEBP")) {
            return Optional.of(WEBP);
        }
        return Optional.empty();
    }

    static boolean matches(byte[] b, int offset, String expected) {
        byte[] e = expected.getBytes(StandardCharsets.ISO_8859_1);
        return b.length >= offset + e.length && Arrays.equals(b, offset, offset + e.length, e, 0, e.length);
    }
}
