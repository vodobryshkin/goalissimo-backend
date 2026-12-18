# Выполнять через source из корня репозитория.
cluster() {
    docker compose -p "${CLUSTER_PROJECT:-goalissimo-replicated}" -f compose.replicated.yaml "$@"
}

sql() {
    local node=$1
    shift
    cluster exec -T "$node" sh -c 'exec psql -XAtq -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" "$@"' sh "$@"
}

replicas() {
    sql "$1" -c "SELECT application_name, state, sync_state FROM pg_stat_replication ORDER BY 1"
}

wait_replicas() {
    local primary=$1 expected=$2 deadline=$((SECONDS + 45)) actual
    while (( SECONDS < deadline )); do
        actual=$(replicas "$primary") || return 1
        if [[ $actual == "$expected" ]]; then
            echo "$actual"
            return 0
        fi
        sleep 1
    done
    echo "Не дождался реплик $primary: $actual" >&2
    return 1
}

route_counts() {
    sql "$1" -c "SELECT COALESCE(sum(calls) FILTER (WHERE query ILIKE 'INSERT INTO role_applications (%'), 0),
        COALESCE(sum(calls) FILTER (WHERE query ILIKE 'SELECT application_id,%FROM role_applications%WHERE applicant_id%ORDER BY%'), 0)
        FROM pg_stat_statements"
}

follow_vps2_on_start() {
    # Метка вне PGDATA переживает как stop/start, так и пересоздание контейнера.
    cluster run --rm --no-deps --entrypoint sh "$1" -ec \
        'test -s "$PGDATA/PG_VERSION"; touch "${PGDATA%/*}/follow-vps2"; sync'
}

promote_vps2() {
    local promoted
    follow_vps2_on_start helios && cluster stop helios || return 1
    promoted=$(sql vps2 -c "SELECT CASE WHEN pg_is_in_recovery()
        THEN pg_promote(true, 30) ELSE true END") || return 1
    [[ $promoted == t ]]
}

repoint_vps1() {
    [[ $(sql vps2 -c 'SELECT pg_is_in_recovery()') == f ]] || return 1
    follow_vps2_on_start vps1 && cluster stop vps1 && cluster up -d --wait vps1
}
