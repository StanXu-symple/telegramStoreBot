package com.tgstore;

import com.tgstore.config.DemoCatalogueSeeder;
import com.tgstore.constant.DataDirConstants;
import com.tgstore.service.SecretCrypto;
import java.security.SecureRandom;
import java.util.Base64;
import com.tgstore.repository.CategoryRepository;
import com.tgstore.repository.ProductRepository;
import com.tgstore.telegram.TelegramApiClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 演示目录播种默认关闭测试：未设置 SEED_DEMO_CATALOGUE 时启动不写入任何演示数据。
 */
@SpringBootTest
class DemoCatalogueSeederDisabledTest {

    private static Path tempDataDir;

    /** Test-only random encryption key (regenerated per run; never a real key). */
    private static final String TEST_SECRET_ENCRYPTION_KEY = Base64.getEncoder()
            .encodeToString(new SecureRandom().generateSeed(32));

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws Exception {
        tempDataDir = Files.createTempDirectory("tg-store-demo-catalogue-off-test-");
        registry.add(DataDirConstants.PROP_DATA_DIR, () -> tempDataDir.toAbsolutePath().toString());
        registry.add("app.default-admin.username", () -> TestAdminCredentials.USERNAME);
        registry.add("app.default-admin.password", () -> TestAdminCredentials.PASSWORD);
        registry.add(SecretCrypto.ENV_SECRET_ENCRYPTION_KEY, () -> TEST_SECRET_ENCRYPTION_KEY);
    }

    @Autowired
    private DemoCatalogueSeeder seeder;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @MockBean
    private TelegramApiClient telegramApiClient;

    @Test
    void seedDoesNothingWhenFlagAbsent() {
        assertThat(seeder.isEnabled()).isFalse();
        seeder.seedIfEnabled();
        assertThat(productRepository.count()).isZero();
        assertThat(categoryRepository.count()).isZero();
    }
}
