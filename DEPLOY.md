# Telegram Store Bot 生产部署与运维完整手册

本文档提供 **Telegram Store Bot** 基于 **`kejilion.sh` 应用市场脚本 + GitHub Actions + GitHub Container Registry (GHCR) + Docker Compose** 的完整生产部署、HTTPS 反向代理、Telegram Webhook 接入、平滑升级与备份运维指南。

---

## 一、部署架构与 CI/CD 流水线概览

```mermaid
flowchart LR
    Dev["本地开发机 git push main"] --> GHA["GitHub Actions 构建多架构镜像"]
    GHA --> GHCR["GHCR 镜像仓库与国内镜像源"]
    KJ["kejilion.sh telegramStoreBot"] --> Catalog["拉取 StanXu-symple/apps 配置"]
    Catalog --> Server["生产服务器自动编排运行"]
    GHCR --> Server
    Server --> Volume["自定义宿主机数据卷 TGSTORE_HOST_DATA_DIR -> /app/data"]
    Nginx["HTTPS 443 反向代理"] --> Server
    TG["Telegram 官方服务器 Webhook"] --> Nginx
```

### 核心约定
- **运行环境**：容器内置 `eclipse-temurin:17-jre`，无需在宿主机安装 JDK 或 Maven。
- **单实例有状态架构**：使用嵌入式 **SQLite（WAL 模式）**，连接池固定为单连接（`maximum-pool-size: 1`），**严禁**将同一个 `store.db` 同时挂载给多个容器副本并发读写。
- **灵活数据卷挂载与免提示升级**：首次通过 `kejilion.sh` 安装时支持交互式手动选择宿主机数据卷挂载目录（支持 `~/` 展开，默认 `/home/docker/telegramStoreBot/data`，亦可指定如 `/root/telegramStoreBot` 等独立目录）；所选路径持久化在 `/home/docker/telegramStoreBot/.env` 的 `TGSTORE_HOST_DATA_DIR` 中，后续更新时自动复用无需重复填写。

---

## 二、标准部署参数与目录结构约定

> [!IMPORTANT]
> **初始管理员密码仅在数据库首次建库（`admin_user` 表为空）时读取一次并写入 SQLite**。请首次登录管理后台后立即在后台修改密码；后续仅修改 `.env` 中的 `ADMIN_PASSWORD` 不会覆盖数据库中已存在的密码。
> **首次登录强制改密**：首次建库创建的管理员账号在第一次登录时必须先修改密码（不少于 12 位），改密前无法访问其他管理页面。
> **升级注意**：本次升级后，旧版本建库的管理员账号也会在下次登录时被强制要求改密（旧版本唯一的建号途径就是公开默认口令，须视为已泄露）。升级前请先备份 `store.db`；若忘记当前密码，可按本文档「七、常见故障排查」第 3 条重置。

