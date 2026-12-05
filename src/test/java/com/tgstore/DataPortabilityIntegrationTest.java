package com.tgstore;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.DataDirConstants;
import com.tgstore.constant.SecurityConstants;
import com.tgstore.model.entity.Announcement;
import com.tgstore.model.entity.CardKey;
import com.tgstore.model.entity.Category;
import com.tgstore.model.entity.Product;
import com.tgstore.model.entity.ProductDetail;
import com.tgstore.model.enums.AnnouncementType;
import com.tgstore.model.enums.DeliveryType;
import com.tgstore.model.enums.ProductForm;
import com.tgstore.repository.AnnouncementRepository;
import com.tgstore.repository.CardKeyRepository;
import com.tgstore.repository.CategoryRepository;
import com.tgstore.repository.ProductDetailRepository;
import com.tgstore.repository.ProductRepository;
import com.tgstore.service.AnnouncementService;
import com.tgstore.service.ProductService;
import com.tgstore.service.SecretCrypto;
import com.tgstore.telegram.TelegramApiClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 管理端分类、商品、公告三模块原主键无损导入导出（重新部署灾备恢复）端到端集成测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
class DataPortabilityIntegrationTest {

    private static Path tempDataDir;

    /** 仅供测试使用的随机加密密钥 */
    private static final String TEST_SECRET_ENCRYPTION_KEY = Base64.getEncoder()
            .encodeToString(new SecureRandom().generateSeed(32));

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws Exception {
        tempDataDir = Files.createTempDirectory("tg-store-portability-test-");
        registry.add(DataDirConstants.PROP_DATA_DIR, () -> tempDataDir.toAbsolutePath().toString());
        registry.add("app.default-admin.username", () -> TestAdminCredentials.USERNAME);
        registry.add("app.default-admin.password", () -> TestAdminCredentials.PASSWORD);
        registry.add(SecretCrypto.ENV_SECRET_ENCRYPTION_KEY, () -> TEST_SECRET_ENCRYPTION_KEY);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProductService productService;

    @Autowired
    private AnnouncementService announcementService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private ProductDetailRepository productDetailRepository;

    @Autowired
    private CardKeyRepository cardKeyRepository;

    @Autowired
    private AnnouncementRepository announcementRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private TelegramApiClient telegramApiClient;

    @BeforeEach
    void resetDatabaseToFreshState() {
        cardKeyRepository.deleteAll();
        productDetailRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        announcementRepository.deleteAll();
        jdbcTemplate.update("DELETE FROM sqlite_sequence WHERE name IN ('category', 'product', 'card_key', 'announcement')");
    }

    @Test
    void unauthenticatedRequestsToExportAndImportAreRejected() throws Exception {
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_CATEGORIES_EXPORT_SUB))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**" + SecurityConstants.LOGIN_PATH));

        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_EXPORT_SUB))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**" + SecurityConstants.LOGIN_PATH));

        mockMvc.perform(get(ApiPathConstants.ADMIN_ANNOUNCEMENTS + ApiPathConstants.ANNOUNCEMENT_EXPORT_SUB))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**" + SecurityConstants.LOGIN_PATH));

        MockMultipartFile dummy = new MockMultipartFile("file", "backup.json", MediaType.APPLICATION_JSON_VALUE, "{}".getBytes());
        mockMvc.perform(multipart(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_CATEGORIES_IMPORT_SUB)
                        .file(dummy)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**" + SecurityConstants.LOGIN_PATH));
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void exportAndRestoreAcrossFreshRedeploymentPreservesExactPrimaryKeysRelationsAndSequences() throws Exception {
        // 1. 构造具有真实非连续主键断层（模拟线上曾删除过部分历史记录）的分类、商品、卡密与公告数据
        Category cat1 = productService.saveCategory(null, "AI 旗舰会员", "🤖", "ChatGPT 与 Claude 专区", 1, true);
        Category catDeleted = productService.saveCategory(null, "待删过渡分类", null, "制造主键断层", 2, false);
        Category cat3 = productService.saveCategory(null, "流媒体独享", null, "4K 杜比视界影音", 5, false);
        productService.deleteCategory(catDeleted.getId());
        assertThat(cat1.getId()).isEqualTo(1L);
        assertThat(cat3.getId()).isEqualTo(3L);

        String richMarkdownDesc = """
                ## 权益总览
                - **4K HDR 独立车位**：==质保 30 天==
                | 项目 | 说明 |
                | :--- | :--- |
                | PIN 码 | 独立分配 |
                """;
        Product prod1 = productService.saveProduct(
                null, cat1.getId(), "ChatGPT Plus 独享月卡", "💎",
                richMarkdownDesc, new BigDecimal("19.90"), DeliveryType.AUTO_CARD, 0, 1, 5, 1, true);
        ProductDetail savedDetail1 = productService.saveProductDetail(prod1.getId(), ProductForm.ACCOUNT, "30 天全额质保", "1 个月");

        // 制造商品主键与卡密主键的非连续断层
        Product prodGap = productService.saveProduct(
                null, cat1.getId(), "临时占位商品", null, "", new BigDecimal("1.00"),
                DeliveryType.MANUAL, 1, 1, 2, 9, false);
        productRepository.deleteById(prodGap.getId());

        Product prod3 = productService.saveProduct(
                null, cat3.getId(), "Netflix 4K 合租车位", null,
                "人工安排车位与独立 PIN", new BigDecimal("6.50"), DeliveryType.MANUAL, 12, 1, 3, 2, false);
        // 刻意不为 prod3 创建 product_detail，验证 null 扩展规格也能原样恢复

        productService.importCards(prod1.getId(), "CARD-ALPHA-001\nCARD-ALPHA-002\nCARD-ALPHA-003");
        List<CardKey> beforeCards = cardKeyRepository.findByProductIdOrderByIdDesc(prod1.getId());
        // 删除中间一张卡密，制造卡密 ID 断层（保留第 1 张与第 3 张）
        productService.deleteCard(beforeCards.get(1).getId());
        List<CardKey> exportedExpectedCards = cardKeyRepository.findByProductIdOrderByIdDesc(prod1.getId());
        assertThat(exportedExpectedCards).hasSize(2);

        Announcement ann1 = announcementService.createAnnouncement(
                AnnouncementType.RESTOCK, "GPT Plus 现货补货", "## 补货详情\n- **50 张现货**秒发");
        ann1.setPublishedAt(LocalDateTime.of(2026, 12, 5, 12, 30, 45));
        ann1 = announcementRepository.save(ann1);

        Announcement annGap = announcementService.createAnnouncement(
                AnnouncementType.GENERAL, "待删草稿", "制造公告主键断层");
        announcementService.deleteAnnouncement(annGap.getId());

        Announcement ann3 = announcementService.createAnnouncement(
                AnnouncementType.FLASH_SALE, "周末限时闪购", "> [!TIP]\n> 全场立享 9 折");
        assertThat(ann1.getId()).isEqualTo(1L);
        assertThat(ann3.getId()).isEqualTo(3L);

        // 校验三个管理列表页均渲染了导出链接与导入弹框
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_CATEGORIES_SUB))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/admin/categories/export")))
                .andExpect(content().string(containsString("id=\"importDataModal\"")));
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/admin/products/export")))
                .andExpect(content().string(containsString("id=\"importDataModal\"")));
        mockMvc.perform(get(ApiPathConstants.ADMIN_ANNOUNCEMENTS))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/admin/announcements/export")))
                .andExpect(content().string(containsString("id=\"importDataModal\"")));

        // 2. 通过 HTTP 导出端点导出三份真实备份 JSON 文件
        byte[] categoriesBackup = mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_CATEGORIES_EXPORT_SUB))
                .andExpect(status().isOk())
                .andExpect(header().string(AdminViewConstants.HEADER_CONTENT_DISPOSITION, containsString("categories-backup-")))
                .andReturn().getResponse().getContentAsByteArray();

        byte[] productsBackup = mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_EXPORT_SUB))
                .andExpect(status().isOk())
                .andExpect(header().string(AdminViewConstants.HEADER_CONTENT_DISPOSITION, containsString("products-backup-")))
                .andReturn().getResponse().getContentAsByteArray();

        byte[] announcementsBackup = mockMvc.perform(get(ApiPathConstants.ADMIN_ANNOUNCEMENTS + ApiPathConstants.ANNOUNCEMENT_EXPORT_SUB))
                .andExpect(status().isOk())
                .andExpect(header().string(AdminViewConstants.HEADER_CONTENT_DISPOSITION, containsString("announcements-backup-")))
                .andReturn().getResponse().getContentAsByteArray();

        // 3. 彻底清空全部表并重置 sqlite_sequence，100% 还原「全新机器重新部署后空库」状态
        resetDatabaseToFreshState();
        assertThat(categoryRepository.count()).isZero();
        assertThat(productRepository.count()).isZero();
        assertThat(cardKeyRepository.count()).isZero();
        assertThat(announcementRepository.count()).isZero();

        MockMultipartFile catFile = new MockMultipartFile(
                "file", "categories-backup.json", MediaType.APPLICATION_JSON_VALUE, categoriesBackup);
        MockMultipartFile prodFile = new MockMultipartFile(
                "file", "products-backup.json", MediaType.APPLICATION_JSON_VALUE, productsBackup);
        MockMultipartFile annFile = new MockMultipartFile(
                "file", "announcements-backup.json", MediaType.APPLICATION_JSON_VALUE, announcementsBackup);

        // 4. 防呆拦截验证：
        // (a) 未导入分类前先导入商品 -> 友好提示缺失分类 ID [1, 3]，且事务原子回滚不留半截数据
        mockMvc.perform(multipart(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_IMPORT_SUB)
                        .file(prodFile)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB))
                .andExpect(flash().attribute(AdminViewConstants.ATTR_ERROR_MESSAGE, containsString("[1, 3]")));
        assertThat(productRepository.count()).isZero();

        // (b) 在公告页误传分类备份文件 -> 拦截模块不匹配
        mockMvc.perform(multipart(ApiPathConstants.ADMIN_ANNOUNCEMENTS + ApiPathConstants.ANNOUNCEMENT_IMPORT_SUB)
                        .file(catFile)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ApiPathConstants.ADMIN_ANNOUNCEMENTS))
                .andExpect(flash().attribute(AdminViewConstants.ATTR_ERROR_MESSAGE, containsString("类型不匹配")));
        assertThat(announcementRepository.count()).isZero();

        // 5. 按标准顺序依次导入：分类 -> 商品 -> 公告
        mockMvc.perform(multipart(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_CATEGORIES_IMPORT_SUB)
                        .file(catFile)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_CATEGORIES_SUB))
                .andExpect(flash().attribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, containsString("新增 2 条")));

        mockMvc.perform(multipart(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_IMPORT_SUB)
                        .file(prodFile)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB))
                .andExpect(flash().attribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, containsString("新增 2 个")))
                .andExpect(flash().attribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, containsString("恢复未售可用卡密 2 条")));

        mockMvc.perform(multipart(ApiPathConstants.ADMIN_ANNOUNCEMENTS + ApiPathConstants.ANNOUNCEMENT_IMPORT_SUB)
                        .file(annFile)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ApiPathConstants.ADMIN_ANNOUNCEMENTS))
                .andExpect(flash().attribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, containsString("新增 2 条")));

        // 6. 逐字段核验「原封不动恢复」：非连续主键、分类关联外键、图标、Markdown 正文、价格、扩展规格、卡密池与时间戳完全一致
        Category restoredCat1 = productService.getCategory(1L);
        Category restoredCat3 = productService.getCategory(3L);
        assertThat(categoryRepository.findById(2L)).isEmpty();
        assertThat(restoredCat1.getName()).isEqualTo("AI 旗舰会员");
        assertThat(restoredCat1.getIcon()).isEqualTo("🤖");
        assertThat(restoredCat1.getDescription()).isEqualTo("ChatGPT 与 Claude 专区");
        assertThat(restoredCat1.getSortOrder()).isEqualTo(1);
        assertThat(restoredCat1.getEnabled()).isTrue();
        assertThat(restoredCat1.getCreatedAt()).isEqualTo(cat1.getCreatedAt());
        assertThat(restoredCat3.getIcon()).isNull();
        assertThat(restoredCat3.getEnabled()).isFalse();
        assertThat(restoredCat3.getSortOrder()).isEqualTo(5);

        Product restoredProd1 = productService.getProduct(prod1.getId());
        Product restoredProd3 = productService.getProduct(prod3.getId());
        assertThat(productRepository.findById(prodGap.getId())).isEmpty();
        assertThat(restoredProd1.getCategoryId()).isEqualTo(1L);
        assertThat(restoredProd1.getName()).isEqualTo("ChatGPT Plus 独享月卡");
        assertThat(restoredProd1.getIcon()).isEqualTo("💎");
        assertThat(restoredProd1.getDescription()).isEqualTo(prod1.getDescription());
        assertThat(restoredProd1.getPrice()).isEqualByComparingTo("19.90");
        assertThat(restoredProd1.getDeliveryType()).isEqualTo(DeliveryType.AUTO_CARD);
        assertThat(restoredProd1.getMinQuantity()).isEqualTo(1);
        assertThat(restoredProd1.getMaxQuantity()).isEqualTo(5);
        assertThat(restoredProd1.getCreatedAt()).isEqualTo(prod1.getCreatedAt());

        ProductDetail restoredDetail1 = productService.getProductDetail(prod1.getId());
        assertThat(restoredDetail1).isNotNull();
        assertThat(restoredDetail1.getForm()).isEqualTo(ProductForm.ACCOUNT);
        assertThat(restoredDetail1.getWarranty()).isEqualTo("30 天全额质保");
        assertThat(restoredDetail1.getDuration()).isEqualTo("1 个月");
        assertThat(restoredDetail1.getCreatedAt()).isEqualTo(savedDetail1.getCreatedAt());

        assertThat(restoredProd3.getCategoryId()).isEqualTo(3L);
        assertThat(restoredProd3.getDeliveryType()).isEqualTo(DeliveryType.MANUAL);
        assertThat(restoredProd3.getManualStock()).isEqualTo(12);
        assertThat(restoredProd3.getEnabled()).isFalse();
        assertThat(productService.getProductDetail(prod3.getId())).isNull();

        List<CardKey> restoredCards = cardKeyRepository.findByProductIdOrderByIdDesc(prod1.getId());
        assertThat(restoredCards).hasSize(2);
        assertThat(restoredCards.get(0).getId()).isEqualTo(exportedExpectedCards.get(0).getId());
        assertThat(restoredCards.get(0).getCardContent()).isEqualTo("CARD-ALPHA-003");
        assertThat(restoredCards.get(1).getId()).isEqualTo(exportedExpectedCards.get(1).getId());
        assertThat(restoredCards.get(1).getCardContent()).isEqualTo("CARD-ALPHA-001");
        assertThat(productService.getAvailableStock(restoredProd1)).isEqualTo(2);

        Announcement restoredAnn1 = announcementService.getById(1L);
        Announcement restoredAnn3 = announcementService.getById(3L);
        assertThat(announcementService.getById(2L)).isNull();
        assertThat(restoredAnn1.getType()).isEqualTo(AnnouncementType.RESTOCK);
        assertThat(restoredAnn1.getTitle()).isEqualTo("GPT Plus 现货补货");
        assertThat(restoredAnn1.getContent()).isEqualTo(ann1.getContent());
        assertThat(restoredAnn1.getPublishedAt()).isEqualTo(LocalDateTime.of(2026, 12, 5, 12, 30, 45));
        assertThat(restoredAnn3.getPublishedAt()).isNull();

        // 7. 重复导入幂等性验证：二次上传同一批备份文件不会重复插入商品或翻倍卡密库存
        mockMvc.perform(multipart(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_IMPORT_SUB)
                        .file(prodFile)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, containsString("新增 0 个，沿用原主键更新 2 个")));
        assertThat(productRepository.count()).isEqualTo(2L);
        assertThat(cardKeyRepository.count()).isEqualTo(2L);

        // 8. 自增序列水位验证：恢复后在页面常规新建记录，新主键严格从历史最大 ID 之后递增（> 3）
        Category nextCat = productService.saveCategory(null, "恢复后新增分类", "🎮", "游戏充值", 6, true);
        assertThat(nextCat.getId()).isGreaterThan(3L);

        Product nextProd = productService.saveProduct(
                null, nextCat.getId(), "恢复后新增商品", "🎮", "Steam 充值卡",
                new BigDecimal("50.00"), DeliveryType.AUTO_CARD, 0, 1, 10, 1, true);
        assertThat(nextProd.getId()).isGreaterThan(prod3.getId());

        Announcement nextAnn = announcementService.createAnnouncement(
                AnnouncementType.NEW, "恢复后新增公告", "游戏专区全新上线");
        assertThat(nextAnn.getId()).isGreaterThan(3L);
    }
}
