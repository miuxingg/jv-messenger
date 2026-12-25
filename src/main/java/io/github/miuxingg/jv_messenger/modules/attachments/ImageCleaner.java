package io.github.miuxingg.jv_messenger.modules.attachments;

import static io.github.miuxingg.jv_messenger.modules.attachments.ImageFormat.matches;

import java.io.ByteArrayOutputStream;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.zip.CRC32;

/**
 * Xóa metadata của ảnh (EXIF, XMP, ghi chú...), vì ảnh chụp có thể chứa vị trí GPS.
 * Chỉ bỏ các khối metadata, không nén lại, nên chất lượng ảnh giữ nguyên và ảnh động vẫn chạy.
 * Hướng xoay được giữ lại, nếu không ảnh chụp dọc sẽ bị nằm ngang.
 */
final class ImageCleaner {
    private static final String EXIF_HEADER = "Exif\0\0";
    private static final int ORIENTATION_TAG = 0x0112;
    private static final Set<String> PNG_METADATA = Set.of("tEXt", "zTXt", "iTXt", "tIME");

    private ImageCleaner() {
    }

    /** Ném IllegalArgumentException nếu file hỏng. */
    static CleanImage clean(ImageFormat format, byte[] in) {
        try {
            CleanImage image = switch (format) {
                case JPEG -> jpeg(in);
                case PNG -> png(in);
                case WEBP -> webp(in);
                case GIF -> gif(in);
            };
            if (image.width() <= 0 || image.height() <= 0) {
                throw new IllegalArgumentException("Missing image size");
            }
            return image;
        } catch (IndexOutOfBoundsException | BufferUnderflowException ex) {
            throw new IllegalArgumentException("Truncated image", ex);
        }
    }

