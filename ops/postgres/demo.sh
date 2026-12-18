# Выполнять через source в Bash. Требуются curl, jq и openssl.
api=${API_URL:-http://localhost:8080}/api/v1

create_application() {
    local credentials headers response
    credentials=$(jq -nc --arg name "demo-$(openssl rand -hex 8)" \
        --arg password "$(openssl rand -hex 16)" '{username:$name,password:$password}') || return 1
    curl -fsS --max-time 15 --json "$credentials" "$api/users/register" >/dev/null || return 1
    headers=$(curl -fsS --max-time 15 -D - -o /dev/null --json "$credentials" "$api/auth/login") || return 1
    bearer=$(awk 'tolower($1) == "authorization:" {sub(/\r$/, ""); print $2, $3}' <<< "$headers")
    [[ $bearer == Bearer\ * ]] || return 1
    response=$(curl -fsS --max-time 15 -H "Authorization: $bearer" \
        --json '{"role":"ROLE_PLAYER","player":{"heightMeters":1.85}}' "$api/users/role-applications") || return 1
    application_id=$(jq -er 'select(.status == "PENDING") | .id | numbers' <<< "$response") || return 1
    echo "POST application_id=$application_id"
}

read_application() {
    local deadline=$((SECONDS + 20)) response
    while (( SECONDS < deadline )); do
        response=$(curl -fsS --max-time 3 -H "Authorization: $bearer" "$api/users/role-applications/mine") || return 1
        if jq -e --argjson id "$application_id" 'any(.[]; .id == $id)' <<< "$response" >/dev/null; then
            echo "GET application_id=$application_id"
            return 0
        fi
        sleep 0.25
    done
    echo "Истекло время ожидания заявки $application_id" >&2
    return 1
}

# Сравниваем локальные для каждого узла счётчики INSERT заявки и SELECT списка.
prove_routes() {
    local primary=$1 wi wr ri rr wi2 wr2 ri2 rr2
    IFS='|' read -r wi wr < <(route_counts "$primary") || return 1
    IFS='|' read -r ri rr < <(route_counts vps1) || return 1
    create_application && read_application || return 1
    IFS='|' read -r wi2 wr2 < <(route_counts "$primary") || return 1
    IFS='|' read -r ri2 rr2 < <(route_counts vps1) || return 1
    echo "$primary INSERT|SELECT $wi|$wr -> $wi2|$wr2"
    echo "vps1 INSERT|SELECT $ri|$rr -> $ri2|$rr2"
    (( wi2 == wi + 1 && wr2 == wr && ri2 == ri && rr2 > rr ))
}
