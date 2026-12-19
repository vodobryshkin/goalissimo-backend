package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;
import ru.goalissimo.backend.users.application.port.out.ImageStore;
import ru.goalissimo.backend.users.domain.model.UserRole;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@SuppressWarnings("PMD.UnitTestContainsTooManyAsserts")
class ImageStorageTests extends ImageHttpFixture {

    private static final String ACCESS = UUID.randomUUID().toString();
    private static final String SECRET = UUID.randomUUID().toString();
    private static final String PNG = "png";
    private static final String JPEG = "jpeg";
    private static final String BUCKET = "test-images";
    private static final String AVATAR = "/api/v1/auth/me/avatar";

    @Autowired
    ImageStorageTests(@LocalServerPort int port, JdbcClient jdbc, JwtAccessTokenIssuer issuer) {
        super(port, jdbc, issuer);
    }

    @Container
    @ServiceConnection
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Container
    static final GenericContainer<?> weed = new GenericContainer<>("chrislusf/seaweedfs:4.58")
            .withCopyFileToContainer(MountableFile.forHostPath("../ops/images/start.sh"), "/opt/start-images.sh")
            .withCreateContainerCmdModifier(cmd -> cmd.withEntrypoint("/bin/sh", "/opt/start-images.sh"))
            .withEnv("AWS_ACCESS_KEY_ID", ACCESS)
            .withEnv("AWS_SECRET_ACCESS_KEY", SECRET)
            .withEnv("S3_BUCKET", BUCKET)
            .withExposedPorts(8333)
            .waitingFor(Wait.forHttp("/").forStatusCode(403));

    @DynamicPropertySource
    static void storageProperties(DynamicPropertyRegistry properties) {
        properties.add("goalissimo.images.endpoint", () -> "http://" + weed.getHost() + ":" + weed.getMappedPort(8333));
        properties.add("goalissimo.images.bucket", () -> BUCKET);
        properties.add("goalissimo.images.access-key", () -> ACCESS);
        properties.add("goalissimo.images.secret-key", () -> SECRET);
    }

    @Test
    void stores_and_reads_object_by_key(@Autowired ImageStore store) {
        byte[] image = {1, 2, 3};
        String key = "avatars/1/test.png";

        store.put(key, image, "image/png");

        assertThat(store.read(key)).containsExactly(image);
    }

    @Test
    void keeps_credentials_out_of_storage_logs() {
        String logs = weed.getLogs();

        assertThat(logs.contains(ACCESS) || logs.contains(SECRET)).isFalse();
    }

