package ru.goalissimo.backend.users.infrastructure.adapter.out;

import static java.util.stream.Collectors.toUnmodifiableSet;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.users.application.dto.RoleApplicationResult;
import ru.goalissimo.backend.users.application.dto.RoleApplicationView;
import ru.goalissimo.backend.users.application.port.out.RoleApplicationOutPort;
import ru.goalissimo.backend.users.domain.model.CoachProfile;
import ru.goalissimo.backend.users.domain.model.RoleApplicationStatus;
import ru.goalissimo.backend.users.domain.model.RoleProfile;
import ru.goalissimo.backend.users.domain.model.UserRole;
import ru.goalissimo.backend.users.infrastructure.persistence.entity.RoleApplicationEntity;
import ru.goalissimo.backend.users.infrastructure.persistence.mapper.RoleApplicationMapper;
import ru.goalissimo.backend.users.infrastructure.persistence.repository.RoleApplicationRepository;
import ru.goalissimo.backend.users.infrastructure.persistence.repository.UserRepository;

/**
 * Хранит заявки на роли и применяет решения через Spring Data JPA.
 */
@Component
public class JpaRoleApplicationAdapter implements RoleApplicationOutPort {

    private final RoleApplicationRepository applications;
    private final UserRepository users;

    /**
     * Создаёт адаптер.
     */
    public JpaRoleApplicationAdapter(RoleApplicationRepository applications, UserRepository users) {
        this.applications = applications;
        this.users = users;
    }

    @Override
    public Set<UserRole> findRoles(long userId) {
        return users.findRoleTitles(userId).stream()
                .map(UserRole::valueOf).collect(toUnmodifiableSet());
    }

    @Override
    public boolean hasProfile(long userId, UserRole role) {
        return switch (role) {
            case ROLE_PLAYER -> applications.hasPlayer(userId);
            case ROLE_COACH -> applications.hasCoach(userId);
            case ROLE_REFEREE -> applications.hasReferee(userId);
            default -> throw new IllegalArgumentException("ROLE_NOT_REQUESTABLE");
        };
    }

    /**
     * Блокирует учётную запись перед подачей заявки. Конфликт отменяет запись.
     *
     * @param profile данные профиля или null для использования существующего
     */
    @Override
    @Transactional
    public RoleApplicationResult create(long applicantId, UserRole role, RoleProfile profile) {
        lockApplicant(applicantId);
        if (findRoles(applicantId).contains(role)) {
            throw new IllegalArgumentException("ROLE_ALREADY_GRANTED");
        }
        if (profile instanceof CoachProfile coach) {
            lockTeam(coach.getTeamId());
        }
        var pending = RoleApplicationEntity.pending(applicantId, role, profile);
        try {
            return RoleApplicationMapper.result(applications.saveAndFlush(pending));
        } catch (DataIntegrityViolationException exception) {
            if (exception.getCause() instanceof ConstraintViolationException violation
                    && "role_applications_pending_idx".equals(violation.getConstraintName())) {
                throw new IllegalStateException("ROLE_APPLICATION_ALREADY_PENDING", exception);
            }
            throw exception;
        }
    }

    @Override
    public Optional<RoleApplicationResult> findById(long applicationId) {
        return applications.findById(applicationId).map(RoleApplicationMapper::result);
    }

    @Override
    public List<RoleApplicationView> findByApplicant(long applicantId) {
        return applications.findByApplicantIdOrderByIdDesc(applicantId).stream()
                .map(RoleApplicationMapper::view).toList();
    }

    @Override
    public List<RoleApplicationView> findPending() {
        return applications.findByStatusOrderById(RoleApplicationStatus.PENDING).stream()
                .map(RoleApplicationMapper::view).toList();
    }

    /**
     * Сохраняет решение, профиль и роль в одной транзакции. При ошибке откатывает все
     * изменения.
     */
    @Override
    @Transactional
    public RoleApplicationResult complete(
            RoleApplicationResult application, long reviewerId, RoleApplicationStatus status
    ) {
        long applicantId = application.getApplicantId();
        lockApplicant(applicantId);
        if (applications.reviewPending(application.getId(), status.name(), reviewerId) == 0) {
            throw new IllegalStateException("ROLE_APPLICATION_ALREADY_REVIEWED");
        }
        if (status == RoleApplicationStatus.APPROVED) {
            users.grantRole(applicantId, application.getRole().name());
            applyProfile(applications.findById(application.getId()).orElseThrow());
        }
        return new RoleApplicationResult(
                application.getId(), applicantId, application.getRole(), status);
    }

    private void lockApplicant(long applicantId) {
        users.lockApplicant(applicantId).orElseThrow(() ->
                new IllegalArgumentException("ROLE_APPLICATION_APPLICANT_NOT_FOUND"));
    }

    private void lockTeam(long teamId) {
        applications.lockRequestedTeam(teamId)
                .orElseThrow(() -> new IllegalArgumentException("TEAM_NOT_FOUND"));
    }

    private void applyProfile(RoleApplicationEntity application) {
        var role = application.getRole();
        if (application.isReuseProfile()) {
            if (!hasProfile(application.getApplicantId(), role)) {
                throw new IllegalArgumentException("ROLE_PROFILE_REQUIRED");
            }
            return;
        }
        long id = application.getId();
        switch (role) {
            case ROLE_PLAYER -> applications.savePlayer(id);
            case ROLE_REFEREE -> applications.saveReferee(id);
            case ROLE_COACH -> {
                lockTeam(application.getTeamId());
                applications.saveCoach(id);
            }
            default -> throw new IllegalArgumentException("ROLE_NOT_REQUESTABLE");
        }
    }
}
