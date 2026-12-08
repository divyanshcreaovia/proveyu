#!/usr/bin/env bash
# Proveyu one-click deploy.
#
#   ./deploy.sh --all            pull latest code, deploy backend + UI
#   ./deploy.sh --ui | --backend deploy only one side (add --pull to git pull first)
#   ./deploy.sh --revert-ui      switch UI back to the previous release (instant)
#   ./deploy.sh --revert-backend restore the previous backend JAR
#   ./deploy.sh --status         show what is live
#
# UI layout (nginx root must be /var/www/proveyu/current):
#   /var/www/proveyu/releases/<timestamp>/   one full build per deploy
#   /var/www/proveyu/current -> releases/<timestamp>   (symlink, switched atomically)
# Old chunk files stay in their release folder, so users with the old page open
# do not get "ChunkLoadError", and a revert is just pointing the symlink back.
set -Eeuo pipefail
umask 022

# ---------------- Configuration ----------------
PROJECT_DIR="/home/divyanshcreaovia/source/proveyu"
BUILD_USER="divyanshcreaovia"            # owner of PROJECT_DIR; builds run as this user even under sudo
GIT_BRANCH=""                            # empty = whatever branch is checked out
BACKEND_DIR="$PROJECT_DIR/Backend"
FRONTEND_DIR="$PROJECT_DIR/Frontend"

DEPLOY_ROOT="/home/divyanshcreaovia/Proveyu-deploy"
APP_DIR="$DEPLOY_ROOT/app"
BACKUP_DIR="$DEPLOY_ROOT/backup"
LOG_DIR="$DEPLOY_ROOT/logs"

WEB_ROOT="/var/www/proveyu"
CURRENT_LINK="$WEB_ROOT/current"
RELEASES_DIR="$WEB_ROOT/releases"

BACKEND_JAR_NAME="proveyu-backend-1.0.0-SNAPSHOT.jar"
CONTAINER_NAME="proveyu"

KEEP_UI_RELEASES=5                       # newest N UI releases kept (live one is never deleted)
KEEP_BACKEND_BACKUPS=5
KEEP_LOGS_DAYS=30

BACKEND_HEALTH_URL="http://127.0.0.1:8080/actuator/health"
BACKEND_HEALTH_ATTEMPTS=40
BACKEND_HEALTH_DELAY=3
UI_URL="https://proveyu.com"
UI_HEALTH_ATTEMPTS=10
UI_HEALTH_DELAY=2

# ---------------- Runtime ----------------
TIMESTAMP="$(date '+%Y-%m-%d_%H-%M-%S')"
LOCK_FILE="/tmp/proveyu-deploy.lock"
mkdir -p "$LOG_DIR"
DEPLOY_LOG="$LOG_DIR/deploy-$TIMESTAMP.log"
exec > >(tee -a "$DEPLOY_LOG") 2>&1

log()     { printf '[%s] %s\n' "$(date '+%F %T')" "$*"; }
warn()    { log "WARNING: $*"; }
die()     { log "ERROR: $*"; log "Full log: $DEPLOY_LOG"; exit 1; }
success() { log "SUCCESS: $*"; }
trap 'code=$?; log "ERROR: command failed at line $LINENO: $BASH_COMMAND (exit $code)"; log "Full log: $DEPLOY_LOG"; exit $code' ERR

require_cmd() { command -v "$1" >/dev/null 2>&1 || die "Missing command: $1"; }

# Run privileged commands directly when already root, otherwise through sudo.
priv() { if [[ $EUID -eq 0 ]]; then "$@"; else sudo "$@"; fi; }

# Build/git steps run as the project owner so node_modules, dist and target never become root-owned.
as_builder() {
    if [[ $EUID -eq 0 && "$BUILD_USER" != "root" ]]; then
        runuser -u "$BUILD_USER" -- env HOME="$(getent passwd "$BUILD_USER" | cut -d: -f6)" PATH="$PATH" "$@"
    else
        "$@"
    fi
}

acquire_lock() {
    exec 9>"$LOCK_FILE"
    flock -n 9 || die "Another deployment/revert is running (lock: $LOCK_FILE)"
}

health_check() {
    local url="$1" attempts="$2" delay="$3" code i
    [[ -z "$url" ]] && return 0
    for ((i = 1; i <= attempts; i++)); do
        code=$(curl -sS -L -o /dev/null --connect-timeout 10 --max-time 20 -w '%{http_code}' "$url" 2>/dev/null || true)
        if [[ "$code" =~ ^2[0-9]{2}$ ]]; then
            log "Health check passed: $url (HTTP $code)"
            return 0
        fi
        log "Health check $i/$attempts: $url (HTTP ${code:-000}); retrying in ${delay}s..."
        sleep "$delay"
    done
    return 1
}

