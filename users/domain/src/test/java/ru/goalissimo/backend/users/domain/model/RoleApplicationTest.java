package ru.goalissimo.backend.users.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class RoleApplicationTest {

    private static final long APPLICANT = 10L;
    private static final long ORGANIZER = 20L;

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"ROLE_PLAYER", "ROLE_COACH", "ROLE_REFEREE"})
    void submits_an_additional_role_for_review(UserRole role) {
        var existingRoles = Set.of(UserRole.ROLE_USER);

        var application = RoleApplication.submit(APPLICANT, role, existingRoles);

        assertThat(application).extracting(RoleApplication::getRole, RoleApplication::getStatus)
                .containsExactly(role, RoleApplicationStatus.PENDING);
    }

    @ParameterizedTest
    @EnumSource(value = UserRole.class, names = {"ROLE_USER", "ROLE_ORGANIZER"})
    void rejects_a_role_unavailable_for_public_application(UserRole role) {
        Set<UserRole> existingRoles = Set.of();

        assertThatThrownBy(() -> RoleApplication.submit(APPLICANT, role, existingRoles))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("ROLE_NOT_REQUESTABLE");
    }

    @Test
    void rejects_an_application_for_an_already_granted_role() {
        var existingRoles = Set.of(UserRole.ROLE_USER, UserRole.ROLE_COACH);

        assertThatThrownBy(() -> RoleApplication.submit(APPLICANT, UserRole.ROLE_COACH, existingRoles))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("ROLE_ALREADY_GRANTED");
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void records_the_organizers_decision(boolean approved) {
        var application = pendingApplication();
        var expectedStatus = approved ? RoleApplicationStatus.APPROVED : RoleApplicationStatus.REJECTED;

        application.review(ORGANIZER, approved);

        assertThat(application.getStatus()).isEqualTo(expectedStatus);
    }

    @Test
    void rejects_self_review() {
        var application = pendingApplication();

        assertThatThrownBy(() -> application.review(APPLICANT, true))
                .isInstanceOf(IllegalArgumentException.class).hasMessage("SELF_REVIEW_FORBIDDEN");
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void rejects_review_after_any_final_decision(boolean approved) {
        var application = pendingApplication();
        application.review(ORGANIZER, approved);

        assertThatThrownBy(() -> application.review(ORGANIZER, !approved))
                .isInstanceOf(IllegalStateException.class).hasMessage("ROLE_APPLICATION_ALREADY_REVIEWED");
    }

    private RoleApplication pendingApplication() {
        return RoleApplication.submit(APPLICANT, UserRole.ROLE_COACH, Set.of(UserRole.ROLE_PLAYER));
    }
}
