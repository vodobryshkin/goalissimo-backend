package ru.goalissimo.backend.users.application.usecase;

import java.util.List;
import ru.goalissimo.backend.users.application.dto.RoleApplicationResult;
import ru.goalissimo.backend.users.application.dto.RoleApplicationView;
import ru.goalissimo.backend.users.application.port.in.RoleApplicationInPort;
import ru.goalissimo.backend.users.application.port.out.RoleApplicationOutPort;
import ru.goalissimo.backend.users.domain.model.RoleApplication;
import ru.goalissimo.backend.users.domain.model.RoleProfile;
import ru.goalissimo.backend.users.domain.model.UserRole;

/**
 * Обрабатывает подачу заявок и решения действующих организаторов.
 */
public class RoleApplicationUseCase implements RoleApplicationInPort {

    private final RoleApplicationOutPort store;

    /**
     * Создаёт сценарий работы с заявками.
     *
     * @param store хранилище заявок, профилей и назначений
     */
    public RoleApplicationUseCase(RoleApplicationOutPort store) {
        this.store = store;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleApplicationResult submit(long applicantId, UserRole role, RoleProfile profile) {
        var application = RoleApplication.submit(applicantId, role, store.findRoles(applicantId));
        if (profile != null && profile.role() != application.getRole()) {
            throw new IllegalArgumentException("ROLE_PROFILE_MISMATCH");
        }
        if (profile == null && !store.hasProfile(applicantId, role)) {
            throw new IllegalArgumentException("ROLE_PROFILE_REQUIRED");
        }
        return store.create(applicantId, application.getRole(), profile);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<RoleApplicationView> mine(long applicantId) {
        return store.findByApplicant(applicantId);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<RoleApplicationView> pending(long reviewerId) {
        requireOrganizer(reviewerId);
        return store.findPending();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public RoleApplicationResult review(long reviewerId, long applicationId, boolean approved) {
        requireOrganizer(reviewerId);
        var saved = store.findById(applicationId)
                .orElseThrow(() -> new IllegalArgumentException("ROLE_APPLICATION_NOT_FOUND"));
        var application = RoleApplication.restore(
                saved.getApplicantId(), saved.getRole(), saved.getStatus());
        application.review(reviewerId, approved);
        return store.complete(saved, reviewerId, application.getStatus());
    }

    private void requireOrganizer(long reviewerId) {
        if (!store.findRoles(reviewerId).contains(UserRole.ROLE_ORGANIZER)) {
            throw new IllegalStateException("ROLE_APPLICATION_REVIEW_FORBIDDEN");
        }
    }
}
