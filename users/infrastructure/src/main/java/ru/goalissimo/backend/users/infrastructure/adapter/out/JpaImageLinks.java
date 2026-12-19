package ru.goalissimo.backend.users.infrastructure.adapter.out;

import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import ru.goalissimo.backend.users.application.dto.ImageReference;
import ru.goalissimo.backend.users.application.dto.ImageTarget;
import ru.goalissimo.backend.users.application.port.out.ImageLinks;
import ru.goalissimo.backend.users.application.port.out.ImageStore;
import ru.goalissimo.backend.users.infrastructure.persistence.repository.ImageLinkRepository;

@Component
@RequiredArgsConstructor
class JpaImageLinks implements ImageLinks {

    private final ImageLinkRepository repository;
    private final ImageStore store;

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public <T> T locked(ImageTarget target, Function<ImageReference, T> action) {
        // Читатель держит ту же блокировку до получения байтов из S3.
        var reference = repository.lockAvatar(target.getUserId()).orElseThrow();
        return action.apply(reference);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void publish(ImageTarget target, String key) {
        // При неизвестном результате COMMIT объект может уже быть опубликован.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    store.discard(key);
                }
            }
        });
        repository.updateAvatar(target.getUserId(), target.path(), key);
    }
}
