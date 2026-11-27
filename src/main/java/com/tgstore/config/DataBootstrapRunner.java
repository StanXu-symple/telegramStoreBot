package com.tgstore.config;

import com.tgstore.service.AdminAccountService;
import com.tgstore.service.SystemSettingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class DataBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataBootstrapRunner.class);

    private final SystemSettingService settingService;
    private final AdminAccountService adminAccountService;

    public DataBootstrapRunner(SystemSettingService settingService, AdminAccountService adminAccountService) {
        this.settingService = settingService;
        this.adminAccountService = adminAccountService;
    }

    @Override
    public void run(ApplicationArguments args) {
        settingService.initializeDefaults();
        adminAccountService.ensureDefaultAdminExists();
        log.info("Telegram Store Bot bootstrap completed.");
    }
}
