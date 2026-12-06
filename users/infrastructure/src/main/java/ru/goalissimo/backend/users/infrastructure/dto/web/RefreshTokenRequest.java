package ru.goalissimo.backend.users.infrastructure.dto.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;
import lombok.ToString;

/**
 * Запрос обновления или завершения текущего сеанса.
 */
@Data
public class RefreshTokenRequest {

    /**
     * Секрет обновления, выданный при входе или последнем обновлении.
     */
    @NotNull(message = "REFRESH_TOKEN_REQUIRED")
    @Pattern(regexp = "[A-Za-z0-9_-]{43}", message = "INVALID_REFRESH_TOKEN_FORMAT")
    @ToString.Exclude
    private String refreshToken;
}
