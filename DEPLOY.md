# Telegram Store Bot 生产部署与运维完整手册

本文档提供 **Telegram Store Bot** 基于 **GitHub Actions + GitHub Container Registry (GHCR) + Docker Compose** 的完整生产部署、HTTPS 反向代理、Telegram Webhook 接入、平滑升级与备份运维指南。

---

## 一、部署架构与 CI/CD 流水线概览

```mermaid
flowchart LR
    Dev["本地开发机 git push main"] --> GHA["GitHub Actions 构建多架构镜像"]
    GHA --> GHCR["GHCR 镜像仓库 ghcr.io/stanxu-symple/telegramstorebot:latest"]
    GHCR --> Server["生产服务器 Docker Compose 拉取运行"]
    Server --> Volume["宿主机持久化卷 /root/telegramStoreBot/data"]
    Nginx["Nginx HTTPS 443 反向代理"] --> Server
    TG["Telegram 官方服务器 Webhook"] --> Nginx
```

### 核心约定
- **运行环境**：容器内置 `eclipse-temurin:17-jre`，无需在宿主机安装 JDK 或 Maven。
- **单实例有状态架构**：使用嵌入式 **SQLite（WAL 模式）**，连接池固定为单连接（`maximum-pool-size: 1`），**严禁**将同一个 `store.db` 同时挂载给多个容器副本并发读写。
- **零侵入目录隔离**：所有编排文件、环境变量、SQLite 数据库与滚动日志均收敛在单一独立目录（如 `/root/telegramStoreBot`）下，不污染宿主机其它目录。

---

## 二、标准部署参数与目录结构约定

> [!IMPORTANT]
> **初始管理员密码仅在数据库首次建库（`admin_user` 表为空）时读取一次并写入 SQLite**。请首次登录管理后台后立即在后台修改密码；后续仅修改 `.env` 中的 `ADMIN_PASSWORD` 不会覆盖数据库中已存在的密码。

| 配置项 | 推荐值 / 路径 | 说明 |
| :--- | :--- | :--- |
| **容器镜像** | `ghcr.io/stanxu-symple/telegramstorebot:latest` | 由 `main` 分支 GitHub Actions 自动构建（支持 `amd64` / `arm64`） |
| **容器名称** | `telegram-store-bot` | 配置 `restart: unless-stopped` 与容器内建 `HEALTHCHECK` |
| **端口映射** | `0.0.0.0:${HOST_PORT:-18081} -> 8080/tcp` | 可按宿主机空闲端口在 `.env` 中自由调整 `HOST_PORT` |
| **独立工作目录** | `/root/telegramStoreBot` | 存放 `docker-compose.yml`、`.env`、`data/` |
| **编排与环境文件** | `/root/telegramStoreBot/docker-compose.yml`<br>`/root/telegramStoreBot/.env`（权限 `600`） | 控制端口、时区、初始账号与 JVM 内存上限（`-Xms64m -Xmx256m`） |
| **SQLite 数据库** | `/root/telegramStoreBot/data/sqlite/store.db` | 自动生成 `store.db-wal` 与 `store.db-shm` |
| **运行日志目录** | `/root/telegramStoreBot/data/logs/` | 包含 `app.log`（全量滚动日志）与 `error.log`（错误日志） |
| **管理后台入口** | `http://<服务器IP>:<HOST_PORT>/admin` | 未登录时自动跳转 `/login`，生产环境建议经 HTTPS 域名反代访问 |
| **健康检查接口** | `http://127.0.0.1:<HOST_PORT>/actuator/health` | 正常返回 `{"status":"UP"}` |
| **初始管理员账号** | `admin`（由 `ADMIN_USERNAME` 指定） | 首次启动自动创建 |
| **初始管理员密码** | `<由 .env 中 ADMIN_PASSWORD 指定的高强度密码>` | 严禁将真实密码提交至代码仓库；首次登录后请立即在后台修改 |

---

## 三、GitHub Actions 镜像构建与发布说明

