package com.tgstore;

import com.tgstore.constant.DataDirConstants;
import com.tgstore.model.entity.AdminUser;
import com.tgstore.model.entity.Category;
import com.tgstore.model.entity.Product;
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.enums.ProductIconPreset;
import com.tgstore.repository.AdminUserRepository;
import com.tgstore.repository.CategoryRepository;
import com.tgstore.repository.ProductRepository;
import com.tgstore.repository.StoreOrderRepository;
import com.tgstore.service.DashboardService;
import com.tgstore.service.SecretCrypto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 历史 SQLite 数据库升级启动兼容性集成测试。
 * <p>复现线上旧库（缺少 {@code store_order.test_order}、{@code admin_user.must_change_password}
 * 与 {@code reseller_api_key.expires_at} 列）在升级后启动的全流程，验证前置迁移在 {@code schema.sql}
 * 建索引之前完成，不抛出 {@code no such column: test_order}，且历史订单与管理员记录无损保留。</p>
 */
@SpringBootTest
class LegacySchemaUpgradeIntegrationTest {

    private static Path tempDataDir;

    /** 仅用于测试的 32 字节随机加密主密钥 */
    private static final String TEST_SECRET_ENCRYPTION_KEY = Base64.getEncoder()
            .encodeToString(new SecureRandom().generateSeed(32));

