package ru.goalissimo.backend.users.infrastructure.adapter.out;

import java.util.UUID;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import ru.goalissimo.backend.users.application.port.out.PasswordHasherOutPort;
import ru.goalissimo.backend.users.application.port.out.PasswordVerifierOutPort;

/**
 * Вычисляет и проверяет хеши паролей Argon2id.
 */
public class Argon2idPasswordHasher implements PasswordHasherOutPort, PasswordVerifierOutPort {

    private static final int SALT_LENGTH_BYTES = 16;
    private static final int HASH_LENGTH_BYTES = 32;
    private static final int PARALLELISM = 1;
    private static final int MEMORY_KIB = 19 * 1024;
    private static final int ITERATIONS = 2;

    private final Argon2PasswordEncoder encoder = new Argon2PasswordEncoder(
            SALT_LENGTH_BYTES,
            HASH_LENGTH_BYTES,
            PARALLELISM,
            MEMORY_KIB,
            ITERATIONS
    );
    private final String dummyHash = encoder.encode(UUID.randomUUID().toString());

    /**
     * {@inheritDoc}
     */
    @Override
    public String hash(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public boolean matches(String rawPassword, String storedHash) {
        return encoder.matches(rawPassword, storedHash == null ? dummyHash : storedHash);
    }
}
