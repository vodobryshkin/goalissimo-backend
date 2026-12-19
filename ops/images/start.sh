#!/bin/sh
set -eu

# mini пишет идентификатор доступа при инициализации S3. Фильтр сохраняет остальные сообщения.
pipe=$(mktemp -d)/weed.log
mkfifo "$pipe"
awk 'index($0, ENVIRON["AWS_ACCESS_KEY_ID"]) == 0 && index($0, ENVIRON["AWS_SECRET_ACCESS_KEY"]) == 0 {
    print
    fflush()
}' < "$pipe" &
exec weed mini -dir=/data -volume.max=4 > "$pipe" 2>&1
