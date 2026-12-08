package ru.goalissimo.backend.users.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import ru.goalissimo.backend.users.infrastructure.adapter.in.UserRestController;

/**
 * Настраивает доступ к регистрации пользователя.
 */
@Configuration(proxyBeanMethods = false)
public class UserRegistrationSecurityConfiguration {

    /**
     * Разрешает отправлять форму регистрации без учётной записи.
     *
     * @param http конфигурация защиты HTTP-запросов
     * @return фильтры с исключением для публичного POST регистрации
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) {
        var registration = PathPatternRequestMatcher.withDefaults()
                .matcher(HttpMethod.POST, UserRestController.REGISTER_PATH);
        return http
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(registration).permitAll()
                        .anyRequest().authenticated())
                .csrf(csrf -> csrf.ignoringRequestMatchers(registration))
                .formLogin(Customizer.withDefaults())
                .httpBasic(Customizer.withDefaults())
                .build();
    }
}
