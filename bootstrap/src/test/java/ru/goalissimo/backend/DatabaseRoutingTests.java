package ru.goalissimo.backend;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Testcontainers
@SpringBootTest(properties = "goalissimo.database.mode=replicated")
class DatabaseRoutingTests {

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine")
            .withUrlParam("ApplicationName", "writer");

    @DynamicPropertySource
    static void connections(DynamicPropertyRegistry properties) {
        properties.add("spring.datasource.url", postgres::getJdbcUrl);
        properties.add("spring.datasource.username", postgres::getUsername);
        properties.add("spring.datasource.password", postgres::getPassword);
        properties.add("goalissimo.database.read-url", () -> postgres.getJdbcUrl().replace("=writer", "=reader"));
    }

    @Test
    void routes_an_independent_read_but_keeps_nested_reads_on_the_writer(
            @Autowired PlatformTransactionManager manager, @Autowired JdbcClient jdbc
    ) {
        var command = new TransactionTemplate(manager);
        var query = new TransactionTemplate(manager);
        query.setReadOnly(true);
        var node = jdbc.sql("SHOW application_name").query(String.class);

        String independent = query.execute(status -> node.single());
        String nested = command.execute(status -> query.execute(joined -> node.single()));

        assertThat(List.of(independent, nested)).containsExactly("reader", "writer");
    }
}