git_pull() {
    log "Pulling latest code..."
    cd "$PROJECT_DIR"
    [[ -z "$(as_builder git status --porcelain --untracked-files=no)" ]] \
        || die "Uncommitted changes in $PROJECT_DIR; commit or stash them first."
    if [[ -n "$GIT_BRANCH" ]]; then
        as_builder git fetch origin "$GIT_BRANCH"
        as_builder git checkout "$GIT_BRANCH"
    fi
    as_builder git pull --ff-only
    log "Now at commit: $(as_builder git log -1 --format='%h %s')"
}

# ================= UI =================

live_release() { readlink -f "$CURRENT_LINK" 2>/dev/null || true; }

# Atomically point "current" at a release (rename of a symlink is atomic).
switch_current() {
    local target="$1" tmp="$WEB_ROOT/.current-$TIMESTAMP"
    priv ln -sfn "$target" "$tmp"
    priv mv -Tf "$tmp" "$CURRENT_LINK"
    log "current -> $target"
}

# One-time migration: an old real "current" directory becomes a release.
migrate_legacy_current() {
    if [[ -d "$CURRENT_LINK" && ! -L "$CURRENT_LINK" ]]; then
        local legacy="$RELEASES_DIR/0000-legacy-$TIMESTAMP"
        warn "$CURRENT_LINK is a real directory; moving it to $legacy and switching to symlinks."
        priv mv "$CURRENT_LINK" "$legacy"
        switch_current "$legacy"
    fi
}

# Confirms nginx is serving the release just switched to (catches a wrong nginx root).
ui_serves_release() {
    local release="$1" main_js page
    main_js="$(grep -o 'main-[A-Z0-9]*\.js' "$release/index.html" | head -n1 || true)"
    [[ -z "$main_js" ]] && return 0
    page="$(curl -sS -L --max-time 20 -H 'Cache-Control: no-cache' "$UI_URL/?deploy=$TIMESTAMP" 2>/dev/null || true)"
    if [[ "$page" != *"$main_js"* ]]; then
        warn "$UI_URL does not reference $main_js from the new build."
        warn "Check that nginx has 'root $CURRENT_LINK;' (grep -n root /etc/nginx/sites-enabled/*)."
        return 1
    fi
    log "Live site serves the new build ($main_js)."
}

prune_ui_releases() {
    local live keep=0 dir
    live="$(live_release)"
    while IFS= read -r dir; do
        [[ "$dir" == "$live" ]] && continue
        keep=$((keep + 1))
        if (( keep >= KEEP_UI_RELEASES )); then
            log "Removing old UI release: $dir"
            priv rm -rf -- "$dir"
        fi
    done < <(find "$RELEASES_DIR" -mindepth 1 -maxdepth 1 -type d | sort -r)
}

# Stop a process and all its descendants (children first).
kill_tree() {
    local p child
    for p in "$@"; do
        for child in $(pgrep -P "$p" || true); do kill_tree "$child"; done
        kill -TERM "$p" 2>/dev/null || true
    done
}

# @angular/build 21.2.x leaves its esbuild service running after a finished build, so
# "ng build" prints "Output location" and then never exits. Watch for that line and
# stop the leftover esbuild process; ng then exits normally with code 0.
build_ui() {
    local build_log="$LOG_DIR/ng-build-$TIMESTAMP.log" pid tail_pid code=0 fe_real
    fe_real="$(realpath "$FRONTEND_DIR")"
    local esbuild_pattern="^$fe_real/node_modules/@esbuild/[^ ]*/bin/esbuild --service"
    log "Building Angular production bundle (output: $build_log)..."
    rm -rf "$FRONTEND_DIR/dist/proveyu-frontend"
    : > "$build_log"
    as_builder npx ng build --configuration production --progress=false >"$build_log" 2>&1 &
    pid=$!
    tail -n +1 -f --pid="$pid" "$build_log" &
    tail_pid=$!

    local started=$SECONDS
    while kill -0 "$pid" 2>/dev/null; do
        if (( SECONDS - started > 1200 )); then
            pkill -TERM -f "$esbuild_pattern" || true
            kill_tree "$pid"
            die "ng build did not finish within 20 minutes. See $build_log"
        fi
        if grep -q '^Output location:' "$build_log"; then
            sleep 10
            if kill -0 "$pid" 2>/dev/null; then
                log "Build finished but ng did not exit; stopping the leftover esbuild service."
                pkill -TERM -f "$esbuild_pattern" || true
                sleep 5
                if kill -0 "$pid" 2>/dev/null; then
                    log "ng still running; stopping the build process tree."
                    kill_tree "$pid"
                fi
            fi
            break
        fi
        sleep 2
    done
    wait "$pid" || code=$?
    wait "$tail_pid" 2>/dev/null || true
    (( code == 0 )) || die "ng build failed (exit $code). See $build_log"
    log "Angular build complete."
}