| 配置项 | 推荐值 / 路径 | 说明 |
| :--- | :--- | :--- |
| **快捷启动指令** | `bash ~/kejilion.sh telegramStoreBot`（或 `k telegramStoreBot`） | 集成安装、更新、卸载、HTTPS 域名反代与端口防护 |
| **容器镜像（海外默认）** | `ghcr.io/stanxu-symple/telegramstorebot:latest` | 由 `main` 分支 GitHub Actions 自动构建（支持 `amd64` / `arm64`） |
| **容器镜像（CN 加速）** | `ghcr.nju.edu.cn/stanxu-symple/telegramstorebot:latest` | `CN` 环境自动启用南大 GHCR 镜像源，失败时自动回退 `ghcr.io` |
| **容器名称** | `telegram-store-bot` | 配置 `restart: unless-stopped` 与容器内建 `HEALTHCHECK` |
| **端口映射** | `0.0.0.0:${HOST_PORT:-18081} -> 8080/tcp` | 安装时可自定义端口，端口号持久化在 `/home/docker/telegram-store-bot_port.conf` 与 `.env` |
| **应用工作目录** | `/home/docker/telegramStoreBot` | 存放项目编排文件、`docker-compose.yml` 与 `.env` |
| **宿主机数据卷目录** | `${TGSTORE_HOST_DATA_DIR}`（默认 `/home/docker/telegramStoreBot/data`） | 首次安装时可自由指定任意宿主机子目录（如 `/root/telegramStoreBot`）挂载至容器 `/app/data` |
| **环境变量文件** | `/home/docker/telegramStoreBot/.env`（权限 `600`） | 持久化镜像源、端口、`TGSTORE_HOST_DATA_DIR`、初始账号密码、`SECRET_ENCRYPTION_KEY` 与 JVM 参数 |
| **密钥加密** | `SECRET_ENCRYPTION_KEY`（`.env` 中设置） | 数据库密钥类配置的加密密钥（32 字节 Base64，`kejilion.sh` 首次安装时自动生成并持久化）。切勿提交到代码仓库；丢失后已加密的配置将无法解密，须与数据库备份一并妥善保管。 |
| **演示目录种子** | `SEED_DEMO_CATALOGUE=false`（默认关闭） | 设为 `true` 时，启动时若商品目录为空则写入一份 Jk Digital 风格的演示目录（17 个演示商品，USD 演示价，卡密均为 `TEST-STUB-` 测试数据）。仅用于演示/测试环境，生产环境保持关闭；关闭开关不会删除已播种的数据，需在后台手动删除。 |
| **SQLite 数据库** | `${TGSTORE_HOST_DATA_DIR}/sqlite/store.db` | 自动生成 `store.db-wal` 与 `store.db-shm` |
| **运行日志目录** | `${TGSTORE_HOST_DATA_DIR}/logs/` | 包含 `app.log`（全量滚动日志）与 `error.log`（错误日志） |
| **管理后台入口** | `http://<服务器IP>:<HOST_PORT>/admin` | 未登录时自动跳转 `/login`，生产环境建议经 HTTPS 域名反代访问 |
| **健康检查接口** | `http://127.0.0.1:<HOST_PORT>/actuator/health` | 正常返回 `{"status":"UP"}` |
| **初始管理员账号** | 由 `ADMIN_USERNAME` 指定（必填，无默认值） | 首次启动自动创建，首次登录强制改密 |
| **初始管理员密码** | `<安装时输入或自动生成的 16 位随机密码>` | 不少于 12 位；严禁将真实密码提交至代码仓库；首次登录后请立即在后台修改 |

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

### 方式一：基于 `kejilion.sh` 一键脚本部署（生产首选推荐）

本项目已入驻定制版 `kejilion.sh`（`StanXu-symple/sh` 与 `StanXu-symple/apps` 的 `stanxu` 分支），自动处理国内/海外网络加速、Docker 环境初始化、端口冲突检测、密码随机生成、镜像源回退与生命周期管理。

#### 1. 下载并安装定制版 `kejilion.sh` 启动脚本

- **海外服务器（直连 GitHub，推荐生产环境）**：
  ```bash
  curl -fsSL -o ~/kejilion.sh https://raw.githubusercontent.com/StanXu-symple/sh/stanxu/kejilion.sh
  chmod +x ~/kejilion.sh && cp -f ~/kejilion.sh /usr/local/bin/k 2>/dev/null || true
  ```
- **中国大陆服务器（CN 环境，经 `gh.kejilion.pro` 加速）**：
  ```bash
  curl -fsSL -o ~/kejilion.sh https://gh.kejilion.pro/raw.githubusercontent.com/StanXu-symple/sh/stanxu/cn/kejilion.sh
  chmod +x ~/kejilion.sh && cp -f ~/kejilion.sh /usr/local/bin/k 2>/dev/null || true
  ```

> [!NOTE]
> 若目标服务器此前运行过官方原版 `kejilion.sh`，定制版脚本在首次进入应用市场时会自动检测未修改的旧版 `~/apps` 仓库并无感切换至 `StanXu-symple/apps`（`stanxu` 分支），不会影响已安装的 `CLIProxyAPI`、`sub2api` 等历史应用。

#### 2. 启动 `telegramStoreBot` 专属管理菜单并安装

```bash
bash ~/kejilion.sh telegramStoreBot
# 首次运行后脚本会自动注册全局快捷命令 k，后续也可直接执行：
# k telegramStoreBot
# 或：bash ~/kejilion.sh app telegramStoreBot
```

