package ru.goalissimo.backend.users.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import ru.goalissimo.backend.users.domain.model.UserRole;
import ru.goalissimo.backend.users.infrastructure.adapter.in.RoleApplicationController;
import ru.goalissimo.backend.users.infrastructure.adapter.in.UserLoginController;
import ru.goalissimo.backend.users.infrastructure.adapter.in.UserRestController;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;

/**
 * Настраивает аутентификацию по JWT и доступ к операциям пользователей.
 */
@Configuration(proxyBeanMethods = false)
public class UserSecurityConfiguration {

    /**
     * Создаёт фильтры проверки Bearer-токена без HTTP-сессии.
     *
     * @param http конфигурация защиты HTTP-запросов
     * @return фильтры JWT и правила доступа к операциям
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) {
        var roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName(JwtAccessTokenIssuer.ROLES);
        roles.setAuthorityPrefix("");
        var authentication = new JwtAuthenticationConverter();
        authentication.setJwtGrantedAuthoritiesConverter(roles);

        return http
                .csrf(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(errors ->
                        errors.authenticationEntryPoint(new BearerTokenAuthenticationEntryPoint()))
                .authorizeHttpRequests(access -> access
                        .requestMatchers(HttpMethod.POST,
                                UserRestController.REGISTER_PATH, UserLoginController.LOGIN_PATH,
                                UserLoginController.REFRESH_PATH, UserLoginController.LOGOUT_PATH)
                        .permitAll()
                        .requestMatchers(HttpMethod.GET, UserLoginController.ME_PATH)
                        .hasAuthority(UserRole.ROLE_USER.name())
                        .requestMatchers(HttpMethod.GET, RoleApplicationController.PENDING_PATH)
                        .hasAuthority(UserRole.ROLE_ORGANIZER.name())
                        .requestMatchers(HttpMethod.POST, RoleApplicationController.DECISION_PATH)
                        .hasAuthority(UserRole.ROLE_ORGANIZER.name())
                        .anyRequest().authenticated())
                .oauth2ResourceServer(resource -> resource
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(authentication)))
                .build();
    }
}