deploy_ui() {
    log "----- UI deployment started -----"
    require_cmd node; require_cmd npm; require_cmd rsync
    [[ -d "$FRONTEND_DIR" ]] || die "Frontend directory missing: $FRONTEND_DIR"
    priv mkdir -p "$RELEASES_DIR"
    migrate_legacy_current

    cd "$FRONTEND_DIR"
    log "Installing frontend dependencies (npm ci)..."
    as_builder npm ci --no-audit --no-fund
    build_ui

    local dist_dir="$FRONTEND_DIR/dist/proveyu-frontend/browser"
    [[ -f "$dist_dir/index.html" ]] || die "Build output missing: $dist_dir/index.html"

    local release="$RELEASES_DIR/$TIMESTAMP" previous
    previous="$(live_release)"
    priv rsync -a --delete --chmod=D755,F644 "$dist_dir/" "$release/"
    [[ -f "$release/index.html" ]] || die "Release is missing index.html: $release"
    log "Release prepared: $release"

    priv nginx -t || die "Nginx config test failed; live site left unchanged."
    switch_current "$release"
    priv systemctl reload nginx

    if ! health_check "$UI_URL" "$UI_HEALTH_ATTEMPTS" "$UI_HEALTH_DELAY" || ! ui_serves_release "$release"; then
        if [[ -n "$previous" && -d "$previous" && "$previous" != "$release" ]]; then
            warn "UI check failed; switching back to $previous"
            switch_current "$previous"
            priv systemctl reload nginx || true
        fi
        die "UI deployment failed verification."
    fi

    success "UI deployed: $release"
    prune_ui_releases
}

revert_ui() {
    log "----- UI revert started -----"
    local live target
    live="$(live_release)"
    target="$(find "$RELEASES_DIR" -mindepth 1 -maxdepth 1 -type d | sort -r |
        awk -v live="$live" 'found && $0 != live { print; exit } $0 == live { found = 1 }')"
    [[ -n "$target" && -f "$target/index.html" ]] || die "No older UI release found before $live"
    switch_current "$target"
    priv systemctl reload nginx
    health_check "$UI_URL" "$UI_HEALTH_ATTEMPTS" "$UI_HEALTH_DELAY" || die "UI health check failed after revert."
    success "UI reverted to $target (run --revert-ui again to go back further)"
}

# ================= Backend =================
# The container must run the host JAR from $APP_DIR via a bind mount.

latest_backend_backup() {
    find "$BACKUP_DIR" -mindepth 2 -maxdepth 2 -type f -name "$BACKEND_JAR_NAME" ! -path '*-reverted/*' -printf '%h\n' | sort | tail -n 1
}

backup_backend_jar() {
    local src="$APP_DIR/$BACKEND_JAR_NAME" dest="$BACKUP_DIR/$TIMESTAMP"
    if [[ -f "$src" ]]; then
        mkdir -p "$dest"
        cp -a -- "$src" "$dest/$BACKEND_JAR_NAME"
        log "Saved backend JAR backup: $dest" >&2
        echo "$dest"
    fi
}

restart_backend() {
    priv docker restart "$CONTAINER_NAME" >/dev/null
    health_check "$BACKEND_HEALTH_URL" "$BACKEND_HEALTH_ATTEMPTS" "$BACKEND_HEALTH_DELAY"
}

prune_backend_backups() {
    find "$BACKUP_DIR" -mindepth 1 -maxdepth 1 -type d | sort -r | tail -n +$((KEEP_BACKEND_BACKUPS + 1)) |
        while IFS= read -r dir; do log "Removing old backend backup: $dir"; rm -rf -- "$dir"; done
}

