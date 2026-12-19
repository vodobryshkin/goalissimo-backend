package ru.goalissimo.backend.users.domain.model;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class ImageFormatTests {

    @Test
    void rejects_large_dimensions_before_decoding() throws IOException {
        var bytes = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(2049, 2048, BufferedImage.TYPE_BYTE_BINARY), "png", bytes);

        assertThatThrownBy(() -> ImageFormat.detect(bytes.toByteArray()))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("IMAGE_DIMENSIONS_TOO_LARGE");
    }
}
