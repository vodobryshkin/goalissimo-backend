package ru.goalissimo.backend.users.infrastructure.persistence.mapper;

import java.util.Locale;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;
import ru.goalissimo.backend.users.domain.model.UserModel;
import ru.goalissimo.backend.users.domain.model.UserModel.Gender;
import ru.goalissimo.backend.users.infrastructure.persistence.entity.UserEntity;

/**
 * Преобразует учётные записи между доменной моделью и хранилищем.
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public interface UserPersistenceMapper {

    /**
     * Создаёт JPA-сущность по доменной учётной записи.
     *
     * @param user доменная учётная запись
     * @return JPA-сущность или null, если модель отсутствует
     */
    UserEntity toEntity(UserModel user);

    /**
     * Создаёт доменную учётную запись по JPA-сущности.
     *
     * @param entity JPA-сущность
     * @return доменная учётная запись или null, если сущность отсутствует
     */
    UserModel toModel(UserEntity entity);

    /**
     * Возвращает значение поля пола в базе данных.
     *
     * @param gender пол пользователя
     * @return название значения в нижнем регистре или null, если пол не указан
     */
    default String toDatabaseGender(Gender gender) {
        return gender == null ? null : gender.name().toLowerCase(Locale.ROOT);
    }

    /**
     * Возвращает доменное значение пола из базы данных.
     *
     * @param gender значение поля в базе данных
     * @return доменное значение пола или null, если поле пусто
     * @throws IllegalArgumentException если значение отсутствует в перечислении
     */
    default Gender toModelGender(String gender) {
        return gender == null ? null : Gender.valueOf(gender.toUpperCase(Locale.ROOT));
    }
}
