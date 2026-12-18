#!/bin/sh
set -eu
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<'SQL'
\getenv repl_password REPLICATION_PASSWORD
CREATE ROLE goalissimo_repl LOGIN REPLICATION PASSWORD :'repl_password';
CREATE EXTENSION pg_stat_statements;
SQL
echo 'host replication goalissimo_repl samenet scram-sha-256' >> "$PGDATA/pg_hba.conf"
# Временный сервер initdb завершит работу до включения синхронных подтверждений.
echo "synchronous_standby_names = 'FIRST 1 (vps2)'" >> "$PGDATA/postgresql.conf"
