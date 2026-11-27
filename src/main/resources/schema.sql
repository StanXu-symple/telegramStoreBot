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
    status       TEXT NOT NULL DEFAULT 'AVAILABLE',
    order_id     INTEGER,
    created_at   TEXT NOT NULL,
    sold_at      TEXT,
    FOREIGN KEY (product_id) REFERENCES product (id)
);

CREATE INDEX IF NOT EXISTS idx_card_key_product_status ON card_key (product_id, status);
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
    pay_currency     TEXT NOT NULL DEFAULT 'CNY',
    payment_method   TEXT NOT NULL,
    delivery_type    TEXT NOT NULL,
    status           TEXT NOT NULL,
    payment_proof    TEXT,
    payment_trade_no TEXT,
    payment_url      TEXT,
    delivery_content TEXT,
    admin_remark     TEXT,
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
