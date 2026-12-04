# syntax=docker/dockerfile:1.7

# 阶段一：构建 Vue 3 前台商城静态产物（纯静态文件跨平台通用，在构建机原生架构编译加速）
FROM --platform=$BUILDPLATFORM node:20-alpine AS frontend-builder
WORKDIR /frontend
COPY frontend-shop/package*.json ./
RUN npm install --no-audit --no-fund
COPY frontend-shop/ ./
RUN npm run build

# 阶段二：在构建机原生架构上使用 Maven 与 JDK 17 编译打包 Spring Boot 后端
FROM --platform=$BUILDPLATFORM maven:3.9.9-eclipse-temurin-17 AS backend-builder
WORKDIR /build
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B clean package -DskipTests

# 阶段三：基于官方 JRE 17 构建单容器双端口运行时镜像（内嵌 Nginx 动静分离与端口隔离）
FROM eclipse-temurin:17-jre
WORKDIR /app

# 安装轻量 Nginx、curl 健康探针与 envsubst 模板变量注入工具，并清理 apt 缓存
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl nginx gettext-base \
    && rm -rf /var/lib/apt/lists/* /etc/nginx/sites-enabled/default \
    && mkdir -p /etc/nginx/templates /app/web-shop /app/data/sqlite /app/data/logs

# 默认时区、持久化数据卷路径、双监听端口与内部后端端口参数
ENV TZ=Asia/Shanghai \
    APP_DATA_DIR=/app/data \
    SHOP_LISTEN_PORT=8080 \
    ADMIN_LISTEN_PORT=8081 \
    BACKEND_INTERNAL_PORT=18080 \
    JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0"

# 复制 Vue 商城静态构建产物、Spring Boot JAR 与 Nginx/启动守护配置
COPY --from=frontend-builder /frontend/dist /app/web-shop
COPY --from=backend-builder /build/target/telegram-store-bot-*.jar /app/app.jar
COPY docker/nginx.conf.template /etc/nginx/templates/nginx.conf.template
COPY docker/entrypoint.sh /app/entrypoint.sh
RUN chmod +x /app/entrypoint.sh

# 8080：Web 前台商城端口；8081：管理后台 + Webhook/支付回调端口
EXPOSE 8080 8081

# 声明持久化数据卷，确保 SQLite 数据库与滚动日志绝不落入容器临时层
VOLUME ["/app/data"]

# 同时探测两个 Nginx 端口到内部 Spring Boot 的连通性与健康状态
HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 \
    CMD curl -fsS "http://127.0.0.1:${SHOP_LISTEN_PORT:-8080}/actuator/health" >/dev/null \
     && curl -fsS "http://127.0.0.1:${ADMIN_LISTEN_PORT:-8081}/actuator/health" >/dev/null || exit 1

ENTRYPOINT ["/app/entrypoint.sh"]
