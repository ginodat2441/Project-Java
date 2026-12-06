#!/bin/bash
set -euo pipefail

PDB="${ORACLE_PDB:-FREEPDB1}"
SCHEMA_SCRIPT="/container-entrypoint-initdb.d/ora_schema.sql"
SCHEMA_USER="${APP_USER:-CLOTHING_SHOP}"
SCHEMA_PASSWORD="${APP_USER_PASSWORD:?APP_USER_PASSWORD must be set}"

if [[ ! -f "$SCHEMA_SCRIPT ]]; then
  echo "Missing schema script: $SCHEMA_SCRIPT"
  exit 1
fi

sqlplus -L -s /nolog <<SQL
SET ECHO OFF
SET FEEDBACK OFF
WHENEVER SQLERROR EXIT SQL.SQLCODE ROLLBACK;
CONNECT ${SCHEMA_USER}/"${SCHEMA_PASSWORD}"@//localhost:1521/${PDB}
@$SCHEMA_SCRIPT
COMMIT;
EXIT;
SQL