    private static final String LEGACY_ORDER_NO = "ORD_LEGACY_UPGRADE_001";
    private static final String LEGACY_ADMIN_USER = "legacy_admin";

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws Exception {
        tempDataDir = Files.createTempDirectory("tg-store-legacy-upgrade-test-");
        Path sqliteDir = tempDataDir.resolve(DataDirConstants.SUBDIR_SQLITE);
        Files.createDirectories(sqliteDir);
        Path dbFile = sqliteDir.resolve(DataDirConstants.SQLITE_DB_FILENAME);

        // 预先构造升级前的旧版表结构与历史业务行（刻意不包含 must_change_password、expires_at、test_order）
        try (Connection conn = DriverManager.getConnection("jdbc:sqlite:" + dbFile.toAbsolutePath());
             Statement stmt = conn.createStatement()) {
            stmt.execute("""
                    CREATE TABLE admin_user (
                        id            INTEGER PRIMARY KEY AUTOINCREMENT,
                        username      TEXT NOT NULL UNIQUE,
                        password_hash TEXT NOT NULL,
                        display_name  TEXT NOT NULL,
                        enabled       INTEGER NOT NULL DEFAULT 1,
                        created_at    TEXT NOT NULL,
                        updated_at    TEXT NOT NULL
                    )
                    """);
            stmt.execute("""
                    INSERT INTO admin_user (username, password_hash, display_name, enabled, created_at, updated_at)
                    VALUES ('legacy_admin', '$2a$10$legacyhashplaceholder000000000000000000000000000000000',
                            '历史管理员', 1, '2026-12-01T00:00:00', '2026-12-01T00:00:00')
                    """);
            stmt.execute("""
                    CREATE TABLE tg_user (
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
                    )
                    """);
            stmt.execute("""
                    INSERT INTO tg_user (id, telegram_id, username, balance, status, created_at, updated_at)
                    VALUES (1, 100001, 'legacy_buyer', 0, 'ACTIVE', '2026-12-01T00:00:00', '2026-12-01T00:00:00')
                    """);
            stmt.execute("""
                    CREATE TABLE store_order (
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
                        admin_remark     TEXT,
                        expires_at       TEXT,
                        paid_at          TEXT,
                        delivered_at     TEXT,
                        created_at       TEXT NOT NULL,
                        updated_at       TEXT NOT NULL
                    )
                    """);
            stmt.execute("""
                    INSERT INTO store_order (order_no, order_type, tg_user_id, product_name, unit_price, quantity,
                        total_amount, pay_amount, pay_currency, payment_method, delivery_type, status,
                        paid_at, created_at, updated_at)
                    VALUES ('ORD_LEGACY_UPGRADE_001', 'PRODUCT', 1, '历史测试商品', 10.00, 1,
                        10.00, 10.00, 'USD', 'BALANCE', 'AUTO_CARD', 'COMPLETED',
                        '2026-12-01T01:00:00', '2026-12-01T00:59:00', '2026-12-01T01:00:00')
                    """);
            stmt.execute("""
                    CREATE TABLE reseller_api_key (
                        id           INTEGER PRIMARY KEY AUTOINCREMENT,
                        tg_user_id   INTEGER NOT NULL,
                        key_hash     TEXT NOT NULL UNIQUE,
                        key_prefix   TEXT NOT NULL,
                        name         TEXT,
                        enabled      INTEGER NOT NULL DEFAULT 1,
                        created_at   TEXT NOT NULL,
                        last_used_at TEXT
                    )
                    """);
            stmt.execute("""
                    CREATE TABLE category (
                        id          INTEGER PRIMARY KEY AUTOINCREMENT,
                        name        TEXT NOT NULL,
                        description TEXT,
                        sort_order  INTEGER NOT NULL DEFAULT 0,
                        enabled     INTEGER NOT NULL DEFAULT 1,
                        created_at  TEXT NOT NULL,
                        updated_at  TEXT NOT NULL
                    )
                    """);
            stmt.execute("""
                    INSERT INTO category (id, name, description, sort_order, enabled, created_at, updated_at)
                    VALUES (1, '历史分类', '升级前既有分类', 0, 1, '2026-12-01T00:00:00', '2026-12-01T00:00:00')
                    """);
            // 升级前的 product 表不含 icon 列
            stmt.execute("""
                    CREATE TABLE product (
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
                        updated_at    TEXT NOT NULL
                    )
                    """);
            stmt.execute("""
                    INSERT INTO product (category_id, name, description, price, delivery_type, manual_stock,
                        min_quantity, max_quantity, sort_order, enabled, created_at, updated_at)
                    VALUES (1, '历史既有商品', '升级前无图标字段', 9.90, 'AUTO_CARD', 0, 1, 10, 0, 1,
                        '2026-12-01T00:00:00', '2026-12-01T00:00:00')
                    """);
            // 升级前的 card_key 表不含 note 列，product_detail 表不含 card_dispatch_mode 与 delivery_message 列
            stmt.execute("""
                    CREATE TABLE card_key (
                        id           INTEGER PRIMARY KEY AUTOINCREMENT,
                        product_id   INTEGER NOT NULL,
                        card_content TEXT NOT NULL,
                        status       TEXT NOT NULL DEFAULT 'AVAILABLE',
                        order_id     INTEGER,
                        created_at   TEXT NOT NULL,
                        sold_at      TEXT
                    )
                    """);
            stmt.execute("""
                    INSERT INTO card_key (product_id, card_content, status, created_at)
                    VALUES (1, 'LEGACY-CARD-001', 'AVAILABLE', '2026-12-01T00:00:00')
                    """);
            stmt.execute("""
                    CREATE TABLE product_detail (
                        product_id INTEGER PRIMARY KEY,
                        form       TEXT,
                        warranty   TEXT,
                        duration   TEXT,
                        created_at TEXT NOT NULL,
                        updated_at TEXT NOT NULL
                    )
                    """);
            stmt.execute("""
                    INSERT INTO product_detail (product_id, form, warranty, duration, created_at, updated_at)
                    VALUES (1, 'ACCOUNT', '30天', '1个月', '2026-12-01T00:00:00', '2026-12-01T00:00:00')
                    """);
        }

        registry.add(DataDirConstants.PROP_DATA_DIR, () -> tempDataDir.toAbsolutePath().toString());
        registry.add(SecretCrypto.ENV_SECRET_ENCRYPTION_KEY, () -> TEST_SECRET_ENCRYPTION_KEY);
        registry.add("app.default-admin.username", () -> TestAdminCredentials.USERNAME);
        registry.add("app.default-admin.password", () -> TestAdminCredentials.PASSWORD);
    }

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StoreOrderRepository storeOrderRepository;