按终端提示依次操作：
1. 选择当前网络环境（大陆服务器选 `1. CN`，海外服务器直接回车 `default`）。
2. 在应用管理菜单输入 `1`（**安装**）。
3. 输入对外服务端口（直接回车默认使用 `18081`，若被占用脚本会自动提示更换）。
4. **选择宿主机数据卷挂载目录**：直接回车使用默认路径 `/home/docker/telegramStoreBot/data`，或手动输入任意宿主机独立子目录（支持 `~/` 展开，例如 `/root/telegramStoreBot`）。后续执行 `2. 更新` 时将自动从 `.env` 复用该目录，无需再次填写。
5. 输入初始管理员账号（回车默认 `admin`）与初始管理员密码（至少 12 位，直接回车将自动生成 24 位高强度随机密码并连同 32 字节 Base64 `SECRET_ENCRYPTION_KEY` 写入 `/home/docker/telegramStoreBot/.env`）。
6. 等待镜像拉取与容器启动完成，终端将输出管理后台地址与初始登录信息。

#### 3. 非交互式自动化部署（适用于 SSH 远程一键下发 / CI 脚本）

无需进入交互式菜单，可通过环境变量直接完成安装、更新或卸载：

```bash
# 非交互式一键安装（默认挂载 /home/docker/telegramStoreBot/data，自动生成随机管理员密码与 SECRET_ENCRYPTION_KEY）
KJ_APP_NONINTERACTIVE=1 KJ_APP_ACTION=install KJ_APP_PORT=18081 bash ~/kejilion.sh telegramStoreBot

# 非交互式安装并指定自定义宿主机数据卷目录（如 /root/telegramStoreBot）
KJ_APP_NONINTERACTIVE=1 KJ_APP_ACTION=install KJ_APP_PORT=18081 \
  KJ_TGSTORE_HOST_DATA_DIR=/root/telegramStoreBot bash ~/kejilion.sh telegramStoreBot

# 非交互式一键平滑升级（自动保留已绑定的数据卷目录、端口、管理员密码与 SECRET_ENCRYPTION_KEY）
KJ_APP_NONINTERACTIVE=1 KJ_APP_ACTION=update bash ~/kejilion.sh telegramStoreBot

# 非交互式完整卸载（若数据卷位于 /home/docker/telegramStoreBot 之外，将自动保留外部数据目录以防误删）
KJ_APP_NONINTERACTIVE=1 KJ_APP_ACTION=uninstall bash ~/kejilion.sh telegramStoreBot
```

支持的高级可选环境变量（按需传入）：

| 环境变量名 | 默认值 | 用途说明 |
| :--- | :--- | :--- |
| `KJ_TGSTORE_HOST_DATA_DIR` | `/home/docker/telegramStoreBot/data`（更新时读取 `.env`） | 显式指定或迁移宿主机数据卷挂载目录（须为绝对路径或 `~/` 开头子目录） |
| `KJ_TGSTORE_ADMIN_USERNAME` | `admin` | 指定首次建库时的初始管理员用户名 |
| `KJ_TGSTORE_ADMIN_PASSWORD` | 自动生成 24 位随机串 | 指定首次建库时的初始管理员密码（不少于 12 位，不含单引号与公开默认口令） |
| `KJ_TGSTORE_SECRET_ENCRYPTION_KEY` | 自动生成 32 字节 Base64 | 显式指定配置加密主密钥（迁移恢复备份时可传入原密钥） |
| `KJ_TGSTORE_IMAGE_REF` | 按环境自动选择 GHCR 源 | 显式覆盖容器镜像地址或固定历史 `sha-<Hash>` 标签 |
| `KJ_TGSTORE_JAVA_OPTS` | `-Xms64m -Xmx256m` | 自定义容器内 JVM 启动参数 |
| `KJ_TGSTORE_BUILD_FROM_SOURCE` | `0` | 设为 `1` 时跳过镜像拉取，直接在宿主机基于 `Dockerfile` 编译构建 |
| `KJ_APPS_SKIP_REFRESH` | `0` | 设为 `1` 时跳过 `~/apps` 远端 Git 刷新，直接使用本地已上传的 `~/apps/telegramStoreBot.conf` |

#### 4. 验证启动状态

```bash
# 查看容器运行及 (healthy) 状态
docker ps --filter name=telegram-store-bot

# 验证健康检查接口
curl -fsS http://127.0.0.1:18081/actuator/health
```

---

### 方式二：原生 Docker Compose 手动部署（无脚本环境备选）

若目标环境不使用 `kejilion.sh`，也可直接使用 Docker Compose 独立部署：

#### 1. 创建隔离目录与 `.env`

