package com.tgstore;

import com.tgstore.config.DemoCatalogueSeeder;
import com.tgstore.constant.DataDirConstants;
import com.tgstore.service.SecretCrypto;
import java.security.SecureRandom;
import java.util.Base64;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.Product;
import com.tgstore.model.enums.DeliveryType;
import com.tgstore.repository.AnnouncementRepository;
import com.tgstore.repository.CardKeyRepository;
import com.tgstore.repository.CategoryRepository;
import com.tgstore.repository.ProductDetailRepository;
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
 * 演示目录播种测试：SEED_DEMO_CATALOGUE=true 时启动即播种，且按商品名幂等。
 * <p>目录为 Jk Digital 全量 27 分类精选子集（57 个商品，见
 * jk-digital-full-data-2026-12-02.md）：ChatGPT Plus K12 $10.99 与
 * Muse AI 1B Tokens $0.20 取自 Jk 机器人广播实测价，其余为官网标价
 * （商品描述中标注“官网价”）；卡密全部以 TEST-STUB- 开头。</p>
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
    private ProductDetailRepository productDetailRepository;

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
        // DataBootstrapRunner 已在启动时播种：27 个 Jk 分类、57 个商品
        assertThat(categoryRepository.count()).isEqualTo(27);
        assertThat(productRepository.count()).isEqualTo(57);
        assertThat(productService.listAllProducts())
                .extracting(Product::getName)
                .contains("ChatGPT Plus K12（2 年）", "Muse AI Tokens（1B）",
                        "Netflix 4K Premium 1 month Full Warranty [Slot]", "n8n",
                        "Gemini AI Plus 12M", "API 10M Token Claude 1Day Warranty");
        assertThat(categoryRepository.findAllByOrderBySortOrderAscIdAsc())
                .extracting(c -> c.getName())
                .containsExactlyInAnyOrder("Chat GPT", "Youtube Services", "Google Flow",
                        "Mail Box Emails", "Figma", "Gemini", "Capcut", "Codex Api",
                        "Cursor & Grok", "Claude API", "Lovable", "Muse Ai", "MS Office",
                        "n8n", "Adobe", "Elevenlabs", "Courses & Education", "Duolingo",
                        "JetBrains", "Notion", "Streaming", "VPN", "iLovePdf", "KLING",
                        "Music", "Phone Numbers", "Higgsfield Ai");

        // 两档机器人广播实测价（官网价不一致处以广播价为准）
        Product chatGpt = findProduct("ChatGPT Plus K12（2 年）");
        assertThat(chatGpt.getPrice()).isEqualByComparingTo("10.99");
        assertThat(productService.getProductDetail(chatGpt.getId()).getForm().name()).isEqualTo("ACCOUNT");
        assertThat(productService.getAvailableStock(chatGpt)).isEqualTo(2);
        assertThat(chatGpt.getDescription()).contains("机器人广播实测价", "15.59");

        Product muse = findProduct("Muse AI Tokens（1B）");
        assertThat(muse.getPrice()).isEqualByComparingTo("0.20");
        assertThat(productService.getAvailableStock(muse)).isEqualTo(10);
        assertThat(cardKeyRepository.findByProductIdOrderByIdDesc(muse.getId()))
                .hasSize(10)
                .allMatch(card -> card.getCardContent().startsWith(DemoCatalogueSeeder.STUB_CARD_PREFIX));

        // 全部自动发卡商品的卡密均为 TEST-STUB-
        for (Product product : productService.listAllProducts()) {
            if (product.getDeliveryType() == DeliveryType.AUTO_CARD) {
                assertThat(cardKeyRepository.findByProductIdOrderByIdDesc(product.getId()))
                        .allMatch(card -> card.getCardContent().startsWith(DemoCatalogueSeeder.STUB_CARD_PREFIX));
            }
        }

        // 官网价商品在描述中明确标注价格来源
        assertThat(findProduct("1K Youtube Views").getDescription())
                .contains(DemoCatalogueSeeder.WEBSITE_PRICE_NOTE);

        // 三条演示公告（上新 + Shop update + 闪购），均带 [DEMO/测试数据] 标记
        assertThat(announcementRepository.findAllByOrderByCreatedAtDesc())
                .extracting(a -> a.getTitle())
                .contains(DemoCatalogueSeeder.DEMO_ANNOUNCEMENT_TITLE,
                        DemoCatalogueSeeder.DEMO_SHOP_UPDATE_TITLE,
                        DemoCatalogueSeeder.DEMO_FLASH_SALE_TITLE);
    }

    @Test
    void seedIsIdempotent() {
        long productsBefore = productRepository.count();
        long categoriesBefore = categoryRepository.count();
        long announcementsBefore = announcementRepository.count();

        assertThat(seeder.seed()).isZero();
        DemoCatalogueSeeder.SeedResult result = seeder.seedDetailed();
        assertThat(result.created()).isZero();
        assertThat(result.skipped()).isEqualTo(57);
        seeder.seedIfEnabled();

        assertThat(productRepository.count()).isEqualTo(productsBefore);
        assertThat(categoryRepository.count()).isEqualTo(categoriesBefore);
        assertThat(announcementRepository.count()).isEqualTo(announcementsBefore);
    }

    @Test
    void seedFillsOnlyMissingProducts() {
        // 删掉一个供应商代发商品（无卡密池），再播种只应补这一个，不碰其他商品
        Product views = findProduct("1K Youtube Views");
        productDetailRepository.deleteById(views.getId());
        productRepository.deleteById(views.getId());
        assertThat(productRepository.count()).isEqualTo(56);

        DemoCatalogueSeeder.SeedResult result = seeder.seedDetailed();

        assertThat(result.created()).isEqualTo(1);
        assertThat(result.skipped()).isEqualTo(56);
        assertThat(productRepository.count()).isEqualTo(57);
        assertThat(findProduct("1K Youtube Views").getPrice()).isEqualByComparingTo("1.95");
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
