package ru.goalissimo.backend.tournaments.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

/**
 * Запись команды в PostgreSQL.
 */
@Entity
@Table(name = "teams")
@Getter
public class TeamEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "team_id")
    private Long id;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description")
    private String description;

    @Column(name = "logo_link")
    private String logoLink;

    /**
     * Создаёт пустую сущность для JPA.
     */
    protected TeamEntity() {
        // Поля заполняет JPA при чтении записи.
    }

    /**
     * Создаёт запись новой команды.
     */
    public TeamEntity(String title, String description, String logoLink) {
        this.title = title;
        this.description = description;
        this.logoLink = logoLink;
    }
}
