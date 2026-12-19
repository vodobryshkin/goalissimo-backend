# Goalissimo на Helios

## Одна база на Helios

Соберите JAR на ноутбуке через `./gradlew :bootstrap:bootJar`. Передайте
`bootstrap/build/libs/bootstrap-*-SNAPSHOT.jar` на Helios под именем
`goalissimo.jar`. Для запуска нужны Java 21 и сетевой доступ к выданному
PostgreSQL. Уточните адрес **сервера БД** (он может отличаться от адреса
SSH-входа), порт, имя базы, схему и роль. Для пустой БД достаточно прав
CONNECT и USAGE/CREATE в выделенной схеме. Таблицы создаёт Liquibase.

В Bash на Helios подставьте выданные значения. В примере схема `public`.
Для подключения с TLS настройте доверенный корень и добавьте к JDBC URL
`&sslmode=verify-full` согласно настройкам вашего сервера.

```bash
export DB_MODE=single
export DB_WRITE_URL='jdbc:postgresql://pg.example.edu:5432/lab?currentSchema=public'
export DB_USER='lab_user'
read -rsp 'Пароль PostgreSQL: ' DB_PASSWORD && echo && export DB_PASSWORD
read -rsp 'JWT-секрет (base64): ' GOALISSIMO_JWT_SECRET && echo && export GOALISSIMO_JWT_SECRET
java -jar goalissimo.jar
```

Для первого запуска сгенерируйте JWT-секрет командой `openssl rand -base64 32`
и сохраните в менеджере секретов для следующих запусков. При первом старте
проверьте в журнале отчёт Liquibase. В другом терминале из корня копии проекта
выполните `source ops/postgres/demo.sh && create_application && read_application`.
При доступе через SSH-туннель задайте `API_URL` с адресом проброшенного порта
перед `source`. Та же конфигурация подходит для уже работающей PostgreSQL
на ноутбуке. Меняются только адрес и реквизиты доступа.

## Helios и два VPS

### До покупки VPS

