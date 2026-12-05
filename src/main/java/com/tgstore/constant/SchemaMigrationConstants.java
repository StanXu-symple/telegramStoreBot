package com.tgstore.constant;

/**
 * SQLite 启动期增量表结构迁移常量类。
 * <p>集中维护数据源初始化后、{@code schema.sql} 执行前所需的表名、列名、元信息查询与幂等 DDL 语句，
 * 避免对既有历史数据库执行 {@code CREATE INDEX} 或实体查询时出现缺列异常。</p>
 */
public final class SchemaMigrationConstants {

    private SchemaMigrationConstants() {
    }

    /** SQLite JDBC 连接地址前缀（用于区分真实 SQLite 数据源与其他测试数据源） */
    public static final String JDBC_SQLITE_URL_PREFIX = "jdbc:sqlite:";

    /** SQLite PRAGMA table_info 结果集中的列名字段 */
    public static final String PRAGMA_COLUMN_NAME = "name";

    /** PRAGMA table_info 查询前缀 */
    public static final String SQL_PRAGMA_TABLE_INFO_PREFIX = "PRAGMA table_info(";

    /** PRAGMA table_info 查询后缀 */
    public static final String SQL_PRAGMA_TABLE_INFO_SUFFIX = ")";

    /** 管理员表名 */
    public static final String TABLE_ADMIN_USER = "admin_user";

    /** 管理员首次登录强制改密标记列名 */
    public static final String COL_MUST_CHANGE_PASSWORD = "must_change_password";

    /** 为历史 admin_user 表补加 must_change_password 列的 DDL */
    public static final String SQL_ALTER_ADMIN_MUST_CHANGE_PASSWORD =
            "ALTER TABLE admin_user ADD COLUMN must_change_password INTEGER NOT NULL DEFAULT 0";

    /** 将历史已存在管理员统一标记为下次登录必须改密的更新语句 */
    public static final String SQL_UPDATE_LEGACY_ADMINS_MUST_CHANGE =
            "UPDATE admin_user SET must_change_password = 1";

    /** 分销商 API 密钥表名 */
    public static final String TABLE_RESELLER_API_KEY = "reseller_api_key";

    /** 分销商 API 密钥过期时间列名 */
    public static final String COL_EXPIRES_AT = "expires_at";

    /** 为历史 reseller_api_key 表补加 expires_at 列的 DDL */
    public static final String SQL_ALTER_RESELLER_KEY_EXPIRES_AT =
            "ALTER TABLE reseller_api_key ADD COLUMN expires_at TEXT";

    /** 商城订单表名 */
    public static final String TABLE_STORE_ORDER = "store_order";

    /** 挡板支付测试订单标记列名 */
    public static final String COL_TEST_ORDER = "test_order";

    /** 为历史 store_order 表补加 test_order 列的 DDL */
    public static final String SQL_ALTER_STORE_ORDER_TEST_ORDER =
            "ALTER TABLE store_order ADD COLUMN test_order INTEGER NOT NULL DEFAULT 0";

    /** 为 store_order.test_order 幂等创建过滤索引的 DDL */
    public static final String SQL_CREATE_IDX_STORE_ORDER_TEST_ORDER =
            "CREATE INDEX IF NOT EXISTS idx_store_order_test_order ON store_order (test_order)";

    /** 商品表名 */
    public static final String TABLE_PRODUCT = "product";

    /** 商品分类表名 */
    public static final String TABLE_CATEGORY = "category";

    /** 商品扩展规格表名 */
    public static final String TABLE_PRODUCT_DETAIL = "product_detail";

    /** 商品自动发货卡密表名 */
    public static final String TABLE_CARD_KEY = "card_key";

    /** 商城公告表名 */
    public static final String TABLE_ANNOUNCEMENT = "announcement";

    /** SQLite 自增序列元数据表名 */
    public static final String TABLE_SQLITE_SEQUENCE = "sqlite_sequence";

    /** 商品/分类图标列名 */
    public static final String COL_ICON = "icon";

    /** 为历史 product 表补加 icon 列的 DDL */
    public static final String SQL_ALTER_PRODUCT_ICON =
            "ALTER TABLE product ADD COLUMN icon TEXT";

    /** 为历史 category 表补加 icon 列的 DDL */
    public static final String SQL_ALTER_CATEGORY_ICON =
            "ALTER TABLE category ADD COLUMN icon TEXT";

    /** 卡密备注列名 */
    public static final String COL_NOTE = "note";

    /** 为历史 card_key 表补加 note 列的 DDL */
    public static final String SQL_ALTER_CARD_KEY_NOTE =
            "ALTER TABLE card_key ADD COLUMN note TEXT";

    /** 商品扩展自动出卡顺序列名 */
    public static final String COL_CARD_DISPATCH_MODE = "card_dispatch_mode";

    /** 为历史 product_detail 表补加 card_dispatch_mode 列的 DDL */
    public static final String SQL_ALTER_PRODUCT_DETAIL_DISPATCH_MODE =
            "ALTER TABLE product_detail ADD COLUMN card_dispatch_mode TEXT NOT NULL DEFAULT 'FIFO'";

    /** 发货留言列名（product_detail 与 store_order 共用列名） */
    public static final String COL_DELIVERY_MESSAGE = "delivery_message";

    /** 为历史 product_detail 表补加 delivery_message 列的 DDL */
    public static final String SQL_ALTER_PRODUCT_DETAIL_DELIVERY_MESSAGE =
            "ALTER TABLE product_detail ADD COLUMN delivery_message TEXT";

    /** 为历史 store_order 表补加 delivery_message 列的 DDL */
    public static final String SQL_ALTER_STORE_ORDER_DELIVERY_MESSAGE =
            "ALTER TABLE store_order ADD COLUMN delivery_message TEXT";

    /** 商品简称列名 */
    public static final String COL_SHORT_NAME = "short_name";

    /** 为历史 product 表补加 short_name 列的 DDL */
    public static final String SQL_ALTER_PRODUCT_SHORT_NAME =
            "ALTER TABLE product ADD COLUMN short_name TEXT";
}
