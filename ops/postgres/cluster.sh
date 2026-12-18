source "$(dirname "${BASH_SOURCE[0]}")/checks.sh"

cluster() {
    docker compose -p "${CLUSTER_PROJECT:-goalissimo-replicated}" -f compose.replicated.yaml "$@"
}

sql() {
    local node=$1
    shift
    cluster exec -T "$node" sh -c 'exec psql -XAtq -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" "$@"' sh "$@"
}

follow_vps2_on_start() {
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
