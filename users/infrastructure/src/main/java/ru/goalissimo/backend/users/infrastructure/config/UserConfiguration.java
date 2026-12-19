package ru.goalissimo.backend.users.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import ru.goalissimo.backend.users.application.port.in.ListPlayersInPort;
import ru.goalissimo.backend.users.application.port.in.RoleApplicationInPort;
import ru.goalissimo.backend.users.application.port.in.UserLoginInPort;
import ru.goalissimo.backend.users.application.port.in.UserRegisterInPort;
import ru.goalissimo.backend.users.application.port.in.UserSessionInPort;
import ru.goalissimo.backend.users.application.port.out.FindPlayersOutPort;
import ru.goalissimo.backend.users.application.port.out.LoadLoginAccountOutPort;
import ru.goalissimo.backend.users.application.port.out.LoadSessionUserOutPort;
import ru.goalissimo.backend.users.application.port.out.PasswordHasherOutPort;
import ru.goalissimo.backend.users.application.port.out.PasswordVerifierOutPort;
import ru.goalissimo.backend.users.application.port.out.RoleApplicationOutPort;
import ru.goalissimo.backend.users.application.port.out.UserRegisterOutPort;
import ru.goalissimo.backend.users.application.port.out.UserSessionOutPort;
import ru.goalissimo.backend.users.application.usecase.ListPlayersUseCase;
import ru.goalissimo.backend.users.application.usecase.RoleApplicationUseCase;
import ru.goalissimo.backend.users.application.usecase.UserLoginUseCase;
import ru.goalissimo.backend.users.application.usecase.UserRegisterUseCase;
import ru.goalissimo.backend.users.application.usecase.UserSessionUseCase;
import ru.goalissimo.backend.users.infrastructure.adapter.out.Argon2idPasswordHasher;

/**
 * Связывает сценарии регистрации и входа с инфраструктурными адаптерами.
 */
@Configuration(proxyBeanMethods = false)
public class UserConfiguration {

    /**
     * Создаёт входной порт просмотра каталога игроков.
     *
     * @param players источник данных каталога
     * @return сценарий просмотра каталога
     */
    @Bean
    public ListPlayersInPort listPlayers(FindPlayersOutPort players) {
        return new ListPlayersUseCase(players);
    }

    /**
     * Создаёт входной порт регистрации.
     *
     * @param users поиск и сохранение учётных записей
     * @param passwordHasher вычисление хеша пароля
     * @return сценарий регистрации
     */
    @Bean
    public UserRegisterInPort userRegisterInPort(
            UserRegisterOutPort users,
            PasswordHasherOutPort passwordHasher
    ) {
        return new UserRegisterUseCase(users, passwordHasher);
    }

    /**
     * Создаёт общий адаптер хеширования и проверки паролей.
     *
     * @return адаптер Argon2id для регистрации и входа
     */
    @Bean
    public Argon2idPasswordHasher passwordHasher() {
        return new Argon2idPasswordHasher();
    }

    /**
     * Создаёт входной порт проверки учётных данных.
     *
     * @param accounts чтение учётной записи и ролей
     * @param passwordVerifier проверка пароля по хешу
     * @return сценарий входа
     */
    @Bean
    public UserLoginInPort userLoginInPort(
            LoadLoginAccountOutPort accounts,
            PasswordVerifierOutPort passwordVerifier
    ) {
        return new UserLoginUseCase(accounts, passwordVerifier);
    }

    /**
     * Создаёт входной порт обновления и завершения сеансов.
     *
     * @param sessions хранилище сеансов
     * @param users источник актуальных ролей
     * @return сценарий управления сеансами
     */
    @Bean
    public UserSessionInPort userSessionInPort(
            UserSessionOutPort sessions, LoadSessionUserOutPort users
    ) {
        return new UserSessionUseCase(sessions, users);
    }

    /**
     * Создаёт входной порт подачи и рассмотрения заявок на роли.
     *
     * @param store хранилище заявок, профилей и назначений
     * @return сценарий работы с заявками
     */
    @Bean
    public RoleApplicationInPort roleApplicationInPort(RoleApplicationOutPort store) {
        return new RoleApplicationUseCase(store);
    }
}
