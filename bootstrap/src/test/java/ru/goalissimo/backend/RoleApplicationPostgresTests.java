package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import ru.goalissimo.backend.users.application.port.in.RoleApplicationInPort;
import ru.goalissimo.backend.users.domain.model.CoachProfile;
import ru.goalissimo.backend.users.domain.model.PlayerProfile;
import ru.goalissimo.backend.users.domain.model.RefereeProfile;
import ru.goalissimo.backend.users.domain.model.RoleApplicationStatus;
import ru.goalissimo.backend.users.domain.model.UserRole;

@Testcontainers
@SpringBootTest
class RoleApplicationPostgresTests {

    private static final String ID = "id";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    private final RoleApplicationInPort applications;
    private final JdbcClient jdbc;

    @Autowired
    RoleApplicationPostgresTests(RoleApplicationInPort applications, JdbcClient jdbc) {
        this.applications = applications;
        this.jdbc = jdbc;
    }

    @Test
    @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
    void approval_adds_a_role_and_its_profile_and_keeps_previous_roles() {
        long user = user("multi-role-user");
        long organizer = organizer("coach-reviewer");
        long team = jdbc.sql("INSERT INTO teams (title) VALUES ('Tigers') RETURNING team_id")
                .query(Long.class).single();
        grant(user, UserRole.ROLE_PLAYER);
        var application = applications.submit(user, UserRole.ROLE_COACH, new CoachProfile(team, "A", null));

        var decision = applications.review(organizer, application.getId(), true);

        assertThat(decision.getStatus()).isEqualTo(RoleApplicationStatus.APPROVED);
        assertThat(roles(user)).containsExactlyInAnyOrder("ROLE_USER", "ROLE_PLAYER", "ROLE_COACH");
        assertThat(jdbc.sql("SELECT team_id FROM coach_team_requests").query(Long.class).list())
                .contains(team);
        assertThat(jdbc.sql("SELECT count(*) FROM teams_coaches").query(Long.class).single()).isZero();
    }

    @Test
    @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
    void keeps_pending_applications_separate_by_role_and_allows_resubmission_after_rejection() {
        long user = user("resubmitting-user");
        long organizer = organizer("referee-reviewer");
        var profile = new RefereeProfile("REGIONAL", null);
        var referee = applications.submit(user, UserRole.ROLE_REFEREE, profile);
        applications.submit(user, UserRole.ROLE_PLAYER, new PlayerProfile(null, null, null));

        var duplicate = catchThrowable(() -> applications.submit(user, UserRole.ROLE_REFEREE, profile));
        applications.review(organizer, referee.getId(), false);
        final var rolesAfterRejection = roles(user);
        var retry = applications.submit(user, UserRole.ROLE_REFEREE, profile);
        applications.review(organizer, retry.getId(), true);

        assertThat(duplicate).isInstanceOf(IllegalStateException.class).hasMessage("ROLE_APPLICATION_ALREADY_PENDING");
        assertThat(retry.getId()).isNotEqualTo(referee.getId());
        assertThat(rolesAfterRejection).containsExactly("ROLE_USER");
        assertThat(jdbc.sql("SELECT referee_qualification_level FROM referees WHERE user_id = :id")
                .param(ID, user).query(String.class).single()).isEqualTo("REGIONAL");
    }

    @Test
    void approval_reuses_an_existing_profile() {
        long user = user("existing-player");
        long organizer = organizer("player-reviewer");
        jdbc.sql("INSERT INTO players (user_id, height_meters) VALUES (:id, 1.85)").param(ID, user).update();
        var application = applications.submit(user, UserRole.ROLE_PLAYER, null);

        applications.review(organizer, application.getId(), true);

        assertThat(jdbc.sql("SELECT height_meters FROM players WHERE user_id = :id")
                .param(ID, user).query(BigDecimal.class).single()).isEqualByComparingTo("1.85");
    }

    @Test
    @SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
    void rolls_back_approval_when_the_requested_team_no_longer_exists() {
        long user = user("rollback-coach");
        long organizer = organizer("rollback-reviewer");
        long team = jdbc.sql("INSERT INTO teams (title) VALUES ('Temporary') RETURNING team_id")
                .query(Long.class).single();
        var application = applications.submit(user, UserRole.ROLE_COACH, new CoachProfile(team, "A", null));
        jdbc.sql("DELETE FROM teams WHERE team_id = :id").param(ID, team).update();

        var failure = catchThrowable(() -> applications.review(organizer, application.getId(), true));

        assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("TEAM_NOT_FOUND");
        assertThat(status(application.getId())).isEqualTo("PENDING");
        assertThat(roles(user)).containsExactly("ROLE_USER");
        assertThat(jdbc.sql("SELECT count(*) FROM coaches WHERE user_id = :id")
                .param(ID, user).query(Long.class).single()).isZero();
    }

    @Test
    void only_one_concurrent_review_can_complete_an_application() throws Exception {
        try (var executor = Executors.newFixedThreadPool(2)) {
            long user = user("concurrent-player");
            long organizer = organizer("concurrent-reviewer");
            var application = applications.submit(user, UserRole.ROLE_PLAYER, new PlayerProfile(null, null, null));
            var start = new CyclicBarrier(2);
            Callable<String> review = () -> {
                start.await(10, TimeUnit.SECONDS);
                return review(organizer, application.getId());
            };

            var first = executor.submit(review);
            var second = executor.submit(review);

            assertThat(new String[] {first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)})
                    .containsExactlyInAnyOrder("APPROVED", "ROLE_APPLICATION_ALREADY_REVIEWED");
        }
    }

    private String review(long organizer, long application) {
        try {
            return applications.review(organizer, application, true).getStatus().name();
        } catch (IllegalStateException exception) {
            return exception.getMessage();
        }
    }

    private long user(String username) {
        long id = jdbc.sql("INSERT INTO users (username, password_hash) "
                        + "VALUES (:username, 'test') RETURNING user_id")
                .param("username", username).query(Long.class).single();
        grant(id, UserRole.ROLE_USER);
        return id;
    }

    private long organizer(String username) {
        long id = user(username);
        grant(id, UserRole.ROLE_ORGANIZER);
        return id;
    }

    private void grant(long user, UserRole role) {
        jdbc.sql("INSERT INTO authorities (user_id, authority_title) VALUES (:id, :role)")
                .param(ID, user).param("role", role.name()).update();
    }

    private List<String> roles(long user) {
        return jdbc.sql("SELECT authority_title FROM authorities WHERE user_id = :id")
                .param(ID, user).query(String.class).list();
    }

    private String status(long id) {
        return jdbc.sql("SELECT status FROM role_applications WHERE application_id = :id")
                .param(ID, id).query(String.class).single();
    }
}
