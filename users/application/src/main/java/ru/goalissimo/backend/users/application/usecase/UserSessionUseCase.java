package ru.goalissimo.backend.users.application.usecase;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import ru.goalissimo.backend.users.application.dto.UserLoginResult;
import ru.goalissimo.backend.users.application.dto.UserSessionResult;
import ru.goalissimo.backend.users.application.exception.InvalidRefreshToken;
import ru.goalissimo.backend.users.application.port.in.UserSessionInPort;
import ru.goalissimo.backend.users.application.port.out.LoadSessionUserOutPort;
import ru.goalissimo.backend.users.application.port.out.UserSessionOutPort;

/**
 * Выпускает, обновляет и отзывает секреты сеансов пользователя.
 */
public class UserSessionUseCase implements UserSessionInPort {

    private static final int TOKEN_BYTES = 32;
    private static final Duration SESSION_TTL = Duration.ofDays(7);

    private final UserSessionOutPort sessions;
    private final LoadSessionUserOutPort users;
    private final SecureRandom random = new SecureRandom();

    /**
     * Создаёт сценарий управления сеансами.
     *
     * @param sessions хранилище сеансов
     * @param users источник актуальных ролей
     */
    public UserSessionUseCase(UserSessionOutPort sessions, LoadSessionUserOutPort users) {
        this.sessions = sessions;
        this.users = users;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserSessionResult open(UserLoginResult user) {
        String token = generateToken();
        sessions.create(user.getId(), hash(token), Instant.now().plus(SESSION_TTL));
        return new UserSessionResult(user, token);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public UserSessionResult refresh(String refreshToken) {
        String nextToken = generateToken();
        var user = sessions.rotate(hash(refreshToken), hash(nextToken), Instant.now())
                .flatMap(users::findById)
                .orElseThrow(InvalidRefreshToken::new);
        return new UserSessionResult(user, nextToken);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void logout(String refreshToken) {
        if (!sessions.revoke(hash(refreshToken), Instant.now())) {
            throw new InvalidRefreshToken();
        }
    }

    private String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.US_ASCII));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("REFRESH_TOKEN_HASH_UNAVAILABLE", exception);
        }
    }
}
