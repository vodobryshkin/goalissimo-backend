package ru.goalissimo.backend.tournaments.infrastructure.config;

import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ru.goalissimo.backend.tournaments.application.dto.TournamentApplicationResult;
import ru.goalissimo.backend.tournaments.application.exception.TournamentApplicationForbiddenException;
import ru.goalissimo.backend.tournaments.application.exception.TournamentNotFoundException;
import ru.goalissimo.backend.tournaments.application.port.in.SubmitTournamentApplicationInPort;

/**
 * Выполняет проверки права подачи и запись заявки в одной транзакции.
 */
public class TransactionalTournamentApplication implements SubmitTournamentApplicationInPort {

    private final SubmitTournamentApplicationInPort delegate;

    /**
     * Создаёт транзакционную обёртку сценария подачи заявки.
     *
     * @param delegate прикладной сценарий подачи заявки
     */
    public TransactionalTournamentApplication(SubmitTournamentApplicationInPort delegate) {
        this.delegate = delegate;
    }

    /**
     * Сохраняет заявку, удерживая проверенные записи до завершения транзакции.
     * При ошибке изменения откатываются. READ COMMITTED позволяет прочитать заявку конкурента.
     *
     * @param userId идентификатор авторизованного пользователя
     * @param tournamentId идентификатор турнира
     * @param teamId идентификатор команды
     * @return зарегистрированная заявка, включая ранее сохранённую для той же пары
     * @throws TournamentNotFoundException если турнир отсутствует
     * @throws TournamentApplicationForbiddenException если связь тренера с командой не подтверждена
     */
    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TournamentApplicationResult submit(long userId, long tournamentId, long teamId) {
        return delegate.submit(userId, tournamentId, teamId);
    }
}
