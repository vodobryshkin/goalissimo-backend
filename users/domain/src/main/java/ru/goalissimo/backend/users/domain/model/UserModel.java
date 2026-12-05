package ru.goalissimo.backend.users.domain.model;

import lombok.EqualsAndHashCode;
import lombok.Getter;

/**
 * Учётная запись пользователя. Данные профиля заполняются после регистрации.
 */
@EqualsAndHashCode
public final class UserModel {

    /**
     * Максимальная длина логина учётной записи.
     */
    public static final int MAX_USERNAME_LENGTH = 255;

    /**
     * Идентификатор пользователя или null до первого сохранения.
     */
    @Getter
    private final Long id;

    /**
     * Логин.
     */
    @Getter
    private final String username;

    /**
     * Полное имя.
     */
    @Getter
    private final String fullName;

    /**
     * Пол.
     */
    @Getter
    private final Gender gender;

    /**
     * Хеш пароля.
     */
    @Getter
    private final String passwordHash;

    /**
     * Адрес электронной почты.
     */
    @Getter
    private final String email;

    /**
     * Описание профиля.
     */
    @Getter
    private final String aboutDescription;

    /**
     * Ссылка на аватар.
     */
    @Getter
    private final String avatarLink;

    /**
     * Создаёт учётную запись и проверяет её обязательные данные.
     *
     * @param id идентификатор пользователя или null до первого сохранения
     * @param username логин
     * @param fullName полное имя
     * @param gender пол
     * @param passwordHash хеш пароля
     * @param email адрес электронной почты
     * @param aboutDescription описание профиля
     * @param avatarLink ссылка на аватар
     * @throws IllegalArgumentException если логин недопустим или отсутствует хеш пароля
     */
    public UserModel(
            Long id,
            String username,
            String fullName,
            Gender gender,
            String passwordHash,
            String email,
            String aboutDescription,
            String avatarLink
    ) {
        validateUsername(username);
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new IllegalArgumentException("PASSWORD_HASH_REQUIRED");
        }
        this.id = id;
        this.username = username;
        this.fullName = fullName;
        this.gender = gender;
        this.passwordHash = passwordHash;
        this.email = email;
        this.aboutDescription = aboutDescription;
        this.avatarLink = avatarLink;
    }

    /**
     * Создаёт учётную запись до сохранения и заполнения профиля.
     *
     * @param username логин
     * @param passwordHash хеш пароля
     * @return новая учётная запись
     * @throws IllegalArgumentException если логин недопустим или отсутствует хеш пароля
     */
    public static UserModel register(String username, String passwordHash) {
        return new UserModel(null, username, null, null, passwordHash, null, null, null);
    }

    /**
     * Проверяет наличие и длину логина учётной записи.
     *
     * @param username логин
     * @throws IllegalArgumentException если логин пуст, отсутствует или превышает допустимую длину
     */
    public static void validateUsername(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("USERNAME_REQUIRED");
        }
        if (username.length() > MAX_USERNAME_LENGTH) {
            throw new IllegalArgumentException("USERNAME_TOO_LONG");
        }
    }

    /**
     * Значения пола.
     */
    public enum Gender {
        MALE,
        FEMALE
    }
}
