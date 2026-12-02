package com.tgstore.config;

import com.tgstore.service.AdminAccountService;
import com.tgstore.service.SystemSettingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class DataBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataBootstrapRunner.class);

    private final SystemSettingService settingService;
    private final AdminAccountService adminAccountService;
    private final JdbcTemplate jdbcTemplate;
    private final DemoCatalogueSeeder demoCatalogueSeeder;

    public DataBootstrapRunner(SystemSettingService settingService,
                               AdminAccountService adminAccountService,
                               JdbcTemplate jdbcTemplate,
                               DemoCatalogueSeeder demoCatalogueSeeder) {
        this.settingService = settingService;
        this.adminAccountService = adminAccountService;
        this.jdbcTemplate = jdbcTemplate;
        this.demoCatalogueSeeder = demoCatalogueSeeder;
    }

    @Override
    public void run(ApplicationArguments args) {
        migrateAdminUserPasswordChangeColumn();
        migrateResellerApiKeyExpiryColumn();
        migrateStoreOrderTestOrderColumn();
        settingService.initializeDefaults();
        adminAccountService.ensureDefaultAdminExists();
        // 演示目录默认关闭（SEED_DEMO_CATALOGUE=true 才播种），生产启动不受影响
        demoCatalogueSeeder.seedIfEnabled();
        log.info("Telegram Store Bot bootstrap completed.");
    }

    /**
     * 幂等迁移：给升级前已存在的 admin_user 表补 must_change_password 列。
     * <p>新库由 schema.sql 直接建出带该列的表，本方法直接跳过。旧库没有该列时补列，
     * 并把全部已存在管理员行标记为首次登录必须改密——旧版本唯一的建号途径就是
     * 公开默认口令自动创建，因此这些账号的口令都必须视为已泄露、强制轮换。
     * 升级前请先备份 store.db。</p>
     */
    private void migrateAdminUserPasswordChangeColumn() {
        List<Map<String, Object>> columns = jdbcTemplate.queryForList("PRAGMA table_info(admin_user)");
        boolean hasColumn = columns.stream()
                .anyMatch(row -> "must_change_password".equals(row.get("name")));
        if (hasColumn) {
            return;
        }
        jdbcTemplate.execute("ALTER TABLE admin_user ADD COLUMN must_change_password INTEGER NOT NULL DEFAULT 0");
        int legacyAdmins = jdbcTemplate.update("UPDATE admin_user SET must_change_password = 1");
        if (legacyAdmins > 0) {
            log.warn("SECURITY: {} pre-existing admin account(s) were created before the forced-password-change "
                    + "feature; they must change their password on next login. If the old public default "
                    + "password is still in use, rotate it immediately in the admin settings page.",
                    legacyAdmins);
        }
    }

    /**
     * 补齐历史数据库缺失的列：schema.sql 只在建表时生效（CREATE TABLE IF NOT
     * EXISTS），已存在的库不会自动获得新列；实体映射又要求该列存在，因此启动时
     * 显式检查并补列。幂等：列已存在时不做任何事。
     */
    private void migrateResellerApiKeyExpiryColumn() {
        try {
            List<String> columns = jdbcTemplate.query(
                    "PRAGMA table_info(reseller_api_key)",
                    (rs, rowNum) -> rs.getString("name"));
            if (columns.contains("expires_at")) {
                return;
            }
            jdbcTemplate.execute("ALTER TABLE reseller_api_key ADD COLUMN expires_at TEXT");
            log.info("已为历史数据库补加 reseller_api_key.expires_at 列");
        } catch (Exception e) {
            // 补列失败不阻断启动，但分销商密钥的过期校验会随查询一并失败，记错误日志便于排查
            log.error("补加 reseller_api_key.expires_at 列失败: {}", e.getClass().getSimpleName());
        }
    }

    /**
     * 补齐历史数据库缺失的列：store_order.test_order（挡板支付测试订单标记）。
     * <p>与上一个迁移同理：新库由 schema.sql 直接建出带该列的表，旧库启动时补列。
     * 旧订单全部默认为真实订单（0），测试订单只可能由新版代码创建。</p>
     */
    private void migrateStoreOrderTestOrderColumn() {
        try {
            List<String> columns = jdbcTemplate.query(
                    "PRAGMA table_info(store_order)",
                    (rs, rowNum) -> rs.getString("name"));
            if (columns.contains("test_order")) {
                return;
            }
            jdbcTemplate.execute("ALTER TABLE store_order ADD COLUMN test_order INTEGER NOT NULL DEFAULT 0");
            log.info("已为历史数据库补加 store_order.test_order 列");
        } catch (Exception e) {
            // 补列失败不阻断启动，但挡板支付的测试订单标记会随实体映射一并失败，记错误日志便于排查
            log.error("补加 store_order.test_order 列失败: {}", e.getClass().getSimpleName());
        }
    }
}
