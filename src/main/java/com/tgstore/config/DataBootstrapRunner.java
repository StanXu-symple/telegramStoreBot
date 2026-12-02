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

    public DataBootstrapRunner(SystemSettingService settingService,
                               AdminAccountService adminAccountService,
                               JdbcTemplate jdbcTemplate) {
        this.settingService = settingService;
        this.adminAccountService = adminAccountService;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        migrateAdminUserPasswordChangeColumn();
        settingService.initializeDefaults();
        adminAccountService.ensureDefaultAdminExists();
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
}
