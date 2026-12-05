package com.tgstore.config;

import com.tgstore.constant.DataDirConstants;
import com.tgstore.constant.MessageConstants;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 应用上下文启动前置初始化器。
 * <p>在数据源初始化前确保数据卷下的 sqlite 与 logs 目录存在，防止 SQLite 建库失败。</p>
 */
public class DataDirectoryInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    /**
     * 初始化持久化目录结构。
     *
     * @param applicationContext Spring 应用上下文
     */
    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
        Environment env = applicationContext.getEnvironment();
        String dataDir = env.getProperty(DataDirConstants.PROP_DATA_DIR, DataDirConstants.DEFAULT_DATA_DIR);
        try {
            Path basePath = Paths.get(dataDir).toAbsolutePath().normalize();
            Files.createDirectories(basePath.resolve(DataDirConstants.SUBDIR_SQLITE));
            Files.createDirectories(basePath.resolve(DataDirConstants.SUBDIR_LOGS));
            Files.createDirectories(basePath.resolve(DataDirConstants.SUBDIR_UPLOADS)
                    .resolve(DataDirConstants.SUBDIR_SUPPORT_QRCODES));
        } catch (IOException e) {
            throw new IllegalStateException(MessageConstants.ERR_DATA_DIR_INIT_FAILED + dataDir, e);
        }
    }
}