    private static CleanImage jpeg(byte[] in) {
        ByteArrayOutputStream body = new ByteArrayOutputStream(in.length);
        int width = 0;
        int height = 0;
        int orientation = 1;
        boolean hasPixels = false;

        int pos = 2; // sau marker SOI
        while (true) {
            while (pos < in.length && u8(in, pos) != 0xFF) {
                pos++;
            }
            while (pos + 1 < in.length && u8(in, pos + 1) == 0xFF) {
                pos++;
            }
            if (pos + 1 >= in.length) {
                break;
            }
            int marker = u8(in, pos + 1);
            if (marker == 0xD9) { // EOI. Bỏ mọi thứ phía sau, có thể là ảnh phụ kèm EXIF riêng
                break;
            }
            if (marker <= 0x01 || (marker >= 0xD0 && marker <= 0xD8)) { // marker không có nội dung
                pos += 2;
                continue;
            }

            int length = u16(in, pos + 2);
            int end = pos + 2 + length;
            if (length < 2 || end > in.length) {
                throw new IllegalArgumentException("Bad JPEG segment");
            }
            boolean isFrameHeader = marker >= 0xC0 && marker <= 0xCF
                    && marker != 0xC4 && marker != 0xC8 && marker != 0xCC;
            if (isFrameHeader) {
                height = u16(in, pos + 5);
                width = u16(in, pos + 7);
            } else if (marker == 0xE1 && matches(in, pos + 4, EXIF_HEADER)) {
                orientation = readOrientation(in, pos + 10, end);
            }
            if (keepJpegSegment(marker, in, pos)) {
                body.write(in, pos, end - pos);
            }
            pos = end;

            if (marker == 0xDA) { // SOS: sau nó là dữ liệu điểm ảnh, kéo dài đến marker kế tiếp
                hasPixels = true;
                int start = pos;
                while (pos < in.length && !isMarkerAt(in, pos)) {
                    pos++;
                }
                body.write(in, start, pos - start);
            }
        }
        if (!hasPixels) {
            throw new IllegalArgumentException("JPEG without image data");
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream(body.size() + 64);
        out.writeBytes(new byte[] { (byte) 0xFF, (byte) 0xD8 });
        if (orientation != 1) {
            byte[] tiff = orientationOnlyTiff(orientation);
            out.writeBytes(ByteBuffer.allocate(4 + EXIF_HEADER.length() + tiff.length)
                    .putShort((short) 0xFFE1)
                    .putShort((short) (2 + EXIF_HEADER.length() + tiff.length))
                    .put(EXIF_HEADER.getBytes(StandardCharsets.ISO_8859_1))
                    .put(tiff).array());
        }
        out.writeBytes(body.toByteArray());
        out.writeBytes(new byte[] { (byte) 0xFF, (byte) 0xD9 });
        return result(out, width, height, orientation);
    }

    // Trong dữ liệu điểm ảnh, FF 00 và FF D0..D7 không phải là marker kết thúc
    private static boolean isMarkerAt(byte[] in, int pos) {
        if (u8(in, pos) != 0xFF || pos + 1 >= in.length) {
            return false;
        }
        int next = u8(in, pos + 1);
        return next != 0x00 && next != 0xFF && !(next >= 0xD0 && next <= 0xD7);
    }

    private static boolean keepJpegSegment(int marker, byte[] in, int pos) {
        if (marker == 0xFE) { // ghi chú
            return false;
        }
        if (marker < 0xE0 || marker > 0xEF) { // không phải metadata
            return true;
        }
        return switch (marker) {
            case 0xE0, 0xEE -> true; // JFIF, Adobe: cần để giải mã màu
            case 0xE2 -> matches(in, pos + 4, "ICC_PROFILE\0"); // hệ màu
            default -> false;
        };
    }

    private static CleanImage png(byte[] in) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(in.length);
        out.write(in, 0, 8);
        ByteBuffer buf = ByteBuffer.wrap(in);
        int width = 0;
        int height = 0;
        int orientation = 1;

        int pos = 8;
        while (true) {
            int length = buf.getInt(pos);
            int end = Math.addExact(pos + 12, checkLength(length, in.length));
            if (end > in.length) {
                throw new IllegalArgumentException("Bad PNG chunk");
            }
            String type = new String(in, pos + 4, 4, StandardCharsets.ISO_8859_1);
            if (type.equals("IHDR")) {
                width = buf.getInt(pos + 8);
                height = buf.getInt(pos + 12);
            }
            if (type.equals("eXIf")) {
                orientation = readOrientation(in, pos + 8, end - 4);
                if (orientation != 1) {
                    out.writeBytes(pngChunk(type, orientationOnlyTiff(orientation)));
                }
            } else if (!PNG_METADATA.contains(type)) {
                out.write(in, pos, end - pos);
            }
            pos = end;
            if (type.equals("IEND")) {
                return result(out, width, height, orientation);
            }
        }
    }

    private static byte[] pngChunk(String type, byte[] data) {
        byte[] name = type.getBytes(StandardCharsets.ISO_8859_1);
        CRC32 crc = new CRC32();
        crc.update(name);
        crc.update(data);
        return ByteBuffer.allocate(12 + data.length)
                .putInt(data.length).put(name).put(data).putInt((int) crc.getValue()).array();
    }