项目包含两条自动化工作流：

1. **CI 测试与构建校验（`.github/workflows/ci.yml`）**
   - 推送至 `main` 或发起 PR 时触发，自动执行 `mvn -B clean verify` 单元测试/集成测试并验证 Docker 构建。
2. **GHCR 多架构镜像发布（`.github/workflows/docker-publish.yml`）**
   - **日常分支发布（推荐，无需打 Tag）**：直接 `git push origin main`，流水线自动构建 `linux/amd64` 与 `linux/arm64` 镜像并推送以下标签：
     - `ghcr.io/stanxu-symple/telegramstorebot:latest`
     - `ghcr.io/stanxu-symple/telegramstorebot:main`
     - `ghcr.io/stanxu-symple/telegramstorebot:sha-<7位CommitHash>`（用于精准版本回滚）
   - **手动触发**：在 GitHub 仓库页面进入 **Actions -> Docker Publish (GHCR) -> Run workflow**，可按需填入自定义标签。

> [!TIP]
> 若迁移至私有仓库导致服务器拉取 GHCR 镜像提示 `unauthorized`，可在 GitHub 个人主页 **Packages -> telegramstorebot -> Package settings** 中将可见性改为 **Public**，或在服务器上使用具备 `read:packages` 权限的 GitHub Classic PAT 执行一次 `docker login ghcr.io -u <GitHub用户名>`。

---

## 四、在任意新服务器从零部署步骤

### 方式一：Docker Compose 独立目录部署（生产推荐）

#### 1. 创建隔离目录结构

```bash
mkdir -p /root/telegramStoreBot/data/sqlite /root/telegramStoreBot/data/logs
cd /root/telegramStoreBot
```

#### 2. 创建环境变量文件 `.env`

```bash
cat > /root/telegramStoreBot/.env <<'EOF'
# Telegram Store Bot 生产环境变量配置
TZ=Asia/Shanghai
HOST_PORT=18081
ADMIN_USERNAME=admin
ADMIN_PASSWORD=请替换为高强度随机密码
JAVA_OPTS=-Xms64m -Xmx256m
EOF

chmod 600 /root/telegramStoreBot/.env
```

#### 3. 创建生产编排文件 `docker-compose.yml`

```bash
cat > /root/telegramStoreBot/docker-compose.yml <<'EOF'
# Telegram Store Bot 生产环境容器编排配置（基于 GitHub Actions 发布的 GHCR 镜像）
services:
  telegram-store-bot:
    image: ghcr.io/stanxu-symple/telegramstorebot:latest
    container_name: telegram-store-bot
    restart: unless-stopped
    ports:
      - "${HOST_PORT:-18081}:8080"
    environment:
      TZ: ${TZ:-Asia/Shanghai}
      APP_DATA_DIR: /app/data
      SERVER_PORT: 8080
      ADMIN_USERNAME: ${ADMIN_USERNAME:-admin}
      ADMIN_PASSWORD: ${ADMIN_PASSWORD}
      JAVA_OPTS: ${JAVA_OPTS:--Xms64m -Xmx256m}
    volumes:
      - ./data:/app/data
    healthcheck:
      test: ["CMD-SHELL", "curl -fsS http://127.0.0.1:8080/actuator/health || exit 1"]
      interval: 30s
      timeout: 5s
      start_period: 25s
      retries: 3
EOF
```

#### 4. 拉取镜像并启动服务

```bash
docker compose --project-directory /root/telegramStoreBot pull
docker compose --project-directory /root/telegramStoreBot up -d
```

#### 5. 验证启动状态

```bash
# 查看容器运行及 (healthy) 状态
docker ps --filter name=telegram-store-bot

# 验证健康检查接口
curl -fsS http://127.0.0.1:18081/actuator/health
```

---

### 方式二：单条 `docker run` 快速部署（可选）

如果习惯使用纯 `docker run` 命令管理容器，可直接执行：

