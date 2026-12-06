package ru.goalissimo.backend.users.application.port.in;

import ru.goalissimo.backend.users.application.dto.RoleApplicationResult;
import ru.goalissimo.backend.users.domain.model.RoleProfile;
import ru.goalissimo.backend.users.domain.model.UserRole;

/**
 * Принимает заявки на дополнительные роли и решения по заявкам.
 */
public interface RoleApplicationInPort {

    /**
     * Сохраняет заявку на дополнительную роль.
     *
     * @param applicantId идентификатор заявителя
     * @param role запрошенная роль
     * @param profile данные профиля или null для использования существующего профиля
     * @return заявка со статусом ожидания
     * @throws IllegalArgumentException если роль или данные профиля недопустимы
     * @throws IllegalStateException если заявка на ту же роль ожидает рассмотрения
     */
    RoleApplicationResult submit(long applicantId, UserRole role, RoleProfile profile);

    /**
     * Рассматривает заявку по решению действующего организатора.
     *
     * @param reviewerId идентификатор организатора
     * @param applicationId идентификатор заявки
     * @param approved признак одобрения
     * @return заявка с итоговым статусом
     * @throws IllegalArgumentException если заявка не найдена или организатор является заявителем
     * @throws IllegalStateException если решение уже принято или у проверяющего нет прав
     */
    RoleApplicationResult review(long reviewerId, long applicationId, boolean approved);
}
