package com.tgstore.config;

import com.tgstore.constant.SchemaMigrationConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;

/**
 * SQLite 历史数据库前置增量迁移器。
 * <p>由于 Spring Boot 会在 {@code DataSource} 创建后立即由 {@code dataSourceScriptDatabaseInitializer}
 * 执行 {@code schema.sql}，再初始化 Hibernate 与定时任务，最后才执行 {@code ApplicationRunner}；
 * 当历史数据库已存在某张表（{@code CREATE TABLE IF NOT EXISTS} 跳过）而 {@code schema.sql} 又对新增列建索引时，
 * 若把 {@code ALTER TABLE} 放在 {@code ApplicationRunner} 中会导致启动即因缺列崩溃。
 * 本组件通过 {@link BeanPostProcessor} 在 {@link DataSource} 初始化完成瞬间、{@code schema.sql} 执行之前
 * 幂等补齐历史表缺失列，同时避免与启动期 {@code @Scheduled} 任务发生竞态。</p>
 */
@Component
public class SqliteSchemaMigrator implements BeanPostProcessor {

    private static final Logger log = LoggerFactory.getLogger(SqliteSchemaMigrator.class);

    /**
     * 拦截 {@link DataSource} Bean 初始化完成事件，在 {@code schema.sql} 执行前执行历史表幂等补列。
     *
     * @param bean     当前初始化完成的 Spring Bean
     * @param beanName Bean 名称
     * @return 原 Bean 实例
     * @throws BeansException 迁移失败时抛出异常以快速阻断不一致启动
     */
    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
        if (bean instanceof DataSource dataSource) {
            migrateIfSqlite(dataSource);
        }
        return bean;
    }

    /**
     * 对 SQLite 数据源执行全部历史表幂等列迁移。
     * <p>全新空库中各表尚不存在，{@code PRAGMA table_info} 返回空集合，本方法直接跳过交由 {@code schema.sql} 建表；
     * 已有历史库若缺少新增列，则在 {@code schema.sql} 与 JPA 启动前完成 {@code ALTER TABLE} 补列。</p>
     *
     * @param dataSource Spring 数据源
     */
    public void migrateIfSqlite(DataSource dataSource) {
        try (Connection connection = dataSource.getConnection()) {
            String jdbcUrl = connection.getMetaData().getURL();
            if (jdbcUrl == null || !jdbcUrl.startsWith(SchemaMigrationConstants.JDBC_SQLITE_URL_PREFIX)) {
                return;
            }
            migrateAdminUserPasswordChangeColumn(connection);
            migrateResellerApiKeyExpiryColumn(connection);
            migrateStoreOrderTestOrderColumn(connection);
            migrateCategoryIconColumn(connection);
            migrateProductIconColumn(connection);
            migrateProductShortNameColumn(connection);
            migrateCardKeyNoteColumn(connection);
            migrateProductDetailDeliveryColumns(connection);
            migrateStoreOrderDeliveryMessageColumn(connection);
        } catch (SQLException e) {
            throw new IllegalStateException("SQLite 启动期前置增量表结构迁移失败", e);
        }
    }

    /**
     * 幂等迁移：为历史 {@code admin_user} 表补加 {@code must_change_password} 列，
     * 并将升级前已存在的旧管理员统一置为下次登录强制改密。
     *
     * @param connection SQLite JDBC 连接
     * @throws SQLException 执行 DDL 或更新失败时抛出
     */
    private void migrateAdminUserPasswordChangeColumn(Connection connection) throws SQLException {
        Set<String> columns = loadExistingColumns(connection, SchemaMigrationConstants.TABLE_ADMIN_USER);
        // 表尚未创建（全新库）或列已存在时直接跳过
        if (columns.isEmpty() || columns.contains(SchemaMigrationConstants.COL_MUST_CHANGE_PASSWORD)) {
            return;
        }
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(SchemaMigrationConstants.SQL_ALTER_ADMIN_MUST_CHANGE_PASSWORD);
            int legacyAdmins = stmt.executeUpdate(SchemaMigrationConstants.SQL_UPDATE_LEGACY_ADMINS_MUST_CHANGE);
            log.info("已为历史数据库补加 {}.{} 列",
                    SchemaMigrationConstants.TABLE_ADMIN_USER,
                    SchemaMigrationConstants.COL_MUST_CHANGE_PASSWORD);
            if (legacyAdmins > 0) {
                log.warn("安全提示: 检测到 {} 个升级前创建的管理员账号，已标记为下次登录强制修改密码。", legacyAdmins);
            }
        }
    }

    /**
     * 幂等迁移：为历史 {@code reseller_api_key} 表补加 {@code expires_at} 列。
     *
     * @param connection SQLite JDBC 连接
     * @throws SQLException 执行 DDL 失败时抛出
     */
    private void migrateResellerApiKeyExpiryColumn(Connection connection) throws SQLException {
        Set<String> columns = loadExistingColumns(connection, SchemaMigrationConstants.TABLE_RESELLER_API_KEY);
        if (columns.isEmpty() || columns.contains(SchemaMigrationConstants.COL_EXPIRES_AT)) {
            return;
        }
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(SchemaMigrationConstants.SQL_ALTER_RESELLER_KEY_EXPIRES_AT);
            log.info("已为历史数据库补加 {}.{} 列",
                    SchemaMigrationConstants.TABLE_RESELLER_API_KEY,
                    SchemaMigrationConstants.COL_EXPIRES_AT);
        }
    }

    /**
     * 幂等迁移：为历史 {@code store_order} 表补加 {@code test_order} 列与对应索引。
     * <p>必须在 {@code schema.sql} 执行 {@code CREATE INDEX IF NOT EXISTS idx_store_order_test_order}
     * 之前补齐该列，避免旧库升级启动时触发 {@code no such column: test_order}。</p>
     *
     * @param connection SQLite JDBC 连接
     * @throws SQLException 执行 DDL 失败时抛出
     */
    private void migrateStoreOrderTestOrderColumn(Connection connection) throws SQLException {
        Set<String> columns = loadExistingColumns(connection, SchemaMigrationConstants.TABLE_STORE_ORDER);
        if (columns.isEmpty() || columns.contains(SchemaMigrationConstants.COL_TEST_ORDER)) {
            return;
        }
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(SchemaMigrationConstants.SQL_ALTER_STORE_ORDER_TEST_ORDER);
            stmt.execute(SchemaMigrationConstants.SQL_CREATE_IDX_STORE_ORDER_TEST_ORDER);
            log.info("已为历史数据库补加 {}.{} 列及过滤索引",
                    SchemaMigrationConstants.TABLE_STORE_ORDER,
                    SchemaMigrationConstants.COL_TEST_ORDER);
        }
    }

    /**
     * 幂等迁移：为历史 {@code category} 表补加 {@code icon} 列，用于存储多元化分类 Emoji 图标。
     *
     * @param connection SQLite JDBC 连接
     * @throws SQLException 执行 DDL 失败时抛出
     */
    private void migrateCategoryIconColumn(Connection connection) throws SQLException {
        Set<String> columns = loadExistingColumns(connection, SchemaMigrationConstants.TABLE_CATEGORY);
        if (columns.isEmpty() || columns.contains(SchemaMigrationConstants.COL_ICON)) {
            return;
        }
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(SchemaMigrationConstants.SQL_ALTER_CATEGORY_ICON);
            log.info("已为历史数据库补加 {}.{} 列",
                    SchemaMigrationConstants.TABLE_CATEGORY,
                    SchemaMigrationConstants.COL_ICON);
        }
    }

    /**
     * 幂等迁移：为历史 {@code product} 表补加 {@code icon} 列，用于存储多元化商品 Emoji 图标。
     *
     * @param connection SQLite JDBC 连接
     * @throws SQLException 执行 DDL 失败时抛出
     */
    private void migrateProductIconColumn(Connection connection) throws SQLException {
        Set<String> columns = loadExistingColumns(connection, SchemaMigrationConstants.TABLE_PRODUCT);
        if (columns.isEmpty() || columns.contains(SchemaMigrationConstants.COL_ICON)) {
            return;
        }
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(SchemaMigrationConstants.SQL_ALTER_PRODUCT_ICON);
            log.info("已为历史数据库补加 {}.{} 列",
                    SchemaMigrationConstants.TABLE_PRODUCT,
                    SchemaMigrationConstants.COL_ICON);
        }
    }

    /**
     * 幂等迁移：为历史 {@code product} 表补加 {@code short_name} 列，用于存储前台金属卡面展示的商品简称。
     *
     * @param connection SQLite JDBC 连接
     * @throws SQLException 执行 DDL 失败时抛出
     */
    private void migrateProductShortNameColumn(Connection connection) throws SQLException {
        Set<String> columns = loadExistingColumns(connection, SchemaMigrationConstants.TABLE_PRODUCT);
        if (columns.isEmpty() || columns.contains(SchemaMigrationConstants.COL_SHORT_NAME)) {
            return;
        }
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(SchemaMigrationConstants.SQL_ALTER_PRODUCT_SHORT_NAME);
            log.info("已为历史数据库补加 {}.{} 列",
                    SchemaMigrationConstants.TABLE_PRODUCT,
                    SchemaMigrationConstants.COL_SHORT_NAME);
        }
    }

    /**
     * 幂等迁移：为历史 {@code card_key} 表补加 {@code note} 列，用于存储卡密批次备注说明。
     *
     * @param connection SQLite JDBC 连接
     * @throws SQLException 执行 DDL 失败时抛出
     */
    private void migrateCardKeyNoteColumn(Connection connection) throws SQLException {
        Set<String> columns = loadExistingColumns(connection, SchemaMigrationConstants.TABLE_CARD_KEY);
        if (columns.isEmpty() || columns.contains(SchemaMigrationConstants.COL_NOTE)) {
            return;
        }
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(SchemaMigrationConstants.SQL_ALTER_CARD_KEY_NOTE);
            log.info("已为历史数据库补加 {}.{} 列",
                    SchemaMigrationConstants.TABLE_CARD_KEY,
                    SchemaMigrationConstants.COL_NOTE);
        }
    }

    /**
     * 幂等迁移：为历史 {@code product_detail} 表补加 {@code card_dispatch_mode} 与 {@code delivery_message} 列。
     *
     * @param connection SQLite JDBC 连接
     * @throws SQLException 执行 DDL 失败时抛出
     */
    private void migrateProductDetailDeliveryColumns(Connection connection) throws SQLException {
        Set<String> columns = loadExistingColumns(connection, SchemaMigrationConstants.TABLE_PRODUCT_DETAIL);
        if (columns.isEmpty()) {
            return;
        }
        try (Statement stmt = connection.createStatement()) {
            if (!columns.contains(SchemaMigrationConstants.COL_CARD_DISPATCH_MODE)) {
                stmt.execute(SchemaMigrationConstants.SQL_ALTER_PRODUCT_DETAIL_DISPATCH_MODE);
                log.info("已为历史数据库补加 {}.{} 列",
                        SchemaMigrationConstants.TABLE_PRODUCT_DETAIL,
                        SchemaMigrationConstants.COL_CARD_DISPATCH_MODE);
            }
            if (!columns.contains(SchemaMigrationConstants.COL_DELIVERY_MESSAGE)) {
                stmt.execute(SchemaMigrationConstants.SQL_ALTER_PRODUCT_DETAIL_DELIVERY_MESSAGE);
                log.info("已为历史数据库补加 {}.{} 列",
                        SchemaMigrationConstants.TABLE_PRODUCT_DETAIL,
                        SchemaMigrationConstants.COL_DELIVERY_MESSAGE);
            }
        }
    }

    /**
     * 幂等迁移：为历史 {@code store_order} 表补加 {@code delivery_message} 列，用于记录订单发货留言快照。
     *
     * @param connection SQLite JDBC 连接
     * @throws SQLException 执行 DDL 失败时抛出
     */
    private void migrateStoreOrderDeliveryMessageColumn(Connection connection) throws SQLException {
        Set<String> columns = loadExistingColumns(connection, SchemaMigrationConstants.TABLE_STORE_ORDER);
        if (columns.isEmpty() || columns.contains(SchemaMigrationConstants.COL_DELIVERY_MESSAGE)) {
            return;
        }
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(SchemaMigrationConstants.SQL_ALTER_STORE_ORDER_DELIVERY_MESSAGE);
            log.info("已为历史数据库补加 {}.{} 列",
                    SchemaMigrationConstants.TABLE_STORE_ORDER,
                    SchemaMigrationConstants.COL_DELIVERY_MESSAGE);
        }
    }

    /**
     * 查询指定 SQLite 表当前的全部列名集合；若表不存在则返回空集合。
     *
     * @param connection SQLite JDBC 连接
     * @param tableName  受信任的常量表名
     * @return 已存在的列名集合（空集合代表表尚未建立）
     * @throws SQLException 元信息查询失败时抛出
     */
    private Set<String> loadExistingColumns(Connection connection, String tableName) throws SQLException {
        Set<String> columns = new HashSet<>();
        String sql = SchemaMigrationConstants.SQL_PRAGMA_TABLE_INFO_PREFIX
                + tableName
                + SchemaMigrationConstants.SQL_PRAGMA_TABLE_INFO_SUFFIX;
        try (Statement stmt = connection.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                String name = rs.getString(SchemaMigrationConstants.PRAGMA_COLUMN_NAME);
                if (name != null) {
                    columns.add(name);
                }
            }
        }
        return columns;
    }
}
