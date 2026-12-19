package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;
import ru.goalissimo.backend.users.application.port.out.ImageStore;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class ImageStorageTests {

    private static final String ACCESS = UUID.randomUUID().toString();
    private static final String SECRET = UUID.randomUUID().toString();
    private static final String BUCKET = "test-images";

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
        assertThat(weed.getLogs()).doesNotContain(ACCESS, SECRET);
    }
}
