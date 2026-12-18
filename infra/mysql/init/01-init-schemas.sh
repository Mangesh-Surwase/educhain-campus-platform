#!/usr/bin/env bash
set -euo pipefail

mysql -uroot -p"${MYSQL_ROOT_PASSWORD}" <<-EOSQL
  CREATE DATABASE IF NOT EXISTS educhain_auth CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  CREATE USER IF NOT EXISTS '${AUTH_DB_USER:-auth_user}'@'%' IDENTIFIED BY '${AUTH_DB_PASSWORD:-auth_dev_pass}';
  GRANT ALL PRIVILEGES ON educhain_auth.* TO '${AUTH_DB_USER:-auth_user}'@'%';

  CREATE DATABASE IF NOT EXISTS educhain_user CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  CREATE USER IF NOT EXISTS '${USER_DB_USER:-user_user}'@'%' IDENTIFIED BY '${USER_DB_PASSWORD:-user_dev_pass}';
  GRANT ALL PRIVILEGES ON educhain_user.* TO '${USER_DB_USER:-user_user}'@'%';

  CREATE DATABASE IF NOT EXISTS educhain_skill CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  CREATE USER IF NOT EXISTS '${SKILL_DB_USER:-skill_user}'@'%' IDENTIFIED BY '${SKILL_DB_PASSWORD:-skill_dev_pass}';
  GRANT ALL PRIVILEGES ON educhain_skill.* TO '${SKILL_DB_USER:-skill_user}'@'%';

  CREATE DATABASE IF NOT EXISTS educhain_exchange CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  CREATE USER IF NOT EXISTS '${EXCHANGE_DB_USER:-exchange_user}'@'%' IDENTIFIED BY '${EXCHANGE_DB_PASSWORD:-exchange_dev_pass}';
  GRANT ALL PRIVILEGES ON educhain_exchange.* TO '${EXCHANGE_DB_USER:-exchange_user}'@'%';

  CREATE DATABASE IF NOT EXISTS educhain_session CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  CREATE USER IF NOT EXISTS '${SESSION_DB_USER:-session_user}'@'%' IDENTIFIED BY '${SESSION_DB_PASSWORD:-session_dev_pass}';
  GRANT ALL PRIVILEGES ON educhain_session.* TO '${SESSION_DB_USER:-session_user}'@'%';

  CREATE DATABASE IF NOT EXISTS educhain_credit CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  CREATE USER IF NOT EXISTS '${CREDIT_DB_USER:-credit_user}'@'%' IDENTIFIED BY '${CREDIT_DB_PASSWORD:-credit_dev_pass}';
  GRANT ALL PRIVILEGES ON educhain_credit.* TO '${CREDIT_DB_USER:-credit_user}'@'%';

  CREATE DATABASE IF NOT EXISTS educhain_mentorship CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  CREATE USER IF NOT EXISTS '${MENTORSHIP_DB_USER:-mentorship_user}'@'%' IDENTIFIED BY '${MENTORSHIP_DB_PASSWORD:-mentorship_dev_pass}';
  GRANT ALL PRIVILEGES ON educhain_mentorship.* TO '${MENTORSHIP_DB_USER:-mentorship_user}'@'%';

  CREATE DATABASE IF NOT EXISTS educhain_comm_cfg CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  CREATE USER IF NOT EXISTS '${COMM_DB_USER:-comm_user}'@'%' IDENTIFIED BY '${COMM_DB_PASSWORD:-comm_dev_pass}';
  GRANT ALL PRIVILEGES ON educhain_comm_cfg.* TO '${COMM_DB_USER:-comm_user}'@'%';

  CREATE DATABASE IF NOT EXISTS educhain_admin CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
  CREATE USER IF NOT EXISTS '${ADMIN_DB_USER:-admin_user}'@'%' IDENTIFIED BY '${ADMIN_DB_PASSWORD:-admin_dev_pass}';
  GRANT ALL PRIVILEGES ON educhain_admin.* TO '${ADMIN_DB_USER:-admin_user}'@'%';

  FLUSH PRIVILEGES;
EOSQL
