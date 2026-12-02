package com.tgstore.config;

import com.tgstore.service.AdminAccountService;
import com.tgstore.service.SystemSettingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

/**
 * 应用启动引导执行器。
 * <p>历史 SQLite 表的增量补列已前置至 {@link SqliteSchemaMigrator}（在 {@code schema.sql} 与 JPA 初始化前完成）；
 * 本执行器在上下文就绪后再次做幂等兜底校验，并依次完成默认系统配置初始化、管理员账号初始化与可选演示目录播种。</p>
 */
@Component
public class DataBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataBootstrapRunner.class);

    private final SystemSettingService settingService;
    private final AdminAccountService adminAccountService;
    private final DataSource dataSource;
    private final SqliteSchemaMigrator sqliteSchemaMigrator;
    private final DemoCatalogueSeeder demoCatalogueSeeder;

    public DataBootstrapRunner(SystemSettingService settingService,
                               AdminAccountService adminAccountService,
                               DataSource dataSource,
                               SqliteSchemaMigrator sqliteSchemaMigrator,
                               DemoCatalogueSeeder demoCatalogueSeeder) {
        this.settingService = settingService;
        this.adminAccountService = adminAccountService;
        this.dataSource = dataSource;
        this.sqliteSchemaMigrator = sqliteSchemaMigrator;
        this.demoCatalogueSeeder = demoCatalogueSeeder;
    }

    /**
     * 执行启动期数据引导初始化。
     *
     * @param args 启动参数
     */
    @Override
    public void run(ApplicationArguments args) {
        sqliteSchemaMigrator.migrateIfSqlite(dataSource);
        settingService.initializeDefaults();
        adminAccountService.ensureDefaultAdminExists();
        // 演示目录默认关闭（SEED_DEMO_CATALOGUE=true 才播种），生产启动不受影响
        demoCatalogueSeeder.seedIfEnabled();
        log.info("Telegram Store Bot 启动引导初始化完成。");
    }
}
