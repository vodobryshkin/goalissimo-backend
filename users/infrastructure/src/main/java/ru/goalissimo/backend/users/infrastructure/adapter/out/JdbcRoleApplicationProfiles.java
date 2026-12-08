package ru.goalissimo.backend.users.infrastructure.adapter.out;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import ru.goalissimo.backend.users.domain.model.CoachProfile;
import ru.goalissimo.backend.users.domain.model.PlayerProfile;
import ru.goalissimo.backend.users.domain.model.RefereeProfile;
import ru.goalissimo.backend.users.domain.model.RoleProfile;
import ru.goalissimo.backend.users.domain.model.UserRole;

final class JdbcRoleApplicationProfiles {

    private static final String ID = "id";
    private static final String HEIGHT = "height";
    private static final String WEIGHT = "weight";
    private static final String HANDEDNESS = "handedness";
    private static final String QUALIFICATION = "qualification";
    private static final String SINCE = "since";
    private static final String TEAM = "team";

    private static final String SAVE_PLAYER =
            """
            INSERT INTO players (user_id, height_meters, weight_kilograms, handedness)
            SELECT applicant_id, height_meters, weight_kilograms, handedness
            FROM role_applications WHERE application_id = :id
            ON CONFLICT (user_id) DO UPDATE SET height_meters = EXCLUDED.height_meters,
                weight_kilograms = EXCLUDED.weight_kilograms, handedness = EXCLUDED.handedness
            """;
    private static final String SAVE_REFEREE =
            """
            INSERT INTO referees (user_id, referee_qualification_level, referee_since)
            SELECT applicant_id, qualification_level, active_since
            FROM role_applications WHERE application_id = :id
            ON CONFLICT (user_id) DO UPDATE SET
                referee_qualification_level = EXCLUDED.referee_qualification_level,
                referee_since = EXCLUDED.referee_since
            """;
    private static final String SAVE_COACH =
            """
            WITH saved_coach AS (
                INSERT INTO coaches (user_id, coach_qualification_level, coaches_since)
                SELECT applicant_id, qualification_level, active_since
                FROM role_applications WHERE application_id = :id
                ON CONFLICT (user_id) DO UPDATE SET
                    coach_qualification_level = EXCLUDED.coach_qualification_level,
                    coaches_since = EXCLUDED.coaches_since
                RETURNING coach_id
            )
            INSERT INTO coach_team_requests (coach_id, team_id)
            SELECT coach_id, team_id FROM saved_coach
            CROSS JOIN role_applications WHERE application_id = :id
            ON CONFLICT (coach_id) DO UPDATE SET team_id = EXCLUDED.team_id
            """;

    private final JdbcClient jdbc;

    JdbcRoleApplicationProfiles(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    boolean exists(long userId, UserRole role) {
        String sql = switch (role) {
            case ROLE_PLAYER -> "SELECT 1 FROM players WHERE user_id = :user";
            case ROLE_COACH -> "SELECT 1 FROM coaches WHERE user_id = :user";
            case ROLE_REFEREE -> "SELECT 1 FROM referees WHERE user_id = :user";
            default -> throw new IllegalArgumentException("ROLE_NOT_REQUESTABLE");
        };
        return jdbc.sql(sql).param("user", userId).query(Integer.class).optional().isPresent();
    }

    void apply(long applicationId, long userId, UserRole role, boolean reuseProfile) {
        if (reuseProfile) {
            if (!exists(userId, role)) {
                throw new IllegalArgumentException("ROLE_PROFILE_REQUIRED");
            }
            return;
        }
        String sql = switch (role) {
            case ROLE_PLAYER -> SAVE_PLAYER;
            case ROLE_REFEREE -> SAVE_REFEREE;
            case ROLE_COACH -> SAVE_COACH;
            default -> throw new IllegalArgumentException("ROLE_NOT_REQUESTABLE");
        };
        if (role == UserRole.ROLE_COACH) {
            long teamId = jdbc.sql(
                    "SELECT team_id FROM role_applications WHERE application_id = :id")
                    .param(ID, applicationId).query(Long.class).single();
            lockTeam(teamId);
        }
        jdbc.sql(sql).param(ID, applicationId).update();
    }

    void lockTeam(long teamId) {
        jdbc.sql("SELECT team_id FROM teams WHERE team_id = :team FOR KEY SHARE")
                .param(TEAM, teamId).query(Long.class).optional()
                .orElseThrow(() -> new IllegalArgumentException("TEAM_NOT_FOUND"));
    }

    static RoleProfile read(ResultSet row, UserRole role) throws SQLException {
        return switch (role) {
            case ROLE_PLAYER -> readPlayer(row);
            case ROLE_COACH -> new CoachProfile(
                    row.getLong("team_id"), row.getString("qualification_level"),
                    row.getObject("active_since", LocalDate.class));
            case ROLE_REFEREE -> new RefereeProfile(
                    row.getString("qualification_level"),
                    row.getObject("active_since", LocalDate.class));
            default -> throw new IllegalArgumentException("ROLE_NOT_REQUESTABLE");
        };
    }

    private static PlayerProfile readPlayer(ResultSet row) throws SQLException {
        String handedness = row.getString(HANDEDNESS);
        return new PlayerProfile(
                row.getBigDecimal("height_meters"), row.getBigDecimal("weight_kilograms"),
                handedness == null ? null : PlayerProfile.Handedness.valueOf(handedness));
    }

    static MapSqlParameterSource parameters(RoleProfile profile) {
        var values = new MapSqlParameterSource()
                .addValue(HEIGHT, null).addValue(WEIGHT, null).addValue(HANDEDNESS, null)
                .addValue(QUALIFICATION, null).addValue(SINCE, null).addValue(TEAM, null);

        switch (profile) {
            case PlayerProfile player -> {
                values.addValue(HEIGHT, player.getHeightMeters());
                values.addValue(WEIGHT, player.getWeightKilograms());
                var handedness = player.getHandedness();
                values.addValue(HANDEDNESS, handedness == null ? null : handedness.name());
            }
            case CoachProfile coach -> {
                values.addValue(QUALIFICATION, coach.getQualificationLevel());
                values.addValue(SINCE, coach.getCoachesSince());
                values.addValue(TEAM, coach.getTeamId());
            }
            case RefereeProfile referee -> {
                values.addValue(QUALIFICATION, referee.getQualificationLevel());
                values.addValue(SINCE, referee.getRefereeSince());
            }
            case null -> {
                // Пустой набор полей означает использование сохранённого профиля.
            }
        }
        return values;
    }
}
