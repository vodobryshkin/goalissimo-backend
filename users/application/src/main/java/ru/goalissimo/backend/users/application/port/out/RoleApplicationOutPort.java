package ru.goalissimo.backend.users.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import ru.goalissimo.backend.users.application.dto.RoleApplicationResult;
import ru.goalissimo.backend.users.application.dto.RoleApplicationView;
import ru.goalissimo.backend.users.domain.model.RoleApplicationStatus;
import ru.goalissimo.backend.users.domain.model.RoleProfile;
import ru.goalissimo.backend.users.domain.model.UserRole;

/**
 * Хранит заявки и читает сведения, необходимые для их рассмотрения.
 */
public interface RoleApplicationOutPort {

    /**
     * Возвращает назначенные роли пользователя.
     *
     * @param userId идентификатор пользователя
     * @return назначенные роли, пустое множество при их отсутствии
     */
    Set<UserRole> findRoles(long userId);

    /**
     * Проверяет наличие профиля указанной роли.
     *
     * @param userId идентификатор пользователя
     * @param role запрошенная роль
     * @return признак наличия профиля
     */
    boolean hasProfile(long userId, UserRole role);

    /**
     * Сохраняет ожидающую заявку и данные профиля.
     *
     * @param applicantId идентификатор заявителя
     * @param role запрошенная роль
     * @param profile данные профиля или null для использования сохранённого профиля
     * @return сохранённая заявка
     * @throws IllegalStateException если ожидающая заявка на эту роль уже есть
     * @throws IllegalArgumentException если роль уже назначена
     */
    RoleApplicationResult create(long applicantId, UserRole role, RoleProfile profile);

    /**
     * Возвращает заявку для рассмотрения.
     *
     * @param applicationId идентификатор заявки
     * @return найденная заявка или пустой результат
     */
    Optional<RoleApplicationResult> findById(long applicationId);

    /**
     * Возвращает заявки указанного пользователя, начиная с последней.
     *
     * @param applicantId идентификатор пользователя
     * @return заявки пользователя или пустой список
     */
    List<RoleApplicationView> findByApplicant(long applicantId);

    /**
     * Возвращает ожидающие заявки в порядке подачи.
     *
     * @return ожидающие заявки или пустой список
     */
    List<RoleApplicationView> findPending();

    /**
     * Фиксирует решение, профиль и назначение роли в одной транзакции.
     * Ошибка записи приводит к откату всех изменений.
     *
     * @param application ожидающая заявка
     * @param reviewerId идентификатор организатора
     * @param status итоговый статус
     * @return заявка с зафиксированным решением
     * @throws IllegalStateException если заявка уже рассмотрена
     */
    RoleApplicationResult complete(
            RoleApplicationResult application, long reviewerId, RoleApplicationStatus status
    );
}
