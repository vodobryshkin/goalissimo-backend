# Запуск Goalissimo с PostgreSQL

| Где запускается приложение | Базы данных | Режим и инструкция |
|---|---|---|
| Ноутбук | Одна локальная PostgreSQL | `single`, запуск ниже |
| Helios | Существующая БД по выданным реквизитам | [`single` на Helios](HELIOS.md#одна-база-на-helios) |
| Ноутбук | Три контейнера на ноутбуке | `replicated`, раздел «Потоковая репликация» ниже |
| Helios | Основной PostgreSQL на Helios, реплики на двух VPS | [`replicated` на трёх серверах](HELIOS.md#helios-и-два-vps) |

Для всех четырёх вариантов один JAR на Java 21. Docker Compose нужен для
создания локальных контейнеров. Ниже команды для ноутбука из корня репозитория
в Bash. Для проверки API нужны curl, jq и openssl. Сохраните пароли для
повторного запуска с теми же томами.

```bash
export DB_PASSWORD=$(openssl rand -hex 24)
export GOALISSIMO_JWT_SECRET=$(openssl rand -base64 32)
./gradlew :bootstrap:bootJar
jar=(bootstrap/build/libs/bootstrap-*-SNAPSHOT.jar)
```

## Одна база (single)

```bash
docker compose up -d --wait single
java -jar "${jar[0]}"
```

В другом терминале выполните проверку API. Имя пользователя генерируется для
каждого запуска. Функции сохраняют токен и ID заявки в текущей оболочке.

```bash
source ops/postgres/demo.sh
create_application && read_application
```

Для проверки сохранности остановите приложение, выполните
`docker compose down && docker compose up -d --wait single`, запустите JAR
и повторите `read_application` в том же терминале до истечения JWT (5 минут).
Именованный том `single-data` сохраняется при остановке и пересоздании контейнера.

Для внешней базы задайте `DB_WRITE_URL=jdbc:postgresql://host:port/database`,
`DB_USER` и `DB_PASSWORD` и запустите тот же JAR. Приложение самостоятельно
открывает соединение, Liquibase применяет миграции при старте. Для локальной
базы по умолчанию используются порт 5432 и имя базы и пользователя `goalissimo`.
Их меняют `DB_PORT`, `DB_NAME` и `DB_USER`.

## Потоковая репликация

В той же оболочке, где заданы пароли, выполните:

```bash
export REPLICATION_PASSWORD=$(openssl rand -hex 24)
source ops/postgres/cluster.sh
cluster up -d --wait
wait_replicas helios $'vps1|streaming|async\nvps2|streaming|sync'
```

У кластера отдельный Compose-проект и три собственных тома. Данные из
`single` сюда не копируются. Команда `cluster down` сохраняет тома.
Повторите запуск и проверку выше, используя прежние пароли.
Порты хоста задают `HELIOS_PORT`, `VPS1_PORT`, `VPS2_PORT` (5433–5435).
Подсети мостов можно изменить через `SINGLE_SUBNET` и `CLUSTER_SUBNET`.

На пустом томе реплика получает физическую копию через `pg_basebackup -R`.
После перезапуска PostgreSQL продолжает recovery из сохранённого каталога.
В репликации участвует отдельная роль `goalissimo_repl`. При
`synchronous_commit=on` COMMIT ждёт сброса WAL на диск именно на vps2.
Проверка ожидания (выполните до переключения):

```bash
cluster stop vps2
sql helios -c 'BEGIN; CREATE TABLE goalissimo_sync_probe(i int); DROP TABLE goalissimo_sync_probe; COMMIT' &
probe=$!
sql helios -c "SELECT pid, wait_event FROM pg_stat_activity WHERE wait_event='SyncRep'"
cluster up -d --wait vps2
wait "$probe"
```

Повторите SELECT до появления строки. Ожидающая команда завершается после
возвращения vps2. Во время ожидания клиентский тайм-аут оставляет исход
команды неопределённым для клиента.

## Приложение в режиме replicated

```bash
export DB_MODE=replicated
export DB_WRITE_URL="jdbc:postgresql://localhost:${HELIOS_PORT:-5433}/${DB_NAME:-goalissimo}"
export DB_READ_URL="jdbc:postgresql://localhost:${VPS1_PORT:-5434}/${DB_NAME:-goalissimo}"
java -jar "${jar[0]}" &
app_pid=$!
```

После сообщения `Started GoalissimoApplication` выполните в этой же оболочке:

```bash
source ops/postgres/demo.sh
prove_routes helios
```

На изолированном стенде функция сравнивает локальные счётчики
`pg_stat_statements` до и после POST заявки и GET списка собственных заявок.
При успехе на основном узле прибавляется один INSERT, а на vps1 — один
или несколько SELECT. GET ждёт конкретный ID до 20 секунд. Физическое
воспроизведение WAL само по себе эти счётчики SQL на реплике не увеличивает.
`DB_MODE=single` (по умолчанию) направляет оба сценария на `DB_WRITE_URL`.

## Отказ helios и ручное переключение

В той же оболочке выполните блоки по порядку. Сохраните ID сразу после
подтверждения POST. До остановки helios читать эту заявку на резерве не требуется.

```bash
create_application && saved_id=$application_id && cluster stop helios
promote_vps2
sql vps2 -c "SELECT pg_is_in_recovery(), current_setting('synchronous_standby_names')"
sql vps2 -c "SELECT application_id FROM role_applications WHERE application_id=$saved_id"
```

Продолжайте, если первая строка содержит `f|`, а вторая — сохранённый ID.
Перед `pg_promote` функция записывает в том helios метку `follow-vps2`
и проверяет успешную остановку сервиса. При повторном старте entrypoint
выбирает отдельный каталог `from-vps2`. Старый каталог сохраняется.
Для нового каталога требуется завершённый base backup и `standby.signal`.

```bash
repoint_vps1 && wait_replicas vps2 'vps1|streaming|async'
sql vps1 -c 'SELECT sender_host, status FROM pg_stat_wal_receiver'
kill "$app_pid"
wait "$app_pid" || test "$?" -eq 143
export DB_WRITE_URL="jdbc:postgresql://localhost:${VPS2_PORT:-5435}/${DB_NAME:-goalissimo}"
java -jar "${jar[0]}" &
app_pid=$!
```

Дождитесь старта приложения. На vps2 список синхронных реплик пуст:
новый COMMIT ждёт локальный диск. Пока vps1 асинхронна, при потере
vps2 последние записи могут быть потеряны. Адрес чтения остаётся прежним.

```bash
prove_routes vps2
cluster up -d --wait helios
wait_replicas vps2 $'helios|streaming|async\nvps1|streaming|async'
sql helios -c 'SELECT pg_is_in_recovery()'
old_counts=$(route_counts helios)
prove_routes vps2 && test "$(route_counts helios)" = "$old_counts"
```

Обычный `cluster down && cluster up -d --wait` сохраняет достигнутое состояние.
Повторный опыт с исходной топологией можно начать на отдельных томах: остановите
приложение и текущий кластер, задайте новое имя `CLUSTER_PROJECT` и снова
начните с раздела о потоковой репликации. Для возврата к single задайте
`DB_MODE=single` и его `DB_WRITE_URL` либо снимите обе переменные.