```bash
mkdir -p /home/docker/telegramStoreBot/data/sqlite /home/docker/telegramStoreBot/data/logs
cd /home/docker/telegramStoreBot

cat > /home/docker/telegramStoreBot/.env <<'EOF'
# Telegram Store Bot 生产环境变量配置
IMAGE_REF=ghcr.io/stanxu-symple/telegramstorebot:latest
TZ=Asia/Shanghai
HOST_PORT=18081
ADMIN_USERNAME=admin
ADMIN_PASSWORD='请替换为高强度随机密码'
# SECRET_ENCRYPTION_KEY：必填，32 字节 Base64（生成命令：openssl rand -base64 32），用于加密库中
# Bot Token / Webhook Secret / 支付密钥；未配置时应用拒绝启动。密钥丢失后已加密密钥无法读取，
# 首次升级到含密钥加密的版本前，请先按“六、4”备份 data/sqlite/store.db（含 WAL 文件）。
# SECRET_ENCRYPTION_KEY=<在此填入生成的 32 字节 Base64 密钥>
JAVA_OPTS='-Xms64m -Xmx256m'
EOF

chmod 600 /home/docker/telegramStoreBot/.env
```

#### 2. 创建生产编排文件 `docker-compose.yml` 并启动

```bash
cat > /home/docker/telegramStoreBot/docker-compose.yml <<'EOF'
# Telegram Store Bot 生产环境容器编排配置
services:
  telegram-store-bot:
    image: ${IMAGE_REF:-ghcr.io/stanxu-symple/telegramstorebot:latest}
    container_name: telegram-store-bot
    restart: unless-stopped
    ports:
      - "${HOST_PORT:-18081}:8080"
    environment:
      TZ: ${TZ:-Asia/Shanghai}
      APP_DATA_DIR: /app/data
      SERVER_PORT: 8080
      # Initial admin credentials (required, used once on first DB creation; an existing DB ignores them,
      # change the password in the admin UI instead). Put them in .env (mode 600); never commit a real password.
      # Compose errors out instead of starting if unset - never falls back to any default password.
      ADMIN_USERNAME: ${ADMIN_USERNAME:?ADMIN_USERNAME must be set in .env (initial admin username)}
      ADMIN_PASSWORD: ${ADMIN_PASSWORD:?ADMIN_PASSWORD must be set in .env (initial admin password)}
      # Secret-encryption master key: 32-byte Base64, env var only (generate: openssl rand -base64 32).
      # App refuses to start without it; never commit it, put it in a committed .env, or log it.
      # If lost, encrypted Bot Token / Webhook Secret / payment keys in the DB are unreadable
      # and must be re-entered in the admin UI; back up ./data before first upgrade.
      SECRET_ENCRYPTION_KEY: ${SECRET_ENCRYPTION_KEY:-}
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

docker compose --project-directory /home/docker/telegramStoreBot pull
docker compose --project-directory /home/docker/telegramStoreBot up -d
```

---

## 五、配置 HTTPS 反向代理与接入 Telegram Webhook

> [!WARNING]
> Telegram Bot Webhook 官方强制要求使用 **公网有效 HTTPS 域名**（端口仅支持 `443`、`80`、`88`、`8443`，且不支持自签名证书裸配）。若仅使用 `http://IP:18081`，管理后台可正常访问，但 Telegram 无法推送 Webhook 消息。

### 1. 配置 HTTPS 反向代理（二选一）

#### 方案 A：通过 `kejilion.sh` 菜单一键配置域名反代与 SSL 证书（推荐）

1. 将域名（如 `shop.yourdomain.com`）添加 `A` 记录解析至服务器公网 IP。
2. 执行 `bash ~/kejilion.sh telegramStoreBot` 进入管理菜单，输入 `5`（**添加域名访问**）。
3. 输入解析好的域名，脚本将自动申请 Let's Encrypt 证书并配置定期续签、生成 Nginx 反代至 `127.0.0.1:18081`，同时自动在防火墙拦截外部对容器端口的直连暴露。

#### 方案 B：使用自有 Nginx 手动配置反向代理

若服务器已有独立维护的 Nginx，可新增站点配置反代至本机 `127.0.0.1:18081`：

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

### 2. 登录后台热配置并一键注册 Webhook

本项目支持 **Bot Token、Webhook、代理与支付参数全量后台热更新**，无需重启容器：

