package ru.goalissimo.backend.users.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.time.Instant;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtValidationException;
import ru.goalissimo.backend.users.domain.model.UserRole;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;

class UserJwtConfigurationTest {

    private final UserJwtConfiguration config = new UserJwtConfiguration();
    private final String key = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void rejects_a_signed_token_after_its_expiration() {
        Instant issuedAt = Instant.now().minusSeconds(600);
        var claims = accessClaims(issuedAt, issuedAt.plusSeconds(60))
                .claim(JwtAccessTokenIssuer.USER_ID, 4L)
                .build();

        Throwable failure = decodeFailure(claims);

        assertThat(failure).isInstanceOf(JwtValidationException.class);
    }

    @Test
    void rejects_a_signed_access_token_without_user_id() {
        Instant now = Instant.now();
        var claims = accessClaims(now, now.plusSeconds(60)).build();

        Throwable failure = decodeFailure(claims);

        assertThat(failure).isInstanceOf(JwtValidationException.class);
    }

    private JwtClaimsSet.Builder accessClaims(Instant issuedAt, Instant expiresAt) {
        return JwtClaimsSet.builder().issuer(JwtAccessTokenIssuer.ISSUER)
                .subject("captain")
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim(JwtAccessTokenIssuer.TOKEN_USE, JwtAccessTokenIssuer.ACCESS_USE)
                .claim(JwtAccessTokenIssuer.ROLES, List.of(UserRole.ROLE_USER.name()));
    }

    private Throwable decodeFailure(JwtClaimsSet claims) {
        var signingKey = config.jwtSigningKey(key);
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        var token = config.jwtEncoder(signingKey)
                .encode(JwtEncoderParameters.from(header, claims));
        var decoder = config.jwtDecoder(signingKey);
        return catchThrowable(() -> decoder.decode(token.getTokenValue()));
    }
}
