# syntax=docker/dockerfile:1.7

# 阶段一：在宿主机原生架构上使用 Maven 与 JDK 17 编译打包（Java 字节码跨架构通用，避免 QEMU 模拟编译耗时）
FROM --platform=$BUILDPLATFORM maven:3.9.9-eclipse-temurin-17 AS builder
WORKDIR /build

# 预拉取依赖以利用 Docker 层缓存加速后续构建
COPY pom.xml .
RUN mvn -B dependency:go-offline

# 编译并生成可执行 Spring Boot Fat JAR
COPY src ./src
RUN mvn -B clean package -DskipTests

# 阶段二：基于官方 JRE 17 构建运行时镜像（支持 linux/amd64 与 linux/arm64）
FROM eclipse-temurin:17-jre
WORKDIR /app

# 默认时区、持久化数据卷路径、服务监听端口与容器 JVM 内存参数
ENV TZ=Asia/Shanghai \
    APP_DATA_DIR=/app/data \
    SERVER_PORT=8080 \
    JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0"

# 预创建 SQLite 数据库与日志持久化子目录
RUN mkdir -p /app/data/sqlite /app/data/logs

# 复制阶段一构建产物
COPY --from=builder /build/target/telegram-store-bot-*.jar /app/app.jar

EXPOSE 8080

# 声明持久化数据卷，确保数据库与日志不落入容器临时层
VOLUME ["/app/data"]

# 容器内建健康检查，同时支持 docker run 与 docker compose 自动探测服务就绪状态
HEALTHCHECK --interval=30s --timeout=5s --start-period=25s --retries=3 \
    CMD curl -fsS "http://127.0.0.1:${SERVER_PORT:-8080}/actuator/health" >/dev/null || exit 1

# 使用 exec 启动使 java 成为 PID 1，确保优雅接收 SIGTERM 关闭信号并刷盘 SQLite WAL
ENTRYPOINT ["sh", "-c", "exec java ${JAVA_OPTS} -jar /app/app.jar"]
