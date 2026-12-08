package ru.goalissimo.backend.users.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import ru.goalissimo.backend.users.application.dto.RoleApplicationResult;
import ru.goalissimo.backend.users.application.dto.RoleApplicationView;
import ru.goalissimo.backend.users.application.port.out.RoleApplicationOutPort;
import ru.goalissimo.backend.users.domain.model.PlayerProfile;
import ru.goalissimo.backend.users.domain.model.RoleApplicationStatus;
import ru.goalissimo.backend.users.domain.model.UserRole;

class RoleApplicationUseCaseTest {

    private static final long APPLICANT = 1L;
    private static final long REVIEWER = 2L;
    private static final long APPLICATION = 3L;
    private static final UserRole ROLE = UserRole.ROLE_PLAYER;
    private static final RoleApplicationResult PENDING =
            new RoleApplicationResult(APPLICATION, APPLICANT, ROLE, RoleApplicationStatus.PENDING);

    private final RoleApplicationOutPort store = mock(RoleApplicationOutPort.class);
    private final RoleApplicationUseCase useCase = new RoleApplicationUseCase(store);

    @Test
    void saves_a_pending_application_for_an_additional_role() {
        var profile = new PlayerProfile(null, null, null);
        when(store.findRoles(APPLICANT)).thenReturn(Set.of(UserRole.ROLE_USER, UserRole.ROLE_COACH));
        when(store.create(APPLICANT, ROLE, profile)).thenReturn(PENDING);

        var result = useCase.submit(APPLICANT, ROLE, profile);

        assertThat(result).isEqualTo(PENDING);
    }

    @Test
    void rejects_a_profile_for_a_different_role() {
        var profile = new PlayerProfile(null, null, null);
        when(store.findRoles(APPLICANT)).thenReturn(Set.of(UserRole.ROLE_USER));

        assertThatThrownBy(() -> useCase.submit(APPLICANT, UserRole.ROLE_REFEREE, profile))
                .hasMessage("ROLE_PROFILE_MISMATCH");
    }

    @Test
    void requires_an_existing_profile_when_none_is_submitted() {
        when(store.findRoles(APPLICANT)).thenReturn(Set.of(UserRole.ROLE_USER));
        when(store.hasProfile(APPLICANT, ROLE)).thenReturn(false);

        assertThatThrownBy(() -> useCase.submit(APPLICANT, ROLE, null))
                .hasMessage("ROLE_PROFILE_REQUIRED");
    }

    @Test
    void denies_review_without_an_assigned_organizer_role() {
        when(store.findRoles(REVIEWER)).thenReturn(Set.of(UserRole.ROLE_USER));

        assertThatThrownBy(() -> useCase.review(REVIEWER, APPLICATION, true))
                .hasMessage("ROLE_APPLICATION_REVIEW_FORBIDDEN");
    }

    @Test
    void saves_the_organizers_decision() {
        var approved = new RoleApplicationResult(APPLICATION, APPLICANT, ROLE, RoleApplicationStatus.APPROVED);
        when(store.findRoles(REVIEWER)).thenReturn(Set.of(UserRole.ROLE_ORGANIZER));
        when(store.findById(APPLICATION)).thenReturn(Optional.of(PENDING));
        when(store.complete(PENDING, REVIEWER, RoleApplicationStatus.APPROVED)).thenReturn(approved);

        var result = useCase.review(REVIEWER, APPLICATION, true);

        assertThat(result).isEqualTo(approved);
    }

    @Test
    void lists_only_the_requested_users_applications() {
        var own = List.of(new RoleApplicationView(PENDING, null));
        when(store.findByApplicant(APPLICANT)).thenReturn(own);

        var result = useCase.mine(APPLICANT);

        assertThat(result).isEqualTo(own);
    }

    @Test
    void denies_access_to_the_pending_queue_without_organizer_authority() {
        when(store.findRoles(REVIEWER)).thenReturn(Set.of(UserRole.ROLE_USER));

        assertThatThrownBy(() -> useCase.pending(REVIEWER)).hasMessage("ROLE_APPLICATION_REVIEW_FORBIDDEN");
    }
}
