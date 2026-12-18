package ru.goalissimo.backend.matches.infrastructure.adapter.in;

import java.util.List;
import java.util.Optional;
import org.springframework.security.oauth2.jwt.Jwt;
import ru.goalissimo.backend.matches.application.dto.MatchEditor;
import ru.goalissimo.backend.users.infrastructure.adapter.out.JwtAccessTokenIssuer;

final class JwtMatchEditor {

    private JwtMatchEditor() {
    }

    static MatchEditor from(Jwt jwt) {
        var roles = Optional.ofNullable(jwt.getClaimAsStringList(JwtAccessTokenIssuer.ROLES))
                .orElseGet(List::of);
        Number userId = jwt.getClaim(JwtAccessTokenIssuer.USER_ID);
        return new MatchEditor(
                userId.longValue(),
                roles.contains("ROLE_ORGANIZER"), roles.contains("ROLE_REFEREE"));
    }
}
