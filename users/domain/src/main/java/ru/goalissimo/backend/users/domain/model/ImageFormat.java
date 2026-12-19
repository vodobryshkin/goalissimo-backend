package ru.goalissimo.backend.users.domain.model;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

/**
 * Допустимый формат загружаемого изображения.
 */
public enum ImageFormat {
    PNG, JPEG;

    private static final int MAX_BYTES = 1_048_576;
    private static final long MAX_PIXELS = 4_194_304L;

    /**
     * Проверяет размер и декодирует изображение с ограничением числа пикселей.
     *
     * @param bytes исходный файл
     * @return распознанный формат
     * @throws IllegalArgumentException если файл пуст, повреждён или превышает ограничения
     */
    public static ImageFormat detect(byte[] bytes) {
        if (bytes.length == 0) {
            throw new IllegalArgumentException("EMPTY_IMAGE");
        }
        if (bytes.length > MAX_BYTES) {
            throw new IllegalArgumentException("IMAGE_TOO_LARGE");
        }
        try (var input = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw unsupported();
            }
            var reader = readers.next();
            try {
                String format = reader.getFormatName().toUpperCase(Locale.ROOT);
                if (!"PNG".equals(format) && !"JPEG".equals(format)) {
                    throw unsupported();
                }
                reader.setInput(input, true, true);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw new IllegalArgumentException("IMAGE_DIMENSIONS_TOO_LARGE");
                }
                reader.read(0);
                return valueOf(format);
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("UNSUPPORTED_IMAGE", e);
        }
    }

    private static IllegalArgumentException unsupported() {
        return new IllegalArgumentException("UNSUPPORTED_IMAGE");
    }
}
