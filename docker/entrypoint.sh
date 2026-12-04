#!/usr/bin/env bash
# 单容器内 Spring Boot（127.0.0.1 内部端口）+ 双端口 Nginx 协同启动与优雅停机脚本
set -euo pipefail

export SHOP_LISTEN_PORT="${SHOP_LISTEN_PORT:-8080}"
export ADMIN_LISTEN_PORT="${ADMIN_LISTEN_PORT:-8081}"
export BACKEND_INTERNAL_PORT="${BACKEND_INTERNAL_PORT:-18080}"
export APP_DATA_DIR="${APP_DATA_DIR:-/app/data}"

mkdir -p "${APP_DATA_DIR}/sqlite" "${APP_DATA_DIR}/logs" /run/nginx

# 渲染双端口 Nginx 配置并做语法预检
envsubst '${SHOP_LISTEN_PORT} ${ADMIN_LISTEN_PORT} ${BACKEND_INTERNAL_PORT}' \
    < /etc/nginx/templates/nginx.conf.template \
    > /etc/nginx/nginx.conf
nginx -t

JAVA_PID=""
NGINX_PID=""

shutdown_gracefully() {
    trap - SIGTERM SIGINT
    if [ -n "${NGINX_PID}" ] && kill -0 "${NGINX_PID}" 2>/dev/null; then
        nginx -s quit 2>/dev/null || kill -TERM "${NGINX_PID}" 2>/dev/null || true
    fi
    if [ -n "${JAVA_PID}" ] && kill -0 "${JAVA_PID}" 2>/dev/null; then
        # 优雅通知 Spring Boot 关闭并刷盘 SQLite WAL
        kill -TERM "${JAVA_PID}" 2>/dev/null || true
        wait "${JAVA_PID}" 2>/dev/null || true
    fi
    if [ -n "${NGINX_PID}" ]; then
        wait "${NGINX_PID}" 2>/dev/null || true
    fi
    exit 0
}

trap shutdown_gracefully SIGTERM SIGINT

# 启动内部 Spring Boot 服务（仅绑定容器回环地址 127.0.0.1，禁止外部绕过 Nginx 直连）
# shellcheck disable=SC2086
java ${JAVA_OPTS:-} -jar /app/app.jar \
    --server.address=127.0.0.1 \
    --server.port="${BACKEND_INTERNAL_PORT}" &
JAVA_PID=$!

# 启动前台模式双端口 Nginx
nginx -g 'daemon off;' &
NGINX_PID=$!

# 任一核心进程异常退出时主动回收另一进程并返回失败码，交由 Docker 重启策略接管
wait -n "${JAVA_PID}" "${NGINX_PID}"
EXIT_CODE=$?
shutdown_gracefully || true
exit "${EXIT_CODE}"
