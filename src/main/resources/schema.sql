CREATE TABLE IF NOT EXISTS sys_setting (
    setting_key   TEXT PRIMARY KEY,
    setting_value TEXT,
    category      TEXT NOT NULL,
    description   TEXT,
    updated_at    TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS admin_user (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    username      TEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    display_name  TEXT NOT NULL,
    enabled       INTEGER NOT NULL DEFAULT 1,
    must_change_password INTEGER NOT NULL DEFAULT 0,
    created_at    TEXT NOT NULL,
    updated_at    TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS tg_user (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    telegram_id     INTEGER NOT NULL UNIQUE,
    username        TEXT,
    first_name      TEXT,
    last_name       TEXT,
    balance         NUMERIC NOT NULL DEFAULT 0,
    status          TEXT NOT NULL DEFAULT 'ACTIVE',
    pending_action  TEXT,
    pending_payload TEXT,
    created_at      TEXT NOT NULL,
    updated_at      TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS category (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    name        TEXT NOT NULL,
    -- 分类图标（Emoji 字符，为空时默认展示 📁；历史库由 SqliteSchemaMigrator 启动前置补列）
    icon        TEXT,
    description TEXT,
    sort_order  INTEGER NOT NULL DEFAULT 0,
    enabled     INTEGER NOT NULL DEFAULT 1,
    created_at  TEXT NOT NULL,
    updated_at  TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS product (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    category_id   INTEGER NOT NULL,
    name          TEXT NOT NULL,
    -- 商品简称（用于前台商城金属卡面 gt-bank-headline 展示，为空时回退展示商品名称；历史库由 SqliteSchemaMigrator 启动前置补列）
    short_name    TEXT,
    -- 商品图标（Emoji 字符，为空时默认展示 📦；历史库由 SqliteSchemaMigrator 启动前置补列）
    icon          TEXT,
    description   TEXT,
    price         NUMERIC NOT NULL,
    delivery_type TEXT NOT NULL DEFAULT 'AUTO_CARD',
    manual_stock  INTEGER NOT NULL DEFAULT 0,
    min_quantity  INTEGER NOT NULL DEFAULT 1,
    max_quantity  INTEGER NOT NULL DEFAULT 20,
    sort_order    INTEGER NOT NULL DEFAULT 0,
    enabled       INTEGER NOT NULL DEFAULT 1,
    created_at    TEXT NOT NULL,
    updated_at    TEXT NOT NULL,
    FOREIGN KEY (category_id) REFERENCES category (id)
);

CREATE INDEX IF NOT EXISTS idx_product_category ON product (category_id);

CREATE TABLE IF NOT EXISTS card_key (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    product_id   INTEGER NOT NULL,
    card_content TEXT NOT NULL,
    -- 卡密备注信息（如进货批次、面值备注；历史库由 SqliteSchemaMigrator 启动前置补列）
    note         TEXT,
    status       TEXT NOT NULL DEFAULT 'AVAILABLE',
    order_id     INTEGER,
    created_at   TEXT NOT NULL,
    sold_at      TEXT,
    FOREIGN KEY (product_id) REFERENCES product (id)
);

CREATE INDEX IF NOT EXISTS idx_card_key_product_status ON card_key (product_id, status);
CREATE INDEX IF NOT EXISTS idx_card_key_status ON card_key (status);
CREATE INDEX IF NOT EXISTS idx_card_key_order ON card_key (order_id);

CREATE TABLE IF NOT EXISTS store_order (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    order_no         TEXT NOT NULL UNIQUE,
    order_type       TEXT NOT NULL DEFAULT 'PRODUCT',
    tg_user_id       INTEGER NOT NULL,
    product_id       INTEGER,
    product_name     TEXT NOT NULL,
    unit_price       NUMERIC NOT NULL,
    quantity         INTEGER NOT NULL DEFAULT 1,
    total_amount     NUMERIC NOT NULL,
    pay_amount       NUMERIC NOT NULL,
    pay_currency     TEXT NOT NULL DEFAULT 'USD',
    payment_method   TEXT NOT NULL,
    delivery_type    TEXT NOT NULL,
    status           TEXT NOT NULL,
    payment_proof    TEXT,
    payment_trade_no TEXT,
    payment_url      TEXT,
    delivery_content TEXT,
    -- 发货留言快照（购买时固化商品发货留言，历史库由 SqliteSchemaMigrator 启动前置补列）
    delivery_message TEXT,
    admin_remark     TEXT,
    -- 是否为挡板支付测试订单（1 = 测试订单，不计入仪表盘成交额/订单数与会员累计消费）
    test_order       INTEGER NOT NULL DEFAULT 0,
    expires_at       TEXT,
    paid_at          TEXT,
    delivered_at     TEXT,
    created_at       TEXT NOT NULL,
    updated_at       TEXT NOT NULL,
    FOREIGN KEY (tg_user_id) REFERENCES tg_user (id),
    FOREIGN KEY (product_id) REFERENCES product (id)
);

CREATE INDEX IF NOT EXISTS idx_store_order_user ON store_order (tg_user_id);
CREATE INDEX IF NOT EXISTS idx_store_order_status ON store_order (status);
CREATE INDEX IF NOT EXISTS idx_store_order_created ON store_order (created_at);
-- 测试订单过滤索引：仪表盘统计只汇总真实订单（test_order = 0）
CREATE INDEX IF NOT EXISTS idx_store_order_test_order ON store_order (test_order);

CREATE TABLE IF NOT EXISTS balance_log (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    tg_user_id     INTEGER NOT NULL,
    change_amount  NUMERIC NOT NULL,
    balance_before NUMERIC NOT NULL,
    balance_after  NUMERIC NOT NULL,
    type           TEXT NOT NULL,
    reference_no   TEXT,
    remark         TEXT,
    created_at     TEXT NOT NULL,
    FOREIGN KEY (tg_user_id) REFERENCES tg_user (id)
);

CREATE INDEX IF NOT EXISTS idx_balance_log_user ON balance_log (tg_user_id);

-- 用户偏好设置：语言选择与通知开关，与 tg_user 一对一扩展（避免对既有表做 ALTER）
CREATE TABLE IF NOT EXISTS user_preference (
    tg_user_id            INTEGER PRIMARY KEY,
    language_code         TEXT,
    notifications_enabled INTEGER NOT NULL DEFAULT 1,
    created_at            TEXT NOT NULL,
    updated_at            TEXT NOT NULL,
    FOREIGN KEY (tg_user_id) REFERENCES tg_user (id)
);

-- 用户邀请关系：被邀请人首次通过 start=ref_<邀请人 Telegram ID> 进店时建档，只记首次邀请人
CREATE TABLE IF NOT EXISTS user_referral (
    id                    INTEGER PRIMARY KEY AUTOINCREMENT,
    tg_user_id            INTEGER NOT NULL UNIQUE,
    referrer_tg_user_id   INTEGER NOT NULL,
    created_at            TEXT NOT NULL,
    FOREIGN KEY (tg_user_id) REFERENCES tg_user (id),
    FOREIGN KEY (referrer_tg_user_id) REFERENCES tg_user (id)
);

CREATE INDEX IF NOT EXISTS idx_user_referral_referrer ON user_referral (referrer_tg_user_id);

-- 用户商品收藏：同一用户对同一商品最多一条记录
CREATE TABLE IF NOT EXISTS user_favorite (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    tg_user_id INTEGER NOT NULL,
    product_id INTEGER NOT NULL,
    created_at TEXT NOT NULL,
    FOREIGN KEY (tg_user_id) REFERENCES tg_user (id),
    FOREIGN KEY (product_id) REFERENCES product (id)
);

CREATE INDEX IF NOT EXISTS idx_user_favorite_user ON user_favorite (tg_user_id);
CREATE INDEX IF NOT EXISTS idx_user_favorite_product ON user_favorite (product_id);

-- 站内工单：用户通过 /help 两步提问创建，客服在管理后台回复
CREATE TABLE IF NOT EXISTS support_ticket (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    ticket_no  TEXT NOT NULL UNIQUE,
    tg_user_id INTEGER NOT NULL,
    subject    TEXT NOT NULL,
    status     TEXT NOT NULL DEFAULT 'OPEN',
    created_at TEXT NOT NULL,
    updated_at TEXT NOT NULL,
    FOREIGN KEY (tg_user_id) REFERENCES tg_user (id)
);

CREATE INDEX IF NOT EXISTS idx_support_ticket_user ON support_ticket (tg_user_id);
CREATE INDEX IF NOT EXISTS idx_support_ticket_status ON support_ticket (status);

-- 工单往来记录：用户问题/追问与客服回复
CREATE TABLE IF NOT EXISTS support_ticket_reply (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    ticket_id   INTEGER NOT NULL,
    author_type TEXT NOT NULL,
    content     TEXT NOT NULL,
    created_at  TEXT NOT NULL,
    FOREIGN KEY (ticket_id) REFERENCES support_ticket (id)
);

CREATE INDEX IF NOT EXISTS idx_support_ticket_reply_ticket ON support_ticket_reply (ticket_id);

-- 分销商 API 密钥：数据库只存 HMAC-SHA-256 摘要（pepper 见环境变量 RESELLER_KEY_PEPPER，
-- 未配置时回落旧版无盐 SHA-256）与固定前缀 tgk_，密钥原文仅在生成当时展示一次。
-- expires_at 为空表示永不过期；历史库由 DataBootstrapRunner 启动时补列。
CREATE TABLE IF NOT EXISTS reseller_api_key (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    tg_user_id   INTEGER NOT NULL,
    key_hash     TEXT NOT NULL UNIQUE,
    key_prefix   TEXT NOT NULL,
    name         TEXT,
    enabled      INTEGER NOT NULL DEFAULT 1,
    created_at   TEXT NOT NULL,
    expires_at   TEXT,
    last_used_at TEXT,
    FOREIGN KEY (tg_user_id) REFERENCES tg_user (id)
);

CREATE INDEX IF NOT EXISTS idx_reseller_api_key_user ON reseller_api_key (tg_user_id);

-- 商城公告：新品/补货/降价/闪购/通用公告，管理员创建后可广播至全部机器人用户
CREATE TABLE IF NOT EXISTS announcement (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    type         TEXT NOT NULL DEFAULT 'GENERAL',
    title        TEXT NOT NULL,
    content      TEXT NOT NULL,
    enabled      INTEGER NOT NULL DEFAULT 1,
    created_at   TEXT NOT NULL,
    published_at TEXT
);

CREATE INDEX IF NOT EXISTS idx_announcement_created ON announcement (created_at);

-- 商品扩展信息与发货设置：发货形态、保修、时长、自动出卡顺序（FIFO/RANDOM/LIFO）与发货留言，与 product 一对一扩展
CREATE TABLE IF NOT EXISTS product_detail (
    product_id         INTEGER PRIMARY KEY,
    form               TEXT,
    warranty           TEXT,
    duration           TEXT,
    -- 自动出卡顺序（FIFO=旧卡先发 / RANDOM=随机发卡 / LIFO=新卡先发；历史库由 SqliteSchemaMigrator 启动前置补列）
    card_dispatch_mode TEXT NOT NULL DEFAULT 'FIFO',
    -- 发货留言说明（付款自动发卡时随卡密一同展示给买家；历史库由 SqliteSchemaMigrator 启动前置补列）
    delivery_message   TEXT,
    created_at         TEXT NOT NULL,
    updated_at         TEXT NOT NULL,
    FOREIGN KEY (product_id) REFERENCES product (id)
);

-- Web 端游客订单扩展凭证：记录下单联系邮箱、BCrypt 查询密码哈希与买家备注，与 store_order 一对一扩展
CREATE TABLE IF NOT EXISTS web_order_meta (
    order_id      INTEGER PRIMARY KEY,
    order_no      TEXT NOT NULL UNIQUE,
    email         TEXT NOT NULL,
    password_hash TEXT NOT NULL,
    buyer_note    TEXT,
    created_at    TEXT NOT NULL,
    FOREIGN KEY (order_id) REFERENCES store_order (id)
);

-- Web 端游客订单邮箱查询索引：加速游客查单页按邮箱检索历史订单
CREATE INDEX IF NOT EXISTS idx_web_order_meta_email ON web_order_meta (email);

-- Web 前台商城注册会员账号表：与 tg_user 一对一关联，打通站内余额、会员等级、订单、工单、推广返利与分销 API
CREATE TABLE IF NOT EXISTS web_account (
    id                    INTEGER PRIMARY KEY AUTOINCREMENT,
    tg_user_id            INTEGER NOT NULL UNIQUE,
    email                 TEXT NOT NULL UNIQUE,
    password_hash         TEXT NOT NULL,
    nickname              TEXT NOT NULL,
    email_verified        INTEGER NOT NULL DEFAULT 0,
    invite_code           TEXT NOT NULL UNIQUE,
    affiliate_enabled     INTEGER NOT NULL DEFAULT 0,
    api_enabled           INTEGER NOT NULL DEFAULT 0,
    bind_token            TEXT,
    bind_token_expires_at TEXT,
    last_login_at         TEXT,
    last_login_ip         TEXT,
    created_at            TEXT NOT NULL,
    updated_at            TEXT NOT NULL,
    FOREIGN KEY (tg_user_id) REFERENCES tg_user (id)
);

CREATE INDEX IF NOT EXISTS idx_web_account_email ON web_account (email);
CREATE INDEX IF NOT EXISTS idx_web_account_invite_code ON web_account (invite_code);
CREATE INDEX IF NOT EXISTS idx_web_account_bind_token ON web_account (bind_token);

-- Web 商城邮箱验证码记录表：支撑可选 SMTP 模式下的注册验证与找回密码
CREATE TABLE IF NOT EXISTS web_email_code (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    email      TEXT NOT NULL,
    purpose    TEXT NOT NULL,
    code_hash  TEXT NOT NULL,
    used       INTEGER NOT NULL DEFAULT 0,
    client_ip  TEXT,
    expires_at TEXT NOT NULL,
    created_at TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_web_email_code_lookup ON web_email_code (email, purpose, created_at);

-- Web 商城安全中心登录日志表：记录最近登录时间、来源 IP 与客户端摘要
CREATE TABLE IF NOT EXISTS web_login_log (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    web_account_id INTEGER NOT NULL,
    client_ip      TEXT NOT NULL,
    user_agent     TEXT,
    success        INTEGER NOT NULL DEFAULT 1,
    created_at     TEXT NOT NULL,
    FOREIGN KEY (web_account_id) REFERENCES web_account (id)
);

CREATE INDEX IF NOT EXISTS idx_web_login_log_account ON web_login_log (web_account_id, created_at);

-- 礼品卡/余额充值卡密表：后台批量制卡，前台个人中心输入卡密即时充入钱包余额
CREATE TABLE IF NOT EXISTS gift_card (
    id                  INTEGER PRIMARY KEY AUTOINCREMENT,
    card_code           TEXT NOT NULL UNIQUE,
    amount              NUMERIC NOT NULL,
    status              TEXT NOT NULL DEFAULT 'AVAILABLE',
    redeemed_by_user_id INTEGER,
    redeemed_at         TEXT,
    batch_note          TEXT,
    created_at          TEXT NOT NULL,
    FOREIGN KEY (redeemed_by_user_id) REFERENCES tg_user (id)
);

CREATE INDEX IF NOT EXISTS idx_gift_card_status ON gift_card (status);
CREATE INDEX IF NOT EXISTS idx_gift_card_redeemed_user ON gift_card (redeemed_by_user_id);