Уточните у администратора, **где физически работает primary** и можно ли
реплицировать весь экземпляр на ваши VPS, менять его конфигурацию и
останавливать его для демонстрации. Отдельная база или схема в общем
экземпляре подходит для single. Физический base backup включает все базы,
роли и данные экземпляра. Для общего учебного сервера согласуйте выделенный
экземпляр на Helios (своё хранилище и порт) либо выделенный администратором
стенд. [Что входит в физическую копию PostgreSQL](https://www.postgresql.org/docs/17/app-pgbasebackup.html)

Для физической репликации нужны совместимые аппаратные архитектуры, одинаковая
основная версия PostgreSQL и совместимые сборки, локали и расширения.
Уточните архитектуру **машины БД** и доступные приватные сетевые маршруты
между узлами до выбора VPS. Через `psql` администратор может проверить:

```sql
SELECT version(), pg_is_in_recovery();
SHOW wal_level;
SHOW max_wal_senders;
SHOW synchronous_commit;
SHOW synchronous_standby_names;
```

### Подготовка выделенного primary

Пример использует закрытую сеть с TLS и имена из сертификатов серверов.
Администратор настраивает `listen_addresses`, `wal_level=replica`,
`max_wal_senders` с запасом на base backup, удержание WAL и
`synchronous_commit=on`. Начните **без обязательной синхронной реплики**,
чтобы команды настройки могли завершиться. Нужен отдельный логин репликации.
В административном сеансе psql выполните:

```sql
CREATE ROLE goalissimo_repl LOGIN REPLICATION;
\password goalissimo_repl
```

В `pg_hba.conf` разрешите этому логину физическую репликацию с приватных
адресов обеих VPS. Пример ниже использует адреса для документации:

```text
hostssl replication goalissimo_repl 192.0.2.11/32 scram-sha-256
hostssl replication goalissimo_repl 192.0.2.12/32 scram-sha-256
```

На всех узлах разрешите приложению доступ к его базе с адреса Helios.
На VPS 2 заранее разрешите репликацию с VPS 1 и возвращаемого primary.
Примените изменения HBA через `SELECT pg_reload_conf();`. Параметры,
требующие рестарта, применяет администратор выделенного экземпляра.
Для проверки маршрутов добавьте `pg_stat_statements` в существующий
`shared_preload_libraries` всех узлов, перезапустите их при необходимости
и выполните `CREATE EXTENSION IF NOT EXISTS pg_stat_statements;` в базе
приложения на primary до создания копий.

### Запуск реплик штатными утилитами PostgreSQL

На каждой VPS установите утилиты и сервер той же основной версии, что и на
primary. Команды выполняет системный пользователь PostgreSQL. Пример использует
отдельный каталог данных и запуск через `pg_ctl`. Подготовьте на каждой VPS
свой серверный конфиг `$NODE_CONF` с локальными путями HBA, сертификата,
ключа и доступным по сети адресом. Серверные ключи держите вне копируемого
каталога. Если дистрибутив хранит конфигурацию отдельно от данных, возьмите за
основу локальную конфигурацию пакета. Проверьте также настройки, унаследованные
в `postgresql.auto.conf`, пути tablespace и параметры восстановления.

В домашнем каталоге этого пользователя создайте файл `~/.pgpass` с правами
0600 и записями вида `host:port:replication:goalissimo_repl:пароль`
для Helios и VPS 2. Установите корневой сертификат в `~/.postgresql/root.crt`.
На **каждой** VPS задайте её настоящее имя узла (`vps1` или `vps2`), новый
каталог, локальный конфиг и DNS-имя источника. Пример для первой:

```bash
export NODE=vps1 UPSTREAM=helios-db.example.edu UPSTREAM_PORT=5432
export TARGET=/srv/goalissimo/pgdata NODE_CONF=/etc/goalissimo/postgresql.conf
seed_standby() {
    test ! -e "$TARGET" &&
    pg_basebackup -D "$TARGET" -R -X stream --checkpoint=fast -w \
        -d "host=$UPSTREAM port=$UPSTREAM_PORT user=goalissimo_repl application_name=$NODE sslmode=verify-full" &&
    test -f "$TARGET/standby.signal"
}
start_node() {
    pg_ctl -D "$TARGET" -l "$TARGET/server.log" -w start \
        -o "-c config_file=$NODE_CONF -c data_directory=$TARGET -c synchronous_standby_names=''"
}
seed_standby && start_node
```

На VPS 2 повторите с `NODE=vps2`. При обычном рестарте запускайте
`start_node` на существующем каталоге. Если резервное копирование прервалось,
сохраните частичную копию и укажите новый пустой путь. После появления **обоих**
подключений `streaming` администратор включает на Helios:

```sql
ALTER SYSTEM SET synchronous_standby_names = 'FIRST 1 (vps2)';
SELECT pg_reload_conf();
SELECT application_name, state, sync_state FROM pg_stat_replication ORDER BY 1;
```

Ожидайте `vps1 / streaming / async` и `vps2 / streaming / sync`.
На Helios остановите предыдущий процесс JAR и запустите тот же файл с двумя
URL. Сохраните имя базы, схему, роль и JWT-секрет из single:

```bash
export DB_MODE=replicated
export DB_WRITE_URL='jdbc:postgresql://helios-db.example.edu:5432/lab?currentSchema=public&sslmode=verify-full'
export DB_READ_URL='jdbc:postgresql://vps1.example.net:5432/lab?currentSchema=public&sslmode=verify-full'
java -jar goalissimo.jar
```

### Доказательство маршрутов и переключение

На машине проверки настройте три секции `[helios]`, `[vps1]`, `[vps2]`
в `~/.pg_service.conf` для утилиты psql. Пример одной секции:

```ini
[helios]
host=helios-db.example.edu
port=5432
dbname=lab
user=lab_user
sslmode=verify-full
connect_timeout=5
```

Скопируйте секцию для каждой VPS, заменив имя и адрес. Если приложению
выделили схему, добавьте `options=-c search_path=lab_schema,public` с её именем.
Для счётчиков SQL
подключайтесь под ролью приложения или наблюдателем с правом видеть её
статистику. Для `pg_stat_replication` наблюдателю нужны права
`pg_read_all_stats` или проверку выполняет администратор. Пароли храните в `~/.pgpass`
с правами 0600. В Bash из корня репозитория:

```bash
source ops/postgres/native.sh
source ops/postgres/demo.sh
wait_replicas helios $'vps1|streaming|async\nvps2|streaming|sync'
prove_routes helios
create_application && saved_id=$application_id
```

1. Сразу после подтверждения POST администратор останавливает **выделенный
   PostgreSQL** на Helios и отключает автоматический запуск его старого каталога.
   Для экземпляра под ручным управлением используйте `pg_ctl -D "$OLD_PGDATA" -m fast -w stop`.
   Дождитесь подтверждения изоляции до повышения резерва. Сам Helios остаётся
   доступен для запуска JAR. При потере целой машины понадобится отдельный хост приложения.
2. На VPS 2 выполните `pg_ctl -D "$TARGET" -w promote`. Из оболочки проверки
   выполните `sql vps2 -c "SELECT pg_is_in_recovery(), application_id FROM role_applications WHERE application_id=$saved_id"`.
   Ожидается `f` и сохранённый ID. Проверьте `sql vps2 -c 'SHOW synchronous_standby_names'`:
   пустое значение позволяет подтверждать запись на локальном диске.
3. На VPS 1 выполните `pg_ctl -D "$TARGET" -m fast -w stop`, задайте
   `UPSTREAM=vps2.example.net`, порт VPS 2 и **новый** `TARGET`.
   Выполните `seed_standby && start_node`. Из оболочки проверки дождитесь
   `wait_replicas vps2 'vps1|streaming|async'`.
4. На Helios перезапустите JAR, заменив хост и порт в `DB_WRITE_URL` на VPS 2.
   Если отдельно задан `SPRING_LIQUIBASE_URL`, переключите его туда же.
   Сохраните прежний `DB_READ_URL` и выполните `prove_routes vps2`.
5. Возвращайте прежний узел из свежей копии VPS 2 в новом каталоге, используя
   те же функции с `NODE=helios`, локальным конфигом и `UPSTREAM=vps2.example.net`.
   Оставьте автозапуск прежнего каталога отключённым. Проверьте
   `sql helios -c 'SELECT pg_is_in_recovery()'` (ожидается `t`), затем повторите
   `prove_routes vps2`. После переключения подтверждение локальное: при потере
   VPS 2 последние изменения могут ещё отсутствовать на асинхронных репликах.
