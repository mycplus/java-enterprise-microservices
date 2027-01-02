#!/bin/sh
# Create inventory_db and its own database user.
#
# MariaDB runs this once, when the data volume is empty. To add the schema to an older volume:
#   docker compose exec mariadb sh /docker-entrypoint-initdb.d/11-create-inventory-db.sh
# Running it again changes nothing, except that the password is set to the value in .env.
set -eu

: "${MARIADB_ROOT_PASSWORD:?MARIADB_ROOT_PASSWORD is required}"
: "${INVENTORY_DB_PASSWORD:?INVENTORY_DB_PASSWORD is required}"

user_password=$(printf '%s' "$INVENTORY_DB_PASSWORD" | sed -e 's/\\/\\\\/g' -e "s/'/''/g")
export MYSQL_PWD="$MARIADB_ROOT_PASSWORD"

mariadb --protocol=socket -uroot <<SQL
CREATE DATABASE IF NOT EXISTS inventory_db
    CHARACTER SET utf8mb4 COLLATE utf8mb4_uca1400_as_ci;
CREATE USER IF NOT EXISTS 'inventory_app'@'%';
ALTER USER 'inventory_app'@'%' IDENTIFIED BY '${user_password}';
GRANT ALL PRIVILEGES ON inventory_db.* TO 'inventory_app'@'%';
SQL
