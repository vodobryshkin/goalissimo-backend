package ru.goalissimo.backend;

import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;

/**
 * Выбирает узел PostgreSQL при первом SQL-запросе транзакции.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "goalissimo.database.mode", havingValue = "replicated")
class ReplicatedDatabaseConfiguration {

    @Bean
    HikariDataSource writer(DataSourceProperties properties) {
        return properties.initializeDataSourceBuilder().type(HikariDataSource.class).build();
    }

    @Bean
    HikariDataSource reader(DataSourceProperties properties,
            @Value("${goalissimo.database.read-url}") String url) {
        var pool = properties.initializeDataSourceBuilder().type(HikariDataSource.class)
                .url(url).build();
        pool.setReadOnly(true);
        return pool;
    }

    @Bean
    @Primary
    DataSource dataSource(@Qualifier("writer") DataSource writer,
            @Qualifier("reader") DataSource reader) {
        // Liquibase и команды получают writer. Вложенный SELECT наследует соединение команды.
        var routing = new LazyConnectionDataSourceProxy(writer);
        routing.setReadOnlyDataSource(reader);
        return routing;
    }
}