deploy_backend() {
    log "----- Backend deployment started -----"
    require_cmd mvn; require_cmd docker
    [[ -d "$BACKEND_DIR" ]] || die "Backend directory missing: $BACKEND_DIR"
    priv docker container inspect "$CONTAINER_NAME" >/dev/null 2>&1 || die "Container '$CONTAINER_NAME' does not exist"

    cd "$BACKEND_DIR"
    as_builder mvn -q clean package -DskipTests
    local built_jar
    built_jar="$(find "$BACKEND_DIR/target" -maxdepth 1 -type f -name '*.jar' \
        ! -name '*.original' ! -name '*-sources.jar' ! -name '*-javadoc.jar' | sort | head -n 1)"
    [[ -n "$built_jar" ]] || die "No packaged JAR found in $BACKEND_DIR/target"

    mkdir -p "$APP_DIR" "$BACKUP_DIR"
    local backup live_jar="$APP_DIR/$BACKEND_JAR_NAME"
    backup="$(backup_backend_jar | tail -n 1 || true)"
    install -m 0644 "$built_jar" "$APP_DIR/.$BACKEND_JAR_NAME.tmp"
    mv -f -- "$APP_DIR/.$BACKEND_JAR_NAME.tmp" "$live_jar"

    log "Restarting container $CONTAINER_NAME..."
    if ! restart_backend; then
        if [[ -n "$backup" && -f "$backup/$BACKEND_JAR_NAME" ]]; then
            warn "Backend unhealthy; restoring $backup"
            cp -a -- "$backup/$BACKEND_JAR_NAME" "$live_jar"
            restart_backend || warn "Previous JAR is also unhealthy. Check: docker logs $CONTAINER_NAME"
        fi
        die "Backend deployment failed. Check: docker logs --tail 100 $CONTAINER_NAME"
    fi

    success "Backend deployed."
    prune_backend_backups
}

revert_backend() {
    log "----- Backend revert started -----"
    require_cmd docker
    local target
    target="$(latest_backend_backup || true)"
    [[ -n "$target" ]] || die "No backend JAR backup found."
    cp -a -- "$target/$BACKEND_JAR_NAME" "$APP_DIR/.$BACKEND_JAR_NAME.tmp"
    mv -f -- "$APP_DIR/.$BACKEND_JAR_NAME.tmp" "$APP_DIR/$BACKEND_JAR_NAME"
    # Consume this backup so the next revert goes one step further back.
    mv -- "$target" "$target-reverted"
    restart_backend || die "Backend unhealthy after revert. Check: docker logs --tail 100 $CONTAINER_NAME"
    success "Backend reverted to JAR from $target"
}

status() {
    echo "UI live release : $(live_release || echo none)"
    echo "UI releases     :"; find "$RELEASES_DIR" -mindepth 1 -maxdepth 1 -type d 2>/dev/null | sort -r | sed 's/^/  /'
    echo "Backend JAR     : $(stat -c '%y' "$APP_DIR/$BACKEND_JAR_NAME" 2>/dev/null || echo missing)"
    echo "Backend backups :"; find "$BACKUP_DIR" -mindepth 1 -maxdepth 1 -type d 2>/dev/null | sort -r | sed 's/^/  /'
    echo "Code            : $(cd "$PROJECT_DIR" && as_builder git log -1 --format='%h %s (%cr)')"
}

usage() {
    sed -n '2,8p' "$0" | sed 's/^# \{0,1\}//'
    exit 2
}

main() {
    require_cmd flock; require_cmd curl; require_cmd rsync; require_cmd git
    [[ -d "$PROJECT_DIR" ]] || die "Project directory missing: $PROJECT_DIR"
    find "$LOG_DIR" -name 'deploy-*.log' -mtime +"$KEEP_LOGS_DAYS" -delete 2>/dev/null || true

    local action="" pull=0 arg
    for arg in "$@"; do
        case "$arg" in
            --pull) pull=1 ;;
            --all|--ui|--backend|--revert-ui|--revert-backend|--status) action="$arg" ;;
            *) usage ;;
        esac
    done
    [[ -n "$action" ]] || usage
    [[ "$action" == "--status" ]] && { status; exit 0; }

    acquire_lock
    [[ "$action" == "--all" ]] && pull=1
    (( pull )) && git_pull

    case "$action" in
        --all)            deploy_backend; deploy_ui ;;
        --ui)             deploy_ui ;;
        --backend)        deploy_backend ;;
        --revert-ui)      revert_ui ;;
        --revert-backend) revert_backend ;;
    esac
    success "Done. Log: $DEPLOY_LOG"
}
main "$@"
