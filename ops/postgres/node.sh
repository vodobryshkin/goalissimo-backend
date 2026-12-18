#!/bin/sh
set -eu
set -- postgres -c shared_preload_libraries=pg_stat_statements -c wal_keep_size=128MB
if [ "$NODE" = helios ]; then
    exec docker-entrypoint.sh "$@"
fi

upstream=helios
umask 077
pass=$(printf '%s' "$REPLICATION_PASSWORD" | sed 's/[\\:]/\\&/g')
printf '*:*:*:goalissimo_repl:%s\n' "$pass" > "$HOME/.pgpass"
if [ ! -f "$PGDATA/PG_VERSION" ]; then
    # Только завершённая базовая копия становится рабочим каталогом.
    tmp=$(mktemp -d "${PGDATA}.XXXXXX")
    trap 'rm -rf "$tmp"' EXIT
    for attempt in $(seq 1 60); do
        pg_isready -qh "$upstream" && break
        sleep 1
    done
    pg_basebackup -D "$tmp" -R -X stream --no-password \
        -d "host=$upstream user=goalissimo_repl application_name=$NODE passfile=$HOME/.pgpass"
    mv -T "$tmp" "$PGDATA"
    trap - EXIT
fi
exec docker-entrypoint.sh "$@" -c synchronous_standby_names=