    private static CleanImage webp(byte[] in) {
        ByteBuffer buf = ByteBuffer.wrap(in).order(ByteOrder.LITTLE_ENDIAN);
        ByteArrayOutputStream chunks = new ByteArrayOutputStream(in.length);
        int fileEnd = Math.min(in.length, 8 + checkLength(buf.getInt(4), in.length));
        int width = 0;
        int height = 0;
        int orientation = 1;

        int pos = 12;
        while (pos + 8 <= fileEnd) {
            String type = new String(in, pos, 4, StandardCharsets.ISO_8859_1);
            int length = checkLength(buf.getInt(pos + 4), in.length);
            int data = pos + 8;
            if (data + length > in.length) {
                throw new IllegalArgumentException("Bad WebP chunk");
            }
            byte[] chunk = new byte[8 + length + (length & 1)]; // chunk luôn có độ dài chẵn
            System.arraycopy(in, pos, chunk, 0, 8 + length);

            switch (type) {
                case "VP8X" -> {
                    width = 1 + u24le(in, data + 4);
                    height = 1 + u24le(in, data + 7);
                    chunk[8] &= (byte) ~0x04; // cờ "có XMP"
                }
                case "VP8 " -> {
                    if (width == 0) {
                        width = buf.getShort(data + 6) & 0x3FFF;
                        height = buf.getShort(data + 8) & 0x3FFF;
                    }
                }
                case "VP8L" -> {
                    if (width == 0) {
                        int bits = buf.getInt(data + 1);
                        width = 1 + (bits & 0x3FFF);
                        height = 1 + ((bits >> 14) & 0x3FFF);
                    }
                }
                case "EXIF" -> {
                    int tiff = matches(in, data, EXIF_HEADER) ? data + 6 : data;
                    orientation = readOrientation(in, tiff, data + length);
                    byte[] exif = orientationOnlyTiff(orientation);
                    chunk = ByteBuffer.allocate(8 + exif.length).order(ByteOrder.LITTLE_ENDIAN)
                            .put(in, pos, 4).putInt(exif.length).put(exif).array();
                }
                default -> {
                    // giữ nguyên
                }
            }
            if (!type.equals("XMP ")) {
                chunks.writeBytes(chunk);
            }
            pos = data + length + (length & 1);
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream(chunks.size() + 12);
        out.writeBytes(ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
                .put(in, 0, 4).putInt(4 + chunks.size()).put(in, 8, 4).array());
        out.writeBytes(chunks.toByteArray());
        return result(out, width, height, orientation);
    }

    // GIF không có EXIF, chỉ cần đọc kích thước
    private static CleanImage gif(byte[] in) {
        ByteBuffer buf = ByteBuffer.wrap(in).order(ByteOrder.LITTLE_ENDIAN);
        return new CleanImage(in, buf.getShort(6) & 0xFFFF, buf.getShort(8) & 0xFFFF, 1);
    }

    private static CleanImage result(ByteArrayOutputStream out, int width, int height, int orientation) {
        boolean rotated = orientation >= 5; // 5..8: xoay 90 độ, đổi chỗ rộng và cao
        return new CleanImage(out.toByteArray(), rotated ? height : width, rotated ? width : height, orientation);
    }

    // EXIF dùng định dạng TIFF. Metadata hỏng thì coi như không xoay, không từ chối ảnh
    private static int readOrientation(byte[] in, int start, int end) {
        try {
            ByteBuffer tiff = ByteBuffer.wrap(in, start, end - start).slice();
            tiff.order(tiff.get(0) == 'I' ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
            int ifd = tiff.getInt(4);
            int count = tiff.getShort(ifd) & 0xFFFF;
            for (int i = 0; i < count; i++) {
                int entry = ifd + 2 + i * 12;
                if ((tiff.getShort(entry) & 0xFFFF) == ORIENTATION_TAG) {
                    int value = tiff.getShort(entry + 8);
                    return value >= 1 && value <= 8 ? value : 1;
                }
            }
        } catch (IndexOutOfBoundsException ex) {
            // rơi xuống dưới
        }
        return 1;
    }

    private static byte[] orientationOnlyTiff(int orientation) {
        return ByteBuffer.allocate(26)
                .put((byte) 'M').put((byte) 'M').putShort((short) 42).putInt(8)
                .putShort((short) 1) // một trường
                .putShort((short) ORIENTATION_TAG).putShort((short) 3).putInt(1)
                .putShort((short) orientation).putShort((short) 0)
                .putInt(0).array();
    }

    private static int checkLength(int length, int max) {
        if (length < 0 || length > max) {
            throw new IllegalArgumentException("Bad chunk length");
        }
        return length;
    }

    private static int u8(byte[] in, int pos) {
        return in[pos] & 0xFF;
    }

    private static int u16(byte[] in, int pos) {
        return u8(in, pos) << 8 | u8(in, pos + 1);
    }

    private static int u24le(byte[] in, int pos) {
        return u8(in, pos) | u8(in, pos + 1) << 8 | u8(in, pos + 2) << 16;
    }
}
