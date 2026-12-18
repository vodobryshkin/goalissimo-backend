package ru.goalissimo.backend.users.infrastructure.config;

import java.util.List;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.users.application.dto.RoleApplicationResult;
import ru.goalissimo.backend.users.application.dto.RoleApplicationView;
import ru.goalissimo.backend.users.application.port.out.RoleApplicationOutPort;
import ru.goalissimo.backend.users.application.usecase.RoleApplicationUseCase;
import ru.goalissimo.backend.users.domain.model.RoleProfile;
import ru.goalissimo.backend.users.domain.model.UserRole;

class TransactionalRoleApplications extends RoleApplicationUseCase {

    TransactionalRoleApplications(RoleApplicationOutPort store) {
        super(store);
    }

    @Override
    @Transactional
    public RoleApplicationResult submit(long applicantId, UserRole role, RoleProfile profile) {
        return super.submit(applicantId, role, profile);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoleApplicationView> mine(long applicantId) {
        return super.mine(applicantId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoleApplicationView> pending(long reviewerId) {
        return super.pending(reviewerId);
    }

    @Override
    @Transactional
    public RoleApplicationResult review(long reviewerId, long applicationId, boolean approved) {
        return super.review(reviewerId, applicationId, approved);
    }
}
