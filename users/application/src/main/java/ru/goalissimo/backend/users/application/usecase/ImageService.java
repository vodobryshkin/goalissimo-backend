package ru.goalissimo.backend.users.application.usecase;

import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import ru.goalissimo.backend.users.application.dto.ImageResult;
import ru.goalissimo.backend.users.application.dto.ImageTarget;
import ru.goalissimo.backend.users.application.port.in.ImageOperations;
import ru.goalissimo.backend.users.application.port.out.ImageLinks;
import ru.goalissimo.backend.users.application.port.out.ImageStore;
import ru.goalissimo.backend.users.domain.model.ImageFormat;

/**
 * Управляет версиями изображений и доступом к их содержимому.
 */
@RequiredArgsConstructor
public class ImageService implements ImageOperations {

    private final ImageLinks links;
    private final ImageStore store;

    /**
     * {@inheritDoc}
     */
    @Override
    public ImageResult read(ImageTarget target) {
        return links.locked(target, current -> {
            String link = current.getLink();
            if (link == null || link.isBlank()) {
                throw new NoSuchElementException("IMAGE_NOT_FOUND");
            }
            if (!target.path().equals(link)) {
                return new ImageResult(null, null, link);
            }
            String key = current.getKey();
            if (key == null) {
                throw new NoSuchElementException("IMAGE_NOT_FOUND");
            }
            String type = key.endsWith(".png") ? "image/png" : "image/jpeg";
            return new ImageResult(store.read(key), type, null);
        });
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void replace(ImageTarget target, byte[] bytes) {
        String previous = links.locked(target, current -> {
            String format = ImageFormat.detect(bytes).name().toLowerCase(Locale.ROOT);
            String key = target.prefix() + UUID.randomUUID() + "." + format;
            store.put(key, bytes, "image/" + format);
            links.publish(target, key);
            return current.getKey();
        });
        // Транзакция завершена. Старый ключ уникален и больше не может стать текущим.
        if (previous != null) {
            store.discard(previous);
        }
    }
}
