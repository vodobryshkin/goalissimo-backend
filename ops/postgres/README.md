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
