package com.tgstore;

import com.tgstore.config.DemoCatalogueSeeder;
import com.tgstore.constant.DataDirConstants;
import com.tgstore.service.SecretCrypto;
import java.security.SecureRandom;
import java.util.Base64;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.Product;
import com.tgstore.repository.AnnouncementRepository;
import com.tgstore.repository.CardKeyRepository;
import com.tgstore.repository.CategoryRepository;
import com.tgstore.repository.ProductRepository;
import com.tgstore.service.ProductService;
import com.tgstore.service.SystemSettingService;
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
 * 演示目录播种测试：SEED_DEMO_CATALOGUE=true 时启动即播种，且幂等。
 * <p>仅使用演示数据：价格为 USD 演示价（ChatGPT Plus K12 $10.99 与 Muse AI 1B
 * Tokens $0.20 除外，取自 Jk 公告实测价），卡密全部以 TEST-STUB- 开头。</p>
 */
@SpringBootTest
class DemoCatalogueSeederTest {

    private static Path tempDataDir;

    /** Test-only random encryption key (regenerated per run; never a real key). */
    private static final String TEST_SECRET_ENCRYPTION_KEY = Base64.getEncoder()
            .encodeToString(new SecureRandom().generateSeed(32));

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws Exception {
        tempDataDir = Files.createTempDirectory("tg-store-demo-catalogue-test-");
        registry.add(DataDirConstants.PROP_DATA_DIR, () -> tempDataDir.toAbsolutePath().toString());
        registry.add("app.default-admin.username", () -> TestAdminCredentials.USERNAME);
        registry.add("app.default-admin.password", () -> TestAdminCredentials.PASSWORD);
        registry.add(SecretCrypto.ENV_SECRET_ENCRYPTION_KEY, () -> TEST_SECRET_ENCRYPTION_KEY);
        registry.add(DemoCatalogueSeeder.ENV_SEED_DEMO_CATALOGUE, () -> "true");
    }

    @Autowired
    private DemoCatalogueSeeder seeder;

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private AnnouncementRepository announcementRepository;

    @Autowired
    private CardKeyRepository cardKeyRepository;

    @Autowired
    private SystemSettingService settingService;

    @MockBean
    private TelegramApiClient telegramApiClient;

    @Test
    void seedRunsWhenEnabled() {
        assertThat(seeder.isEnabled()).isTrue();
        // DataBootstrapRunner 已在启动时播种
        assertThat(categoryRepository.count()).isEqualTo(5);
        assertThat(productRepository.count()).isEqualTo(17);
        assertThat(productService.listAllProducts())
                .extracting(Product::getName)
                .contains("ChatGPT Plus K12（2 年）", "Muse AI Tokens（1B）", "Netflix Premium 4K Slot（1 个月）");

        Product chatGpt = findProduct("ChatGPT Plus K12（2 年）");
        assertThat(chatGpt.getPrice()).isEqualByComparingTo("10.99");
        assertThat(productService.getProductDetail(chatGpt.getId()).getForm().name()).isEqualTo("ACCOUNT");
        assertThat(productService.getAvailableStock(chatGpt)).isEqualTo(2);

        Product muse = findProduct("Muse AI Tokens（1B）");
        assertThat(muse.getPrice()).isEqualByComparingTo("0.20");
        assertThat(productService.getAvailableStock(muse)).isEqualTo(10);
        assertThat(cardKeyRepository.findByProductIdOrderByIdDesc(muse.getId()))
                .hasSize(10)
                .allMatch(card -> card.getCardContent().startsWith(DemoCatalogueSeeder.STUB_CARD_PREFIX));

        assertThat(announcementRepository.findAllByOrderByCreatedAtDesc())
                .anyMatch(a -> DemoCatalogueSeeder.DEMO_ANNOUNCEMENT_TITLE.equals(a.getTitle()));
    }

    @Test
    void seedIsIdempotent() {
        long productsBefore = productRepository.count();
        long categoriesBefore = categoryRepository.count();
        long announcementsBefore = announcementRepository.count();

        assertThat(seeder.seed()).isZero();
        seeder.seedIfEnabled();

        assertThat(productRepository.count()).isEqualTo(productsBefore);
        assertThat(categoryRepository.count()).isEqualTo(categoriesBefore);
        assertThat(announcementRepository.count()).isEqualTo(announcementsBefore);
    }

    @Test
    void storeCurrencyDefaultsToUsd() {
        assertThat(SettingKeyConstants.DEFAULT_CURRENCY).isEqualTo("USD");
        assertThat(settingService.get(
                SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY))
                .isEqualTo("USD");
    }

    private Product findProduct(String name) {
        return productService.listAllProducts().stream()
                .filter(p -> name.equals(p.getName()))
                .findFirst()
                .orElseThrow();
    }
}
