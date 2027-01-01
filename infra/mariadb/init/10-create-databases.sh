#!/bin/sh
# Create the schemas and users added by Article 11.
#
# MariaDB runs this once on an empty data directory. On an existing Article 10 volume, run it
# through `docker compose exec mariadb sh /docker-entrypoint-initdb.d/10-create-databases.sh`.
# It is safe to run again: schemas and users use IF NOT EXISTS, then the two new passwords and
# grants are set to the values in the container environment.
set -eu

: "${MARIADB_ROOT_PASSWORD:?MARIADB_ROOT_PASSWORD is required}"
: "${USER_DB_PASSWORD:?USER_DB_PASSWORD is required}"
: "${KEYCLOAK_DB_PASSWORD:?KEYCLOAK_DB_PASSWORD is required}"

escape() {
    printf '%s' "$1" | sed "s/'/''/g"
}

user_password=$(escape "$USER_DB_PASSWORD")
keycloak_password=$(escape "$KEYCLOAK_DB_PASSWORD")
export MYSQL_PWD="$MARIADB_ROOT_PASSWORD"

mariadb --protocol=socket -uroot <<SQL
CREATE DATABASE IF NOT EXISTS \`user_db\`
    CHARACTER SET utf8mb4 COLLATE utf8mb4_uca1400_as_ci;
CREATE DATABASE IF NOT EXISTS \`keycloak_db\`
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'user_app'@'%' IDENTIFIED BY '${user_password}';
ALTER USER 'user_app'@'%' IDENTIFIED BY '${user_password}';
GRANT ALL PRIVILEGES ON \`user_db\`.* TO 'user_app'@'%';

CREATE USER IF NOT EXISTS 'keycloak_app'@'%' IDENTIFIED BY '${keycloak_password}';
ALTER USER 'keycloak_app'@'%' IDENTIFIED BY '${keycloak_password}';
GRANT ALL PRIVILEGES ON \`keycloak_db\`.* TO 'keycloak_app'@'%';

FLUSH PRIVILEGES;
SQL
