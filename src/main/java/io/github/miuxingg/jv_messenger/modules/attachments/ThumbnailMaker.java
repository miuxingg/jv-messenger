package io.github.miuxingg.jv_messenger.modules.attachments;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.Optional;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

final class ThumbnailMaker {
    static final int MAX_SIDE = 400;
    private static final long MAX_PIXELS = 50_000_000;
    private static final Logger log = LoggerFactory.getLogger(ThumbnailMaker.class);

    record Thumbnail(byte[] content, String mimeType) {
    }

    private ThumbnailMaker() {
    }

    /**
     * Rỗng khi ảnh đã đủ nhỏ, quá nhiều điểm ảnh, hoặc Java không đọc được (WebP).
     * Khi đó client dùng ảnh gốc.
     */
    static Optional<Thumbnail> create(CleanImage image) {
        long pixels = (long) image.width() * image.height();
        if (Math.max(image.width(), image.height()) <= MAX_SIDE || pixels > MAX_PIXELS) {
            return Optional.empty();
        }
        try {
            BufferedImage source = readReduced(image.content());
            return source == null ? Optional.empty() : Optional.of(draw(source, image.orientation()));
        } catch (IOException | RuntimeException | LinkageError ex) {
            log.warn("Cannot create thumbnail: {}", ex.toString());
            return Optional.empty();
        }
    }

    // Bỏ bớt điểm ảnh ngay khi đọc, để ảnh lớn không chiếm hàng trăm MB bộ nhớ
    private static BufferedImage readReduced(byte[] content) throws IOException {
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(content))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                return null;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int longSide = Math.max(reader.getWidth(0), reader.getHeight(0));
                int step = Math.max(1, longSide / (MAX_SIDE * 2));
                ImageReadParam param = reader.getDefaultReadParam();
                param.setSourceSubsampling(step, step, 0, 0);
                return reader.read(0, param);
            } finally {
                reader.dispose();
            }
        }
    }

    private static Thumbnail draw(BufferedImage source, int orientation) throws IOException {
        double scale = Math.min(1, (double) MAX_SIDE / Math.max(source.getWidth(), source.getHeight()));
        int w = Math.max(1, (int) Math.round(source.getWidth() * scale));
        int h = Math.max(1, (int) Math.round(source.getHeight() * scale));
        boolean rotated = orientation >= 5;
        boolean transparent = source.getColorModel().hasAlpha();

        BufferedImage target = new BufferedImage(rotated ? h : w, rotated ? w : h,
                transparent ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D g = target.createGraphics();
        try {
            if (!transparent) {
                g.setColor(Color.WHITE);
                g.fillRect(0, 0, target.getWidth(), target.getHeight());
            }
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.transform(rotation(orientation, w, h));
            g.drawImage(source, 0, 0, w, h, null);
        } finally {
            g.dispose();
        }

        String format = transparent ? "png" : "jpeg";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!ImageIO.write(target, format, out)) {
            throw new IOException("No writer for " + format);
        }
        return new Thumbnail(out.toByteArray(), "image/" + format);
    }

    // 8 hướng theo chuẩn EXIF
    private static AffineTransform rotation(int orientation, int w, int h) {
        return switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);
            case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);
            case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);
            case 7 -> new AffineTransform(0, -1, -1, 0, h, w);
            case 8 -> new AffineTransform(0, -1, 1, 0, 0, w);
            default -> new AffineTransform();
        };
    }
}