    @Test
    void replaces_only_own_avatar_and_keeps_it_after_invalid_uploads() throws IOException {
        // Arrange
        String owner = bearer(user(), UserRole.ROLE_USER);
        String other = bearer(user(), UserRole.ROLE_USER);
        byte[] first = image(PNG);
        byte[] second = image(JPEG);

        // Act
        assertThat(read(AVATAR, owner).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        var uploaded = put(AVATAR, owner, first);

        // Assert
        assertThat(uploaded.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(uploaded.getHeaders().getLocation()).hasToString(AVATAR);
        assertThat(read(AVATAR, owner).getBody()).containsExactly(first);
        assertThat(read(AVATAR, other).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(put(AVATAR, owner, second).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(put(AVATAR, owner, new byte[0]).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(put(AVATAR, owner, new byte[] {1, 2}).getStatusCode()).isEqualTo(HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertThat(put(AVATAR, owner, new byte[1_048_577]).getStatusCode()).isEqualTo(HttpStatus.CONTENT_TOO_LARGE);
        var current = read(AVATAR, owner);
        assertThat(current.getHeaders().getContentType()).isEqualTo(MediaType.IMAGE_JPEG);
        assertThat(current.getBody()).containsExactly(second);
    }

    @Test
    void returns_existing_avatar_link_only_to_authenticated_owner() {
        long id = user();
        String link = "https://example.org/portraits/keeper.png";
        jdbc.sql("UPDATE users SET avatar_link = ? WHERE user_id = ?").param(link).param(id).update();

        var legacy = read(AVATAR, bearer(id, UserRole.ROLE_USER));

        assertThat(legacy.getStatusCode()).isEqualTo(HttpStatus.TEMPORARY_REDIRECT);
        assertThat(legacy.getHeaders().getLocation()).hasToString(link);
        assertThat(read(AVATAR, "").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(read(AVATAR, bearer(id, UserRole.ROLE_COACH)).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void only_confirmed_coach_can_read_and_replace_logo() throws IOException {
        // Arrange
        long team = jdbc.sql("INSERT INTO teams(title, logo_link) VALUES ('Club', 'https://example.org/logo') RETURNING team_id")
                .query(Long.class).single();
        long id = user();
        long coach = coach(id);
        long pendingId = user();
        jdbc.sql("INSERT INTO coach_team_requests(coach_id, team_id) VALUES (?, ?)").param(coach(pendingId)).param(team).update();
        jdbc.sql("INSERT INTO teams_coaches(coach_id, team_id) VALUES (?, ?)").param(coach).param(team).update();
        String path = "/api/v1/teams/" + team + "/logo";
        String token = bearer(id, UserRole.ROLE_COACH);
        String pending = bearer(pendingId, UserRole.ROLE_COACH);
        byte[] first = image(PNG);
        byte[] second = image(JPEG);

        // Act
        var legacy = read(path, token);
        var uploaded = put(path, token, first);

        // Assert
        assertThat(legacy.getStatusCode()).isEqualTo(HttpStatus.TEMPORARY_REDIRECT);
        assertThat(uploaded.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(uploaded.getHeaders().getLocation()).hasToString(path);
        assertThat(read(path, token).getBody()).containsExactly(first);
        assertThat(put(path, token, second).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(read(path, pending).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(put(path, pending, first).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(read(path, bearer(user(), UserRole.ROLE_COACH)).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(put(path, bearer(id, UserRole.ROLE_USER), first).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(put(path, token, new byte[0]).getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(read(path, token).getBody()).containsExactly(second);
    }

    @Test
    void unavailable_storage_preserves_published_avatar() throws IOException {
        String token = bearer(user(), UserRole.ROLE_USER);
        byte[] published = image(PNG);
        assertThat(put(AVATAR, token, published).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        weed.getDockerClient().pauseContainerCmd(weed.getContainerId()).exec();
        try {
            var failed = put(AVATAR, token, image(JPEG));

            assertThat(failed.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
            assertThat(new String(failed.getBody(), StandardCharsets.UTF_8))
                    .contains("IMAGE_STORAGE_UNAVAILABLE");
        } finally {
            weed.getDockerClient().unpauseContainerCmd(weed.getContainerId()).exec();
        }
        assertThat(read(AVATAR, token).getBody()).containsExactly(published);
    }

    @Test
    void concurrent_replacements_keep_published_object_readable() throws Exception {
        String token = bearer(user(), UserRole.ROLE_USER);
        byte[] png = image(PNG);
        byte[] jpeg = image(JPEG);

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = executor.submit(() -> put(AVATAR, token, png));
            var second = executor.submit(() -> put(AVATAR, token, jpeg));

            assertThat(first.get().getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(second.get().getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
            var saved = read(AVATAR, token);
            boolean savedPng = MediaType.IMAGE_PNG.equals(saved.getHeaders().getContentType());
            assertThat(saved.getBody()).containsExactly(savedPng ? png : jpeg);
        }
    }

    private long coach(long id) {
        return jdbc.sql("INSERT INTO coaches(user_id, coach_qualification_level) VALUES (?, 'UEFA_C') RETURNING coach_id")
                .param(id).query(Long.class).single();
    }

    @Test
    void database_rejection_preserves_previous_avatar() throws IOException {
        long id = user();
        String owner = bearer(id, UserRole.ROLE_USER);
        byte[] first = image(PNG);
        put(AVATAR, owner, first);
        jdbc.sql("ALTER TABLE users ADD CONSTRAINT reject_new_avatar CHECK (user_id <> " + id + ") NOT VALID").update();
        try {
            var failed = put(AVATAR, owner, image(JPEG));

            assertThat(failed.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
            assertThat(read(AVATAR, owner).getBody()).containsExactly(first);
        } finally {
            jdbc.sql("ALTER TABLE users DROP CONSTRAINT reject_new_avatar").update();
        }
    }
}
