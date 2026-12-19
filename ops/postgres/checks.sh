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
        COALESCE(sum(calls) FILTER (WHERE query ILIKE 'SELECT %FROM role_applications%WHERE %applicant_id%ORDER BY %application_id desc%'), 0)
        FROM pg_stat_statements WHERE dbid = (SELECT oid FROM pg_database WHERE datname = current_database())"
}