1. 浏览器访问 `https://shop.yourdomain.com/admin`（或临时通过 `http://<服务器IP>:18081/admin`），使用管理员账号密码登录。
2. 先修改默认管理员密码，确保后台安全。
3. 进入左侧菜单 **Bot 与支付配置**：
   - **Bot Token**：填入从 `@BotFather` 获取的 Token。
   - **Bot 用户名**：填入机器人用户名（不含 `@`，用于生成邀请链接）。
   - **Webhook 公网地址**：填入完整路径 `https://shop.yourdomain.com/api/telegram/webhook`。
   - **Webhook Secret Token**：填入一段随机密钥字符串（或保留系统自动生成值），用于校验 `X-Telegram-Bot-Api-Secret-Token`。
   - **HTTP 代理（可选）**：海外服务器直连 `api.telegram.org` 保持关闭即可；若部署在中国大陆受限网络，需开启并填写可用的代理主机与端口以访问 `api.telegram.org`。
4. 点击 **保存 Bot 与商城配置**，随后点击页面右上角 **同步注册 Webhook**。
5. 向你的 Telegram 机器人发送 `/start`，若弹出商城个人卡片与九宫格主菜单即表示全链路打通。

---

## 六、日常运维、版本升级、回滚与数据备份

### 1. 日常发版与一键平滑升级

> [!CAUTION]
> **每次升级前务必先备份数据库（见第 4 小节）。密钥类配置的加密迁移是单向的：新版本写入的加密配置旧版本代码无法读取**——升级后若回滚到旧版本镜像，Bot Token、支付密钥等配置将失效，需重新在后台填写。备份文件与 `SECRET_ENCRYPTION_KEY` 须一并妥善保管（密钥丢失则备份中的加密配置也无法恢复）。

当业务代码修改并推送到 `main` 分支后：

```bash
# 1. 本地推送代码，等待 GitHub Actions (Docker Publish) 运行完成
git push origin main

# 2. 远程触发目标服务器通过 kejilion.sh 一键更新（自动拉取最新镜像并滚动重建，保留端口与数据卷）
ssh <your-server> "KJ_APP_NONINTERACTIVE=1 KJ_APP_ACTION=update bash ~/kejilion.sh telegramStoreBot && docker image prune -f"
```

（也可登录服务器执行 `bash ~/kejilion.sh telegramStoreBot` 后在菜单中输入 `2` 执行交互式更新。）

> [!IMPORTANT]
> **首次升级到含密钥加密的版本前，请先按下方“4. SQLite 数据库安全备份与恢复”备份 `store.db`（含 WAL 文件），并在 `.env` 中设置 `SECRET_ENCRYPTION_KEY`（32 字节 Base64，`openssl rand -base64 32` 生成）。** 升级时启动迁移会将库中明文密钥就地加密；若密钥丢失或回滚到旧版代码，已加密的密钥将无法读取，只能在后台重新填写（密钥值本身不变，Telegram 注册与支付回调不受影响）。

### 2. 快速版本回滚

若新版本出现预期外问题，可通过 `KJ_TGSTORE_IMAGE_REF` 将镜像锁定为历史 Commit 对应的 `sha-<7位哈希>` 标签并执行更新：

```bash
ssh <your-server> "KJ_APP_NONINTERACTIVE=1 KJ_APP_ACTION=update KJ_TGSTORE_IMAGE_REF=ghcr.io/stanxu-symple/telegramstorebot:sha-<7位CommitHash> bash ~/kejilion.sh telegramStoreBot"
```

（中国大陆服务器可将前缀替换为 `ghcr.nju.edu.cn/stanxu-symple/telegramstorebot:sha-<7位CommitHash>`。）

### 3. 查看日志与运行诊断

```bash
# 实时查看容器控制台日志
ssh <your-server> "docker logs -f --tail 100 telegram-store-bot"

# 查看持久化错误日志
ssh <your-server> "tail -n 100 /home/docker/telegramStoreBot/data/logs/error.log"
```

### 4. SQLite 数据库安全备份与恢复

> [!CAUTION]
> 数据库开启了 `journal_mode=WAL`，运行期间最新事务可能暂存在 `store.db-wal` 中。**切勿在容器运行中仅单独复制 `store.db` 一个文件**，否则可能导致备份文件丢失近期数据或损坏。

- **方式 A：停机一致性整包备份（最稳妥，停机仅数秒）**
  ```bash
  ssh <your-server> "docker compose --project-directory /home/docker/telegramStoreBot stop \
    && tar -czf /home/docker/telegramStoreBot/backup-$(date +%Y%m%d-%H%M%S).tar.gz -C /home/docker/telegramStoreBot data \
    && docker compose --project-directory /home/docker/telegramStoreBot start"
  ```
