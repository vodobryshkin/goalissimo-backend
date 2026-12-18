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
