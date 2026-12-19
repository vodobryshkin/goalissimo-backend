# Аватары и логотипы в SeaweedFS

## Запуск стенда

Из корня репозитория запустите отдельный проект Compose. Нужны Docker Compose,
Java 21 и PostgreSQL с обычной конфигурацией Goalissimo. Для локального бакета
создайте пару ключей один раз. Для существующего тома загрузите те же значения
из хранилища секретов в переменные окружения.

```bash
export S3_ACCESS_KEY="$(openssl rand -hex 16)"
export S3_SECRET_KEY="$(openssl rand -hex 32)"
export S3_BUCKET=goalissimo-images
export S3_REGION=us-east-1
export S3_ENDPOINT=http://127.0.0.1:8333
docker compose -p goalissimo-images -f compose.images.yaml up -d
```

SeaweedFS 4.58 запускает S3 API, создаёт бакет из `S3_BUCKET` и сохраняет
данные и метаданные в томе `goalissimo-images_images`. Наружу опубликован
только порт S3 на loopback. При конфликте порта задайте `S3_PORT` и поменяйте
порт в `S3_ENDPOINT`. Подсеть Docker задаётся через `IMAGES_SUBNET`.
Клиент AWS SDK v2 использует адресацию `endpoint/bucket/key`.
Стартовый фильтр исключает строки с ключами из журнала SeaweedFS.

Передайте приложению переменные `S3_*` из той же оболочки и обычные
`SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`,
`SPRING_DATASOURCE_PASSWORD`, `GOALISSIMO_JWT_SECRET`. При внешней БД запустите
`SPRING_DOCKER_COMPOSE_ENABLED=false ./gradlew :bootstrap:bootRun`.
Миграции Liquibase добавят поля для ключей объектов.

## Контракт HTTP

| Ресурс | Кто может читать и заменять |
| --- | --- |
| `/api/v1/auth/me/avatar` | Пользователь с `ROLE_USER`, идентификатор берётся из JWT |
| `/api/v1/teams/{teamId}/logo` | Тренер с `ROLE_COACH` и записью в `teams_coaches` для этой команды |

`PUT` принимает multipart-поле `file`. Допускаются PNG и JPEG до 1 МиБ
(1 048 576 байтов) и 4 194 304 пикселей. Формат проверяется по содержимому.
При успехе сервер отвечает `204` и возвращает постоянный путь чтения в
`Location`. `GET` возвращает исходные байты и соответствующий `Content-Type`.

Пустой или отсутствующий файл даёт `400`, превышение лимита — `413`,
неподдерживаемый формат — `415`. Для запроса без JWT действует `401`, для
запрещённой операции — `403`. Отсутствующая команда или изображение при
чтении дают `404`. Для прежней HTTP(S)-ссылки или относительного пути
GET возвращает `307` с адресом в `Location`. При сбое S3 или записи ссылки
клиент получает `503`.

В `users.avatar_link` и `teams.logo_link` сохраняется клиентская ссылка.
У загруженных файлов это путь API. Для ранее сохранённых ссылок миграция
оставляет прежние значения. Закрытые поля `avatar_object_key` и
`logo_object_key` указывают на версию в бакете. Сервер формирует ключ из
типа владельца, его ID, UUID и расширения. Бакет и ключи доступа клиенту
для чтения не нужны.

Блокировка строки владельца действует до конца чтения или замены. При замене
сервер загружает новую версию перед обновлением строки и удаляет старый объект
после фиксации. При подтверждённом откате он пытается удалить новый объект.
При неопределённом результате фиксации, остановке процесса или отказе удаления
в бакете может остаться объект без ссылки. Порядок операций сохраняет версию,
которую PostgreSQL считает текущей.

## Проверка записи, чтения и перезапуска

На тестовой учётной записи войдите через `POST /api/v1/auth/login`. Сохраните
значение заголовка ответа `Authorization` целиком (включая `Bearer`) в `AUTH`.
Для проверки команды используйте JWT её подтверждённого тренера и замените
`RESOURCE` на `/api/v1/teams/$TEAM_ID/logo`. Выполните цикл для обоих ресурсов.

```bash
API=http://localhost:8080
RESOURCE=/api/v1/auth/me/avatar
curl -fsS -D - -X PUT -H "Authorization: $AUTH" -F file=@first.png "$API$RESOURCE"
curl -fsS -H "Authorization: $AUTH" "$API$RESOURCE" -o /tmp/first-read.png
cmp first.png /tmp/first-read.png
curl -fsS -D - -X PUT -H "Authorization: $AUTH" -F file=@second.jpg "$API$RESOURCE"
curl -fsS -H "Authorization: $AUTH" "$API$RESOURCE" -o /tmp/second-read.jpg
cmp second.jpg /tmp/second-read.jpg
```

Остановите SeaweedFS. Следующая попытка загрузки должна вернуть `503` с
`IMAGE_STORAGE_UNAVAILABLE`. Пересоздайте контейнер с тем же проектом и
томом. После готовности сервиса проверьте байты последней успешной версии.

```bash
docker compose -p goalissimo-images -f compose.images.yaml stop seaweedfs
curl -sS -i -X PUT -H "Authorization: $AUTH" -F file=@first.png "$API$RESOURCE"
docker compose -p goalissimo-images -f compose.images.yaml up -d --force-recreate seaweedfs
curl --retry 10 --retry-delay 1 -fsS -H "Authorization: $AUTH" "$API$RESOURCE" -o /tmp/after-restart.jpg
cmp second.jpg /tmp/after-restart.jpg
```

Для остановки с сохранением тома используйте
`docker compose -p goalissimo-images -f compose.images.yaml down`.
Интеграционные тесты создают отдельные контейнеры PostgreSQL и SeaweedFS с
одноразовыми ключами и случайными портами.

```bash
SPRING_DOCKER_COMPOSE_ENABLED=false ./gradlew :bootstrap:test --tests '*ImageStorageTests' -x :jacocoTestReport
```