- **方式 B：若宿主机安装了 `sqlite3`，可执行在线热备份（零停机）**
  ```bash
  ssh <your-server> "sqlite3 /home/docker/telegramStoreBot/data/sqlite/store.db \".backup '/home/docker/telegramStoreBot/store-backup.db'\""
  ```
- **方式 C：整机 Docker 应用归档备份**
  因数据统一归档于 `/home/docker/telegramStoreBot`，也可直接使用 `kejilion.sh` 应用市场中的 `b. 备份全部应用数据` 与 `r. 还原全部应用数据` 完成整机迁移（建议备份前短暂停止容器以确保 WAL 完整刷盘）。

---

## 七、常见故障排查（Troubleshooting）

1. **启动或安装时报端口已被占用**
   - `kejilion.sh` 在交互式与非交互式安装阶段均会自动检测端口占用。若使用非交互式安装，更换 `KJ_APP_PORT` 为空闲端口（可通过 `ss -tulnp` 查看）重新执行即可。
2. **中国大陆服务器拉取镜像缓慢或失败**
   - 在 `CN` 模式下，`telegramStoreBot.conf` 默认使用 `ghcr.nju.edu.cn` 镜像源加速拉取，并在失败时自动回退至 `ghcr.io`。若两处均受限，可在有高速网络的机器上 `docker pull` + `docker save` 导入目标机，或通过 `KJ_TGSTORE_IMAGE_REF` 指定私有镜像仓库。
3. **修改了 `.env` 中的 `ADMIN_PASSWORD` 重启后新密码仍不生效**
   - `AdminAccountService` 仅在 `admin_user` 表记录数为 `0` 时使用环境变量初始化默认管理员。若忘记密码且需强制重置，可停止容器后删除 `admin_user` 表对应记录（重启后将按 `.env` 自动重建默认管理员）。重建的账号首次登录会被强制要求改密，新密码不少于 12 位。
4. **Telegram 发送 `/start` 无任何响应**
   - 在后台「Bot 与支付配置」查看 Webhook 状态（`getWebhookInfo`）是否有 `last_error_message`；
   - 若服务器部署在中国大陆，确认后台已开启并正确配置可访问 `api.telegram.org` 的 HTTP 代理，且 Telegram 官方服务器能够从公网正常访问你的 HTTPS 域名（大陆境内服务器需注意域名备案及跨境网络连通性）；
   - 检查域名 HTTPS 证书链是否为完整 `fullchain.pem`，且反向代理未丢弃 `X-Telegram-Bot-Api-Secret-Token` 请求头。
5. **日志出现 `SQLITE_BUSY` 锁超时**
   - 检查是否误启动了第二个容器同时挂载了 `/home/docker/telegramStoreBot/data`，确保宿主机上仅有一个 `telegram-store-bot` 实例访问该 SQLite 文件。
6. **网关回调 `GET /api/payments/gateway/notify` 返回 302 跳转到登录页（而非 405）**
   - 应用本身对该接口只接受 POST，未登录的 GET 应返回 405（`Allow: POST`）。若实测是 302 到 `/login`，说明请求根本没到达应用的 Dispatcher（反向代理配置或部署的镜像不是当前版本），请先核对运行中的镜像版本与 `TGSTORE_HOST_DATA_DIR` 指向的数据目录是否唯一、是否为升级前的目录。
7. **机器人突然零回复，但健康检查 UP、Telegram 侧 Webhook 仍激活**
   - 先看 `${TGSTORE_HOST_DATA_DIR}/logs/app.log`：出现 `Webhook Secret 解密失败` 表示 `SECRET_ENCRYPTION_KEY` 与加密入库时不一致（不要只重生成密钥——重生成解决不了已加密数据的读取，应先确认 `.env` 里的密钥是否在升级时被改过）；出现 `拒绝非法 Telegram Webhook 请求` 表示 Telegram 仍在用旧密钥投递，需在后台重新同步注册 Webhook；出现 `启动自检：bot.token 未配置` 表示数据库里的 Bot Token 为空（数据卷被重置或换了目录），需在后台重新填写 Bot Token 与 Webhook 地址再同步。
   - 若后台设置页的 Webhook 地址为空：掩码显示不会清空非密钥字段，空值即数据库里确实为空，先确认数据目录是否为升级前的目录、再补填，不要只反复点同步。
