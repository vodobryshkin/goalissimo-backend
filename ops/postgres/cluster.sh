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