    @Autowired
    private AdminUserRepository adminUserRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private DashboardService dashboardService;

    @Test
    void legacyDatabaseUpgradesBeforeSchemaSqlAndPreservesExistingData() {
        // 验证 store_order.test_order 列与过滤索引均已自动创建
        List<String> orderColumns = jdbcTemplate.query(
                "PRAGMA table_info(store_order)",
                (rs, rowNum) -> rs.getString("name"));
        assertThat(orderColumns).contains("test_order");

        Integer indexCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM sqlite_master WHERE type = 'index' AND name = 'idx_store_order_test_order'",
                Integer.class);
        assertThat(indexCount).isEqualTo(1);

        // 验证历史订单完好保留且默认归类为真实订单（testOrder = false）
        StoreOrder legacyOrder = storeOrderRepository.findByOrderNo(LEGACY_ORDER_NO).orElseThrow();
        assertThat(legacyOrder.isTestOrder()).isFalse();
        assertThat(dashboardService.getStats().totalOrders()).isGreaterThanOrEqualTo(1L);

        // 验证历史管理员已自动补列并强制标记为首次登录改密
        AdminUser legacyAdmin = adminUserRepository.findByUsername(LEGACY_ADMIN_USER).orElseThrow();
        assertThat(legacyAdmin.getMustChangePassword()).isTrue();

        // 验证 reseller_api_key.expires_at 列已补齐
        List<String> keyColumns = jdbcTemplate.query(
                "PRAGMA table_info(reseller_api_key)",
                (rs, rowNum) -> rs.getString("name"));
        assertThat(keyColumns).contains("expires_at");

        // 验证 category.icon 列已补齐且历史分类回退展示默认图标 📁
        List<String> categoryColumns = jdbcTemplate.query(
                "PRAGMA table_info(category)",
                (rs, rowNum) -> rs.getString("name"));
        assertThat(categoryColumns).contains("icon");
        Category legacyCategory = categoryRepository.findById(1L).orElseThrow();
        assertThat(legacyCategory.getIcon()).isNull();
        assertThat(legacyCategory.getEffectiveIcon()).isEqualTo(ProductIconPreset.DEFAULT_CATEGORY_ICON);

        // 验证 product.icon 与 product.short_name 列均已补齐，且历史商品回退展示默认图标 📦 与完整商品名称
        List<String> productColumns = jdbcTemplate.query(
                "PRAGMA table_info(product)",
                (rs, rowNum) -> rs.getString("name"));
        assertThat(productColumns).contains("icon", "short_name");
        Product legacyProduct = productRepository.findByName("历史既有商品").orElseThrow();
        assertThat(legacyProduct.getIcon()).isNull();
        assertThat(legacyProduct.getEffectiveIcon()).isEqualTo(ProductIconPreset.DEFAULT_ICON);
        assertThat(legacyProduct.getShortName()).isNull();
        assertThat(legacyProduct.getEffectiveShortName()).isEqualTo("历史既有商品");

        // 验证 card_key.note、product_detail 发货设置列与 store_order.delivery_message 列均已自动补齐
        List<String> cardColumns = jdbcTemplate.query(
                "PRAGMA table_info(card_key)",
                (rs, rowNum) -> rs.getString("name"));
        assertThat(cardColumns).contains("note");

        List<String> detailColumns = jdbcTemplate.query(
                "PRAGMA table_info(product_detail)",
                (rs, rowNum) -> rs.getString("name"));
        assertThat(detailColumns).contains("card_dispatch_mode", "delivery_message");
        assertThat(orderColumns).contains("delivery_message");
    }
}