```bash
mkdir -p ~/telegramStoreBot/data/sqlite ~/telegramStoreBot/data/logs

docker pull ghcr.io/stanxu-symple/telegramstorebot:latest \
  && docker rm -f telegram-store-bot 2>/dev/null || true \
  && docker run -d \
  --name telegram-store-bot \
  -p 18081:8080 \
  -e TZ=Asia/Shanghai \
  -e ADMIN_USERNAME=admin \
  -e ADMIN_PASSWORD='请替换为高强度随机密码' \
  -e JAVA_OPTS='-Xms64m -Xmx256m' \
  -v ~/telegramStoreBot/data:/app/data \
  --restart unless-stopped \
  ghcr.io/stanxu-symple/telegramstorebot:latest
```

---

## 五、配置 Nginx HTTPS 反向代理与接入 Telegram Webhook

> [!WARNING]
> Telegram Bot Webhook 官方强制要求使用 **公网有效 HTTPS 域名**（端口仅支持 `443`、`80`、`88`、`8443`，且不支持自签名证书裸配）。若仅使用 `http://IP:18081`，管理后台可正常访问，但 Telegram 无法推送 Webhook 消息。

### 1. Nginx 反向代理配置示例

在服务器现有的 Nginx 配置目录中为新子域名（例如 `shop.yourdomain.com`）新增站点配置，反代至本机 `127.0.0.1:18081`：

```nginx
server {
    listen 80;
    listen [::]:80;
    server_name shop.yourdomain.com;
    return 301 https://$host$request_uri;
}

server {
    listen 443 ssl http2;
    listen [::]:443 ssl http2;
    server_name shop.yourdomain.com;

    ssl_certificate     /path/to/fullchain.pem;
    ssl_certificate_key /path/to/privkey.pem;

    client_max_body_size 10m;

    location / {
        proxy_pass http://127.0.0.1:18081;
        proxy_http_version 1.1;

        # 透传真实客户端 IP 与 HTTPS 协议头（Spring Boot 已开启 forward-headers-strategy: native）
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;

        # 关键：必须透传 Telegram Webhook 密钥校验头，否则 Webhook 验签将返回 401/403
        proxy_set_header X-Telegram-Bot-Api-Secret-Token $http_x_telegram_bot_api_secret_token;

        proxy_connect_timeout 30s;
        proxy_read_timeout 60s;
    }
}
```

> [!TIP]
> 配置完 HTTPS 反向代理后，可将 `/root/telegramStoreBot/docker-compose.yml` 中的端口映射收紧为 `"127.0.0.1:${HOST_PORT:-18081}:8080"`，仅允许本机 Nginx 访问容器端口，进一步提升安全性。

### 2. 登录后台热配置并一键注册 Webhook

本项目支持 **Bot Token、Webhook、代理与支付参数全量后台热更新**，无需重启容器：

1. 浏览器访问 `https://shop.yourdomain.com/admin`（或临时通过 `http://<服务器IP>:18081/admin`），使用管理员账号密码登录。
2. 先修改默认管理员密码，确保后台安全。
3. 进入左侧菜单 **Bot 与支付配置**：
   - **Bot Token**：填入从 `@BotFather` 获取的 Token。
   - **Bot 用户名**：填入机器人用户名（不含 `@`，用于生成邀请链接）。
   - **Webhook 公网地址**：填入完整路径 `https://shop.yourdomain.com/api/telegram/webhook`。
   - **Webhook Secret Token**：填入一段随机密钥字符串（或保留系统自动生成值），用于校验 `X-Telegram-Bot-Api-Secret-Token`。
   - **HTTP 代理（可选）**：海外服务器直连 `api.telegram.org` 保持关闭即可；若部署在受限网络可开启并填写代理主机与端口。
4. 点击 **保存 Bot 与商城配置**，随后点击页面右上角 **同步注册 Webhook**。
5. 向你的 Telegram 机器人发送 `/start`，若弹出商城个人卡片与九宫格主菜单即表示全链路打通。

---

## 六、日常运维、版本升级、回滚与数据备份

