package ru.goalissimo.backend.tournaments.domain.model;

import lombok.Getter;
import ru.goalissimo.backend.tournaments.domain.exception.InvalidStadiumException;

/**
 * Проверенные реквизиты стадиона.
 */
@Getter
public final class StadiumDetails {

    private static final int MAX_TEXT_LENGTH = 255;

    private final String title;
    private final String city;
    private final String address;
    private final Integer capacity;

    /**
     * Создаёт реквизиты стадиона с обязательным названием и адресом.
     *
     * @param title название
     * @param city город
     * @param address адрес в указанном городе
     * @param capacity вместимость или null, если она не указана
     * @throws InvalidStadiumException если текст некорректен или вместимость отрицательна
     */
    public StadiumDetails(String title, String city, String address, Integer capacity) {
        this.title = normalized(title, "INVALID_STADIUM_TITLE");
        this.city = normalized(city, "INVALID_STADIUM_CITY");
        this.address = normalized(address, "INVALID_STADIUM_ADDRESS");
        if (capacity != null && capacity < 0) {
            throw new InvalidStadiumException("INVALID_STADIUM_CAPACITY");
        }
        this.capacity = capacity;
    }

    private static String normalized(String value, String error) {
        if (value == null) {
            throw new InvalidStadiumException(error);
        }
        String stripped = value.strip();
        if (stripped.isEmpty() || stripped.length() > MAX_TEXT_LENGTH) {
            throw new InvalidStadiumException(error);
        }
        return stripped;
    }
}
