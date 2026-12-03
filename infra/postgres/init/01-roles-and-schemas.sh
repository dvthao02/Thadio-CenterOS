#!/usr/bin/env bash
# Khởi tạo role và schema platform (AGENTS.md §6.3, ADR-008).
# Chạy tự động bởi image postgres ở lần khởi tạo đầu tiên, bằng tài khoản quản trị.
# Mật khẩu role lấy từ biến môi trường, không ghi vào file này.
set -euo pipefail

: "${CLASSOS_DB_MIGRATION_PASSWORD:?thiếu CLASSOS_DB_MIGRATION_PASSWORD}"
: "${CLASSOS_DB_PLATFORM_PASSWORD:?thiếu CLASSOS_DB_PLATFORM_PASSWORD}"
: "${CLASSOS_DB_TENANT_PASSWORD:?thiếu CLASSOS_DB_TENANT_PASSWORD}"

psql -v ON_ERROR_STOP=1 \
  --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
  -v dbname="$POSTGRES_DB" \
  -v migration_pw="$CLASSOS_DB_MIGRATION_PASSWORD" \
  -v platform_pw="$CLASSOS_DB_PLATFORM_PASSWORD" \
  -v tenant_pw="$CLASSOS_DB_TENANT_PASSWORD" <<'EOSQL'

-- Ba role đăng nhập riêng. Không role nào là superuser, không tạo role/database.
CREATE ROLE classos_migration LOGIN PASSWORD :'migration_pw' NOSUPERUSER NOCREATEDB NOCREATEROLE;
CREATE ROLE classos_platform  LOGIN PASSWORD :'platform_pw'  NOSUPERUSER NOCREATEDB NOCREATEROLE;
CREATE ROLE classos_tenant    LOGIN PASSWORD :'tenant_pw'    NOSUPERUSER NOCREATEDB NOCREATEROLE;

-- Thu hồi quyền mặc định của PUBLIC trên database (gồm CONNECT và TEMPORARY), rồi cấp lại tối thiểu.
REVOKE ALL ON DATABASE :"dbname" FROM PUBLIC;
GRANT CONNECT ON DATABASE :"dbname" TO classos_migration, classos_platform, classos_tenant;
-- Chỉ role migration được tạo schema (schema tenant sẽ tạo ở TASK-010).
GRANT CREATE ON DATABASE :"dbname" TO classos_migration;

-- Không ai được tạo đối tượng trong schema public.
REVOKE ALL ON SCHEMA public FROM PUBLIC;

-- Schema platform thuộc role migration; runtime chỉ được dùng, quyền bảng cấp ở migration.
CREATE SCHEMA platform AUTHORIZATION classos_migration;
REVOKE ALL ON SCHEMA platform FROM PUBLIC;
GRANT USAGE ON SCHEMA platform TO classos_platform;

EOSQL
