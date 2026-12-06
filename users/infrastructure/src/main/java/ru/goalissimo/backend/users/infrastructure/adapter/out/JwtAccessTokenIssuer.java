package ru.goalissimo.backend.users.infrastructure.adapter.out;

import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;

/**
 * Выпускает JWT с идентификатором, логином и назначенными ролями пользователя.
 */
@Component
public class JwtAccessTokenIssuer {

    /**
     * Издатель токенов доступа.
     */
    public static final String ISSUER = "goalissimo";

    /**
     * Поле JWT с идентификатором пользователя.
     */
    public static final String USER_ID = "user_id";

    /**
     * Поле JWT с назначенными ролями.
     */
    public static final String ROLES = "roles";

    /**
     * Поле JWT с назначением токена.
     */
    public static final String TOKEN_USE = "token_use";

    /**
     * Назначение токена доступа к API.
     */
    public static final String ACCESS_USE = "access";

    private final JwtEncoder encoder;
    private final long ttlSeconds;

    /**
     * Создаёт компонент выпуска токенов доступа.
     *
     * @param encoder компонент подписи JWT
     * @param ttlSeconds время действия токена в секундах, по умолчанию 300 секунд
     * @throws IllegalArgumentException если срок действия неположительный
     */
    public JwtAccessTokenIssuer(
            JwtEncoder encoder,
            @Value("${goalissimo.security.jwt.access-token-ttl-seconds:300}") long ttlSeconds
    ) {
        if (ttlSeconds <= 0) {
            throw new IllegalArgumentException("INVALID_ACCESS_TOKEN_TTL");
        }
        this.encoder = encoder;
        this.ttlSeconds = ttlSeconds;
    }

    /**
     * Выпускает токен для пользователя с подтверждёнными учётными данными.
     *
     * @param user результат проверки логина и пароля
     * @return подписанный JWT
     */
    public String issue(UserLoginResult user) {
        Instant now = Instant.now();
        var claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(user.getUsername())
                .id(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(ttlSeconds))
                .claim(USER_ID, user.getId())
                .claim(ROLES, user.getRoles().stream().map(Enum::name).sorted().toList())
                .claim(TOKEN_USE, ACCESS_USE)
                .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
