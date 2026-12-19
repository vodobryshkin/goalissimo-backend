source "$(dirname "${BASH_SOURCE[0]}")/checks.sh"

sql() {
    local node=$1
    shift
    psql -XAtqw -v ON_ERROR_STOP=1 -d "service=$node" "$@"
}
