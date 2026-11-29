#!/usr/bin/env bash
# Fills the Code ground tables (code_ground_topics, code_ground_problems, code_ground_tests) from the exported SQL files.
#
#   bash import_sql.sh                                 # asks for host, database, user and password
#   bash import_sql.sh --env-file /path/to/backend.env # takes them from the backend's env file (SPRING_DATASOURCE_*)
#   bash import_sql.sh -h 127.0.0.1 -P 3306 -d proveyufinaldb -u proveyu   # the password is asked (or MYSQL_PWD)
#   bash import_sql.sh --sql-dir /path/to/sql          # default: the sql/ folder next to this script
#   bash import_sql.sh --docker proveyu-db --env-file env/backend.env   # MySQL runs in that Docker container
#
# Run it after the new backend has been deployed and started once (Flyway then has created the Code ground tables).
# Safe to run again: every file is one transaction of upserts; students' progress and submissions are not touched.
set -uo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
SQL_DIR="$HERE/sql"
HOST="" PORT="" DB="" USER_NAME="" ENV_FILE="" DOCKER=""

while [ $# -gt 0 ]; do
  case "$1" in
    -h|--host) HOST="$2"; shift 2 ;;
    -P|--port) PORT="$2"; shift 2 ;;
    -d|--database) DB="$2"; shift 2 ;;
    -u|--user) USER_NAME="$2"; shift 2 ;;
    --env-file) ENV_FILE="$2"; shift 2 ;;
    --sql-dir) SQL_DIR="$2"; shift 2 ;;
    --docker) DOCKER="$2"; shift 2 ;;
    --help) sed -n 2,13p "$0"; exit 0 ;;
    *) echo "Unknown option: $1 (see --help)"; exit 2 ;;
  esac
done

fail() { echo "ERROR: $*" >&2; exit 1; }

if [ -n "$DOCKER" ]; then
  command -v docker >/dev/null 2>&1 || fail "docker is not installed"
  docker inspect "$DOCKER" >/dev/null 2>&1 || fail "no Docker container named $DOCKER (see: docker ps)"
else
  command -v mysql >/dev/null 2>&1 || fail "the mysql client is not installed (Ubuntu: sudo apt install mysql-client), or use --docker <container>"
fi
[ -d "$SQL_DIR" ] || fail "no SQL folder at $SQL_DIR (give it with --sql-dir)"
FILES=$(ls "$SQL_DIR"/[0-9][0-9]-*.sql 2>/dev/null | grep -v '/99-check.sql$' | sort)
[ -n "$FILES" ] || fail "no NN-*.sql files in $SQL_DIR"

# ------------------------------------------------------------------ connection details
if [ -n "$ENV_FILE" ]; then
  [ -f "$ENV_FILE" ] || fail "env file $ENV_FILE not found"
  val() { grep -E "^$1=" "$ENV_FILE" | tail -1 | cut -d= -f2- | sed -e "s/^['\"]//" -e "s/['\"]$//"; }
  URL=$(val SPRING_DATASOURCE_URL)
  if [ -n "$URL" ]; then   # jdbc:mysql://host:port/db?params
    HP=${URL#*://}; HP=${HP%%/*}
    [ -z "$HOST" ] && HOST=${HP%%:*}
    [ -z "$PORT" ] && [ "$HP" != "${HP#*:}" ] && PORT=${HP#*:}
    D=${URL#*://*/}; D=${D%%\?*}
    [ -z "$DB" ] && DB=$D
  fi
  [ -z "$USER_NAME" ] && USER_NAME=$(val SPRING_DATASOURCE_USERNAME)
  [ -z "${MYSQL_PWD:-}" ] && MYSQL_PWD=$(val SPRING_DATASOURCE_PASSWORD)
fi
[ -n "$DOCKER" ] && HOST=localhost   # inside the container
[ -z "$HOST" ] && read -r -p "MySQL host [127.0.0.1]: " HOST
HOST=${HOST:-127.0.0.1}
[ -z "$PORT" ] && PORT=3306
[ -z "$DB" ] && read -r -p "Database name [proveyufinaldb]: " DB
DB=${DB:-proveyufinaldb}
[ -z "$USER_NAME" ] && read -r -p "MySQL user: " USER_NAME
if [ -z "${MYSQL_PWD:-}" ]; then read -r -s -p "Password for $USER_NAME: " MYSQL_PWD; echo; fi
export MYSQL_PWD   # passed to mysql through the environment, never on the command line

if [ -n "$DOCKER" ]; then   # the password goes in through the environment (-e MYSQL_PWD copies it), never on a command line
  M=(docker exec -i -e MYSQL_PWD "$DOCKER" mysql --default-character-set=utf8mb4 --max-allowed-packet=256M -u "$USER_NAME" "$DB")
else
  M=(mysql --default-character-set=utf8mb4 --max-allowed-packet=256M -h "$HOST" -P "$PORT" -u "$USER_NAME" "$DB")
fi
q() { "${M[@]}" -N -B -e "$1" 2>&1; }

# ------------------------------------------------------------------ checks before writing anything
echo "== Database $DB on ${DOCKER:+container }${DOCKER:-$HOST:$PORT} as $USER_NAME"
q "select 1" >/dev/null || fail "cannot connect: $(q 'select 1')"
for t in code_ground_topics code_ground_problems; do
  n=$(q "select count(*) from information_schema.tables where table_schema = database() and table_name = '$t'")
  [ "$n" = "1" ] || fail "table $t does not exist yet: deploy the new backend and start it once (Flyway creates it), then run this again"
done
echo "   ok: connected, Code ground tables present"
echo "   problems before: $(q 'select count(*) from code_ground_problems')"

# ------------------------------------------------------------------ import
START=$SECONDS
TOTAL=$(echo "$FILES" | wc -l)
I=0
for f in $FILES; do
  I=$((I + 1))
  printf "== [%2d/%d] %-40s " "$I" "$TOTAL" "$(basename "$f")"
  T=$SECONDS
  if OUT=$("${M[@]}" < "$f" 2>&1); then
    printf "ok  (%ds)\n" $((SECONDS - T))
  else
    echo "FAILED"
    echo "$OUT" | grep -v "Using a password" | tail -5
    fail "stopped at $(basename "$f"); nothing of this file was saved (it is one transaction). Fix the cause and run the script again."
  fi
done

# ------------------------------------------------------------------ result
TOPICS=$(q "select count(*) from code_ground_topics where guide like '[%'")
PROBLEMS=$(q "select count(*) from code_ground_problems where published_spec is not null and json_extract(spec, '\$.harness') = 2")
TESTROWS=$(q "select count(*) from code_ground_tests")
MISSING=$(q "select count(*) from code_ground_problems p left join code_ground_tests t on t.problem_key = p.problem_key where json_extract(p.spec, '\$.harness') = 2 and t.problem_key is null")
echo
echo "== Done in $((SECONDS - START)) s"
echo "   code_ground_topics   : $TOPICS topics with guides"
echo "   code_ground_problems : $PROBLEMS bank problems published"
echo "   code_ground_tests    : $TESTROWS problems with hidden tests ($MISSING bank problems without)"
if [ -f "$SQL_DIR/99-check.sql" ]; then
  echo
  "${M[@]}" -t < "$SQL_DIR/99-check.sql" 2>&1 | grep -v "Using a password"
fi
[ "$MISSING" = "0" ] || fail "$MISSING problems have no hidden tests"
echo
echo "Students see the problems within 15 seconds (no backend restart needed)."
