package ru.goalissimo.backend.users.domain.model;

import java.util.EnumSet;
import java.util.Set;
import lombok.Getter;

/**
 * Хранит запрошенную роль и состояние её рассмотрения.
 */
public final class RoleApplication {

    private static final Set<UserRole> REQUESTABLE_ROLES = EnumSet.of(
            UserRole.ROLE_PLAYER, UserRole.ROLE_COACH, UserRole.ROLE_REFEREE
    );

    private final long applicantId;

    @Getter
    private final UserRole role;

    @Getter
    private RoleApplicationStatus status;

    private RoleApplication(long applicantId, UserRole role, RoleApplicationStatus status) {
        this.applicantId = applicantId;
        this.role = role;
        this.status = status;
    }

    /**
     * Создаёт заявку на роль, которой ещё нет у пользователя.
     *
     * @param applicantId идентификатор заявителя
     * @param role запрошенная роль
     * @param assignedRoles уже назначенные роли пользователя
     * @return заявка, ожидающая решения
     * @throws IllegalArgumentException если роль недоступна для заявки или уже назначена
     */
    public static RoleApplication submit(
            long applicantId, UserRole role, Set<UserRole> assignedRoles
    ) {
        if (!REQUESTABLE_ROLES.contains(role)) {
            throw new IllegalArgumentException("ROLE_NOT_REQUESTABLE");
        }
        if (assignedRoles.contains(role)) {
            throw new IllegalArgumentException("ROLE_ALREADY_GRANTED");
        }
        return new RoleApplication(applicantId, role, RoleApplicationStatus.PENDING);
    }

    /**
     * Восстанавливает сохранённое состояние заявки для рассмотрения.
     *
     * @param applicantId идентификатор заявителя
     * @param role запрошенная роль
     * @param status сохранённое состояние
     * @return заявка в сохранённом состоянии
     */
    public static RoleApplication restore(
            long applicantId, UserRole role, RoleApplicationStatus status
    ) {
        return new RoleApplication(applicantId, role, status);
    }

    /**
     * Фиксирует окончательное решение по ожидающей заявке.
     *
     * @param reviewerId идентификатор организатора, принимающего решение
     * @param approved признак одобрения заявки
     * @throws IllegalArgumentException если решение пытается принять сам заявитель
     * @throws IllegalStateException если решение уже принято
     */
    public void review(long reviewerId, boolean approved) {
        if (reviewerId == applicantId) {
            throw new IllegalArgumentException("SELF_REVIEW_FORBIDDEN");
        }
        if (status != RoleApplicationStatus.PENDING) {
            throw new IllegalStateException("ROLE_APPLICATION_ALREADY_REVIEWED");
        }
        status = approved ? RoleApplicationStatus.APPROVED : RoleApplicationStatus.REJECTED;
    }
}