### 1. 日常发版与一键平滑升级

当本地修改代码并推送到 `main` 分支后：

```bash
# 1. 本地推送代码，等待 GitHub Actions (Docker Publish) 运行完成（约 1~2 分钟）
git push origin main

# 2. 在本地一键远程触发目标服务器拉取最新镜像并滚动重建容器（数据卷自动保留）
ssh <your-server> "docker compose --project-directory /root/telegramStoreBot pull && docker compose --project-directory /root/telegramStoreBot up -d && docker image prune -f"
```

### 2. 快速版本回滚

若新版本出现预期外问题，可将 `/root/telegramStoreBot/docker-compose.yml` 中的镜像标签锁定为历史 Commit 对应的 `sha-<7位哈希>` 标签（可在 GitHub Packages 页面查看）：

```yaml
image: ghcr.io/stanxu-symple/telegramstorebot:sha-<7位CommitHash>
```

随后执行：

```bash
ssh <your-server> "docker compose --project-directory /root/telegramStoreBot up -d"
```

### 3. 查看日志与运行诊断

```bash
# 实时查看容器控制台日志
ssh <your-server> "docker logs -f --tail 100 telegram-store-bot"

# 查看持久化错误日志
ssh <your-server> "tail -n 100 /root/telegramStoreBot/data/logs/error.log"
```

### 4. SQLite 数据库安全备份与恢复

> [!CAUTION]
> 数据库开启了 `journal_mode=WAL`，运行期间最新事务可能暂存在 `store.db-wal` 中。**切勿在容器运行中仅单独复制 `store.db` 一个文件**，否则可能导致备份文件丢失近期数据或损坏。

- **方式 A：停机一致性整包备份（最稳妥，停机仅数秒）**
  ```bash
  ssh <your-server> "docker compose --project-directory /root/telegramStoreBot stop \
    && tar -czf /root/telegramStoreBot/backup-$(date +%Y%m%d-%H%M%S).tar.gz -C /root/telegramStoreBot data \
    && docker compose --project-directory /root/telegramStoreBot start"
  ```
- **方式 B：若宿主机安装了 `sqlite3`，可执行在线热备份（零停机）**
  ```bash
  ssh <your-server> "sqlite3 /root/telegramStoreBot/data/sqlite/store.db \".backup '/root/telegramStoreBot/store-backup.db'\""
  ```

---

## 七、常见故障排查（Troubleshooting）

1. **启动时报 `Bind for 0.0.0.0:xxxx failed: port is already allocated`**
   - 说明宿主机端口已被其它服务占用。执行 `ss -tulnp` 确认空闲端口后，修改 `/root/telegramStoreBot/.env` 中的 `HOST_PORT` 并重新执行 `docker compose up -d`。
2. **修改了 `.env` 中的 `ADMIN_PASSWORD` 重启后新密码仍不生效**
   - `AdminAccountService` 仅在 `admin_user` 表记录数为 `0` 时使用环境变量初始化默认管理员。若忘记密码且需强制重置，可停止容器后删除 `admin_user` 表对应记录（重启后将按 `.env` 自动重建默认管理员）。
3. **Telegram 发送 `/start` 无任何响应**
   - 在后台「Bot 与支付配置」查看 Webhook 状态（`getWebhookInfo`）是否有 `last_error_message`；
   - 检查域名 HTTPS 证书链是否为完整 `fullchain.pem`（Telegram 不信任缺失中间证书的站点）；
   - 检查 Nginx 是否拦截或丢弃了 `X-Telegram-Bot-Api-Secret-Token` 请求头（注意 Nginx 默认 `underscores_in_headers` 对连字符 `-` 正常放行，切勿配置清空所有请求头的规则）。
4. **日志出现 `SQLITE_BUSY` 锁超时**
   - 检查是否误启动了第二个容器同时挂载了 `/root/telegramStoreBot/data`，确保宿主机上仅有一个 `telegram-store-bot` 实例访问该 SQLite 文件。
