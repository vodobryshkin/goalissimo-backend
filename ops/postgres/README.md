# Локальный PostgreSQL

Выполняйте команды в Bash из корня репозитория. Нужны Docker Compose, Java 21,
curl, jq и openssl. Сохраните значения переменных для повторного запуска с теми же томами.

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
