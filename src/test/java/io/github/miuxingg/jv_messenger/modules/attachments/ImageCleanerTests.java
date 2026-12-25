package io.github.miuxingg.jv_messenger.modules.attachments;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.zip.CRC32;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ImageCleanerTests {
    private static final String SECRET = "GPS-SECRET";

    @ParameterizedTest
    @ValueSource(booleans = { false, true })
    void jpegLosesMetadataButKeepsPixelsAndRotation(boolean progressive) throws IOException {
        byte[] plain = jpeg(800, 600, progressive);
        byte[] dirty = concat(Arrays.copyOf(plain, 2),
                jpegSegment(0xE1, concat(ascii("Exif\0\0"), exif(6))),
                jpegSegment(0xFE, ascii(SECRET)),
                Arrays.copyOfRange(plain, 2, plain.length),
                ascii("trailing " + SECRET));

        CleanImage image = ImageCleaner.clean(ImageFormat.JPEG, dirty);

        assertFalse(contains(image.content(), SECRET));
        assertArrayEquals(pixels(plain), pixels(image.content()));
        assertEquals(6, image.orientation());
        assertEquals(600, image.width()); // hiển thị dọc
        assertEquals(800, image.height());
        // Làm sạch lần nữa vẫn đọc được hướng xoay
        assertEquals(6, ImageCleaner.clean(ImageFormat.JPEG, image.content()).orientation());
    }

    @Test
    void pngLosesMetadataButKeepsPixels() throws IOException {
        byte[] plain = encode(picture(500, 300, BufferedImage.TYPE_INT_ARGB), "png");
        int afterHeader = 8 + 25;
        byte[] dirty = concat(Arrays.copyOf(plain, afterHeader),
                pngChunk("tEXt", ascii("Comment\0" + SECRET)),
                pngChunk("eXIf", exif(3)),
                Arrays.copyOfRange(plain, afterHeader, plain.length));

        CleanImage image = ImageCleaner.clean(ImageFormat.PNG, dirty);

        assertFalse(contains(image.content(), SECRET));
        assertArrayEquals(pixels(plain), pixels(image.content()));
        assertEquals(3, image.orientation());
        assertEquals(500, image.width());
        assertEquals(300, image.height());
    }

    @Test
    void webpLosesMetadata() {
        byte[] simple = Base64.getDecoder().decode("UklGRiIAAABXRUJQVlA4IBYAAAAwAQCdASoBAAEADsD+JaQAA3AAAAAA");
        byte[] vp8 = Arrays.copyOfRange(simple, 12, simple.length);
        byte[] vp8x = webpChunk("VP8X", new byte[] { 0x0C, 0, 0, 0, 0, 0, 0, 0, 0, 0 }); // 1x1, có EXIF và XMP
        byte[] chunks = concat(vp8x, vp8, webpChunk("EXIF", exif(8)), webpChunk("XMP ", ascii(SECRET)));
        byte[] dirty = concat(ascii("RIFF"), le32(4 + chunks.length), ascii("WEBP"), chunks);

        CleanImage image = ImageCleaner.clean(ImageFormat.WEBP, dirty);

        assertFalse(contains(image.content(), SECRET));
        assertFalse(contains(image.content(), "XMP "));
        assertTrue(contains(image.content(), "VP8 "));
        assertEquals(8, image.orientation());
        assertEquals(1, image.width());
        assertEquals(image.content().length - 8,
                ByteBuffer.wrap(image.content()).order(ByteOrder.LITTLE_ENDIAN).getInt(4));
    }

    @Test
    void rejectsBrokenImages() throws IOException {
        byte[] jpeg = jpeg(50, 50, false);
        assertThrows(IllegalArgumentException.class,
                () -> ImageCleaner.clean(ImageFormat.JPEG, Arrays.copyOf(jpeg, 100)));
        byte[] png = encode(picture(50, 50, BufferedImage.TYPE_INT_RGB), "png");
        assertThrows(IllegalArgumentException.class,
                () -> ImageCleaner.clean(ImageFormat.PNG, Arrays.copyOf(png, 40)));
    }

    @Test
    void thumbnailIsSmallAndUpright() throws IOException {
        byte[] plain = jpeg(1200, 900, false); // nửa trái đỏ, nửa phải xanh
        byte[] rotated = concat(Arrays.copyOf(plain, 2),
                jpegSegment(0xE1, concat(ascii("Exif\0\0"), exif(6))),
                Arrays.copyOfRange(plain, 2, plain.length));

        var thumbnail = ThumbnailMaker.create(ImageCleaner.clean(ImageFormat.JPEG, rotated)).orElseThrow();
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(thumbnail.content()));

        assertEquals(300, image.getWidth());
        assertEquals(400, image.getHeight());
        // Xoay 90 độ theo chiều kim đồng hồ: bên trái thành bên trên
        assertTrue(new Color(image.getRGB(150, 50)).getRed() > 200);
        assertTrue(new Color(image.getRGB(150, 350)).getBlue() > 200);
    }

    @Test
    void smallImageHasNoThumbnail() throws IOException {
        CleanImage image = ImageCleaner.clean(ImageFormat.JPEG, jpeg(400, 300, false));
        assertTrue(ThumbnailMaker.create(image).isEmpty());
    }

    private static BufferedImage picture(int width, int height, int type) {
        BufferedImage image = new BufferedImage(width, height, type);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.RED);
        g.fillRect(0, 0, width / 2, height);
        g.setColor(Color.BLUE);
        g.fillRect(width / 2, 0, width - width / 2, height);
        g.dispose();
        return image;
    }

    private static byte[] encode(BufferedImage image, String format) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(image, format, out));
        return out.toByteArray();
    }

    private static byte[] jpeg(int width, int height, boolean progressive) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (var output = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(output);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setProgressiveMode(progressive ? ImageWriteParam.MODE_DEFAULT : ImageWriteParam.MODE_DISABLED);
            writer.write(null, new IIOImage(picture(width, height, BufferedImage.TYPE_INT_RGB), null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    private static int[] pixels(byte[] content) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(content));
        return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
    }

    // EXIF dạng little-endian, như ảnh từ điện thoại
    private static byte[] exif(int orientation) {
        byte[] tiff = ByteBuffer.allocate(26).order(ByteOrder.LITTLE_ENDIAN)
                .put(ascii("II")).putShort((short) 42).putInt(8).putShort((short) 1)
                .putShort((short) 0x0112).putShort((short) 3).putInt(1).putInt(orientation).putInt(0).array();
        return concat(tiff, ascii(SECRET));
    }

    private static byte[] jpegSegment(int marker, byte[] data) {
        return ByteBuffer.allocate(4 + data.length)
                .put((byte) 0xFF).put((byte) marker).putShort((short) (2 + data.length)).put(data).array();
    }

    private static byte[] pngChunk(String type, byte[] data) {
        CRC32 crc = new CRC32();
        crc.update(ascii(type));
        crc.update(data);
        return ByteBuffer.allocate(12 + data.length)
                .putInt(data.length).put(ascii(type)).put(data).putInt((int) crc.getValue()).array();
    }

    private static byte[] webpChunk(String type, byte[] data) {
        return concat(ascii(type), le32(data.length), data, new byte[data.length & 1]);
    }

    private static byte[] le32(int value) {
        return ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array();
    }

    private static byte[] ascii(String value) {
        return value.getBytes(StandardCharsets.ISO_8859_1);
    }

    private static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            out.writeBytes(part);
        }
        return out.toByteArray();
    }

    private static boolean contains(byte[] content, String text) {
        return new String(content, StandardCharsets.ISO_8859_1).contains(text);
    }
}
