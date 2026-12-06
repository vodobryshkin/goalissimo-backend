package ru.goalissimo.backend.users.infrastructure.config;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Objects;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;

/**
 * Настраивает подпись и проверку JWT для доступа к API.
 */
@Configuration(proxyBeanMethods = false)
public class UserJwtConfiguration {

    private static final int MINIMUM_KEY_BYTES = 32;

    /**
     * Создаёт ключ подписи из настройки окружения.
     *
     * @param secret ключ HS256, закодированный в Base64
     * @return ключ подписи и проверки JWT
     * @throws IllegalArgumentException если ключ некорректен или короче 256 бит
     */
    @Bean
    public SecretKey jwtSigningKey(@Value("${goalissimo.security.jwt.secret}") String secret) {
        byte[] key = Base64.getDecoder().decode(secret);
        if (key.length < MINIMUM_KEY_BYTES) {
            throw new IllegalArgumentException("INVALID_JWT_SIGNING_KEY");
        }
        return new SecretKeySpec(key, "HmacSHA256");
    }

    /**
     * Создаёт компонент подписи JWT.
     *
     * @param jwtSigningKey ключ HS256
     * @return компонент выпуска подписанных токенов
     */
    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSigningKey) {
        return NimbusJwtEncoder.withSecretKey(jwtSigningKey).algorithm(MacAlgorithm.HS256).build();
    }

    /**
     * Создаёт компонент проверки подписи, источника, срока и назначения JWT.
     *
     * @param jwtSigningKey ключ HS256
     * @return компонент проверки токенов доступа
     */
    @Bean
    public JwtDecoder jwtDecoder(SecretKey jwtSigningKey) {
        var decoder = NimbusJwtDecoder.withSecretKey(jwtSigningKey)
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtIssuerValidator(JwtAccessTokenIssuer.ISSUER),
                new JwtTimestampValidator(Duration.ZERO),
                new JwtClaimValidator<Instant>(JwtClaimNames.EXP, Objects::nonNull),
                new JwtClaimValidator<String>(
                        JwtClaimNames.SUB, subject -> subject != null && !subject.isBlank()
                ),
                new JwtClaimValidator<Number>(
                        JwtAccessTokenIssuer.USER_ID, id -> id != null && id.longValue() > 0
                ),
                new JwtClaimValidator<String>(
                        JwtAccessTokenIssuer.TOKEN_USE, JwtAccessTokenIssuer.ACCESS_USE::equals
                )
        ));
        return decoder;
    }
}
