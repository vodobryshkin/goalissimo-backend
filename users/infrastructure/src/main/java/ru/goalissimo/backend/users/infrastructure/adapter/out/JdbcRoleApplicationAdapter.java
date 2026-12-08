package ru.goalissimo.backend.users.infrastructure.adapter.out;

import static java.util.stream.Collectors.toUnmodifiableSet;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.users.application.dto.RoleApplicationResult;
import ru.goalissimo.backend.users.application.dto.RoleApplicationView;
import ru.goalissimo.backend.users.application.port.out.RoleApplicationOutPort;
import ru.goalissimo.backend.users.domain.model.CoachProfile;
import ru.goalissimo.backend.users.domain.model.RoleApplicationStatus;
import ru.goalissimo.backend.users.domain.model.RoleProfile;
import ru.goalissimo.backend.users.domain.model.UserRole;

/**
 * Хранит заявки на роли и применяет решения через Spring JDBC.
 */
@Component
public class JdbcRoleApplicationAdapter implements RoleApplicationOutPort {

    private static final String APPLICANT = "applicant";
    private static final String ID = "id";
    private static final String ROLE = "role";
    private static final String STATUS = "status";
    private static final String APPLICANT_ID = "applicant_id";
    private static final String APPLICATION_ID = "application_id";
    private static final String SELECT_APPLICATION_VIEW =
            """
            SELECT application_id, applicant_id, role, status, reuse_profile,
                   height_meters, weight_kilograms, handedness,
                   qualification_level, active_since, team_id
            FROM role_applications
            """;
    private static final String INSERT_APPLICATION =
            """
            INSERT INTO role_applications (
                applicant_id, role, reuse_profile, height_meters, weight_kilograms,
                handedness, qualification_level, active_since, team_id
            ) VALUES (
                :applicant, :role, :reuse, :height, :weight, :handedness,
                :qualification, :since, :team
            )
            ON CONFLICT (applicant_id, role) WHERE status = 'PENDING' DO NOTHING
            RETURNING application_id, applicant_id, role, status
            """;
    private static final String COMPLETE_APPLICATION =
            """
            UPDATE role_applications
            SET status = :status, reviewer_id = :reviewer, reviewed_at = now()
            WHERE application_id = :id AND status = 'PENDING'
            RETURNING reuse_profile
            """;
    private static final String GRANT_ROLE =
            """
            INSERT INTO authorities (user_id, authority_title) VALUES (:applicant, :role)
            ON CONFLICT (user_id, authority_title) DO NOTHING
            """;

    private final JdbcClient jdbc;
    private final JdbcRoleApplicationProfiles profiles;

    /**
     * Создаёт адаптер заявок.
     *
     * @param jdbc клиент Spring JDBC
     */
    public JdbcRoleApplicationAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
        this.profiles = new JdbcRoleApplicationProfiles(jdbc);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Set<UserRole> findRoles(long userId) {
        return jdbc.sql("SELECT authority_title FROM authorities WHERE user_id = :applicant")
                .param(APPLICANT, userId)
                .query(String.class).list().stream()
                .map(UserRole::valueOf).collect(toUnmodifiableSet());
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean hasProfile(long userId, UserRole role) {
        return profiles.exists(userId, role);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public RoleApplicationResult create(long applicantId, UserRole role, RoleProfile profile) {
        lockApplicant(applicantId);
        if (findRoles(applicantId).contains(role)) {
            throw new IllegalArgumentException("ROLE_ALREADY_GRANTED");
        }
        if (profile instanceof CoachProfile coach) {
            profiles.lockTeam(coach.getTeamId());
        }
        return jdbc.sql(INSERT_APPLICATION)
                .paramSource(JdbcRoleApplicationProfiles.parameters(profile)
                        .addValue(APPLICANT, applicantId)
                        .addValue(ROLE, role.name())
                        .addValue("reuse", profile == null))
                .query((row, rowNumber) -> readApplication(row))
                .optional()
                .orElseThrow(() -> new IllegalStateException("ROLE_APPLICATION_ALREADY_PENDING"));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public Optional<RoleApplicationResult> findById(long applicationId) {
        return jdbc.sql("SELECT application_id, applicant_id, role, status "
                        + "FROM role_applications WHERE application_id = :id")
                .param(ID, applicationId)
                .query((row, rowNumber) -> readApplication(row))
                .optional();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<RoleApplicationView> findByApplicant(long applicantId) {
        return jdbc.sql(SELECT_APPLICATION_VIEW
                        + "WHERE applicant_id = :applicant ORDER BY application_id DESC")
                .param(APPLICANT, applicantId)
                .query((row, rowNumber) -> readView(row)).list();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public List<RoleApplicationView> findPending() {
        return jdbc.sql(SELECT_APPLICATION_VIEW
                        + "WHERE status = 'PENDING' ORDER BY application_id")
                .query((row, rowNumber) -> readView(row)).list();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public RoleApplicationResult complete(
            RoleApplicationResult application, long reviewerId, RoleApplicationStatus status
    ) {
        long applicantId = application.getApplicantId();
        lockApplicant(applicantId);
        boolean reuseProfile = jdbc.sql(COMPLETE_APPLICATION)
                .param(STATUS, status.name())
                .param("reviewer", reviewerId)
                .param(ID, application.getId())
                .query(Boolean.class)
                .optional()
                .orElseThrow(() -> new IllegalStateException("ROLE_APPLICATION_ALREADY_REVIEWED"));

        if (status == RoleApplicationStatus.APPROVED) {
            var role = application.getRole();
            jdbc.sql(GRANT_ROLE).param(APPLICANT, applicantId).param(ROLE, role.name()).update();
            profiles.apply(application.getId(), applicantId, role, reuseProfile);
        }
        return new RoleApplicationResult(
                application.getId(), applicantId, application.getRole(), status);
    }

    private void lockApplicant(long applicantId) {
        // Подача и одобрение одной учётной записи не должны обходить проверку назначенной роли.
        jdbc.sql("SELECT user_id FROM users WHERE user_id = :applicant FOR NO KEY UPDATE")
                .param(APPLICANT, applicantId)
                .query(Long.class).optional()
                .orElseThrow(() -> new IllegalArgumentException(
                        "ROLE_APPLICATION_APPLICANT_NOT_FOUND"));
    }

    private static RoleApplicationView readView(ResultSet row) throws SQLException {
        var application = readApplication(row);
        var profile = row.getBoolean("reuse_profile")
                ? null : JdbcRoleApplicationProfiles.read(row, application.getRole());
        return new RoleApplicationView(application, profile);
    }

    private static RoleApplicationResult readApplication(ResultSet row) throws SQLException {
        return new RoleApplicationResult(
                row.getLong(APPLICATION_ID), row.getLong(APPLICANT_ID),
                UserRole.valueOf(row.getString(ROLE)),
                RoleApplicationStatus.valueOf(row.getString(STATUS))
        );
    }
}
