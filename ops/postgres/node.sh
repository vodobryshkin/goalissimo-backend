#!/bin/sh
set -eu
set -- postgres -c shared_preload_libraries=pg_stat_statements -c wal_keep_size=128MB
volume=${PGDATA%/*}
upstream=${HELIOS_HOST:-helios}
port=${HELIOS_PG_PORT:-5432}
if [ -f "$volume/follow-vps2" ]; then
    # Старый primary больше никогда не открываем на запись из прежнего каталога.
    export PGDATA="$volume/from-vps2"
    upstream=${VPS2_HOST:-vps2}
    port=${VPS2_PG_PORT:-5432}
elif [ "$NODE" = helios ]; then
    exec docker-entrypoint.sh "$@"
fi

umask 077
pass=$(printf '%s' "$REPLICATION_PASSWORD" | sed 's/[\\:]/\\&/g')
printf '*:*:*:goalissimo_repl:%s\n' "$pass" > "$HOME/.pgpass"
if [ ! -f "$PGDATA/PG_VERSION" ]; then
    # Только завершённая базовая копия становится рабочим каталогом.
    tmp=$(mktemp -d "${PGDATA}.XXXXXX")
    trap 'rm -rf "$tmp"' EXIT
    for attempt in $(seq 1 60); do
        pg_isready -qh "$upstream" -p "$port" && break
        sleep 1
    done
    pg_basebackup -D "$tmp" -R -X stream --no-password \
        -d "host=$upstream port=$port user=goalissimo_repl application_name=$NODE passfile=$HOME/.pgpass"
    mv -T "$tmp" "$PGDATA"
    trap - EXIT
fi
if [ "$NODE" != vps2 ] && [ ! -f "$PGDATA/standby.signal" ]; then
    echo "STANDBY_SIGNAL_REQUIRED" >&2
    exit 1
fi
# После повышения vps2 подтверждает WAL локально, пока доступна только async-реплика.
exec docker-entrypoint.sh "$@" -c synchronous_standby_names=
