package ru.goalissimo.backend.users.application.usecase;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.function.Function;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import ru.goalissimo.backend.users.application.dto.ImageReference;
import ru.goalissimo.backend.users.application.dto.ImageTarget;
import ru.goalissimo.backend.users.application.port.out.ImageLinks;
import ru.goalissimo.backend.users.application.port.out.ImageStore;

class ImageServiceTests {

    @Test
    @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
    void failed_upload_never_publishes_the_new_reference() throws IOException {
        ImageLinks links = mock();
        ImageStore store = mock();
        ImageTarget target = new ImageTarget(5);
        var output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB), "png", output);
        when(links.locked(any(), any())).thenAnswer(invocation -> {
            Function<ImageReference, String> action = invocation.getArgument(1);
            return action.apply(new ImageReference(target.path(), "old.png"));
        });
        doThrow(new IllegalStateException("OFFLINE")).when(store).put(any(), any(), any());
        var service = new ImageService(links, store);

        assertThatThrownBy(() -> service.replace(target, output.toByteArray())).hasMessage("OFFLINE");

        verify(links, never()).publish(any(), any());
    }
}
