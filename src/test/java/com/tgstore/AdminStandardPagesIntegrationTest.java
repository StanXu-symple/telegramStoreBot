package com.tgstore;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.DataDirConstants;
import com.tgstore.constant.SecurityConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.Announcement;
import com.tgstore.model.entity.Category;
import com.tgstore.model.entity.Product;
import com.tgstore.model.enums.AnnouncementType;
import com.tgstore.model.enums.DeliveryType;
import com.tgstore.model.enums.ProductForm;
import com.tgstore.model.enums.ProductIconPreset;
import com.tgstore.repository.AnnouncementRepository;
import com.tgstore.repository.CategoryRepository;
import com.tgstore.repository.ProductDetailRepository;
import com.tgstore.repository.ProductRepository;
import com.tgstore.service.AnnouncementService;
import com.tgstore.service.ProductService;
import com.tgstore.service.SecretCrypto;
import com.tgstore.service.SystemSettingService;
import com.tgstore.telegram.TelegramApiClient;
import com.tgstore.telegram.TelegramBotUpdateService;
import com.tgstore.telegram.TelegramDtos;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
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
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 管理端标准列表页（查询条件 + 数据表格 + 弹框表单）集成测试。
 * <p>覆盖 {@code /admin/categories}、{@code /admin/products}、{@code /admin/announcements}
 * 三个页面的多条件筛选、空参数兼容、弹框结构与回填属性、直链 {@code editId} 自动弹框以及公告编辑保存。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
class AdminStandardPagesIntegrationTest {

    private static Path tempDataDir;

    /** 仅供测试使用的随机加密密钥（每次运行重新生成，不提交真实密钥） */
    private static final String TEST_SECRET_ENCRYPTION_KEY = Base64.getEncoder()
            .encodeToString(new SecureRandom().generateSeed(32));

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws Exception {
        tempDataDir = Files.createTempDirectory("tg-store-admin-pages-test-");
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
    private ProductDetailRepository productDetailRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private AnnouncementRepository announcementRepository;

    @Autowired
    private SystemSettingService settingService;

    @Autowired
    private TelegramBotUpdateService telegramBotUpdateService;

    @MockBean
    private TelegramApiClient telegramApiClient;

    @BeforeEach
    void cleanCatalogAndAnnouncements() {
        productDetailRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        announcementRepository.deleteAll();
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void categoriesPageSupportsQueryFilterModalAndDirectEditLink() throws Exception {
        Category enabledCat = productService.saveCategory(null, "AI 会员账号", "ChatGPT 与 Claude 独享", 1, true);
        productService.saveCategory(null, "已归档礼品卡", "暂停展示的历史分类", 2, false);
        productService.saveProduct(null, enabledCat.getId(), "ChatGPT Plus", "独享月卡",
                new BigDecimal("19.90"), DeliveryType.AUTO_CARD, 0, 1, 5, 1, true);

        // 1. 全量页：包含查询栏、表格、新增弹框与确认弹框、统计数及脚本引入
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_CATEGORIES_SUB))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"categoryModal\"")))
                .andExpect(content().string(containsString("id=\"confirmModal\"")))
                .andExpect(content().string(containsString("/js/admin-modal.js")))
                .andExpect(content().string(containsString("AI 会员账号")))
                .andExpect(content().string(containsString("已归档礼品卡")))
                .andExpect(content().string(containsString("1 个商品")))
                .andExpect(content().string(containsString("0 个商品")));

        // 2. 空字符串参数提交（模拟下拉选“全部状态”提交查询）
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_CATEGORIES_SUB)
                        .param("keyword", "")
                        .param("enabled", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("共 2 条")));

        // 3. 关键词 + 状态联合筛选
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_CATEGORIES_SUB)
                        .param("keyword", "chatgpt")
                        .param("enabled", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("AI 会员账号")))
                .andExpect(content().string(not(containsString("已归档礼品卡"))))
                .andExpect(content().string(containsString("筛选结果 1 / 2 条")));

        // 4. 兼容 editId 直链自动打开编辑弹框
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_CATEGORIES_SUB)
                        .param("editId", String.valueOf(enabledCat.getId())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-auto-open=\"true\"")))
                .andExpect(content().string(containsString("编辑分类 #" + enabledCat.getId())));
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void productsPageSupportsMultiCriteriaFilterAndModalDetailAttributes() throws Exception {
        Category streaming = productService.saveCategory(null, "流媒体会员", "影音订阅", 1, true);
        Category tools = productService.saveCategory(null, "效率工具", "办公与开发", 2, true);

        Product netflix = productService.saveProduct(null, streaming.getId(), "Netflix 4K 独享", "稳定不掉线",
                new BigDecimal("12.50"), DeliveryType.AUTO_CARD, 0, 1, 10, 1, true);
        productService.saveProductDetail(netflix.getId(), ProductForm.ACCOUNT, "full warranty", "1 个月");

        Product cursor = productService.saveProduct(null, tools.getId(), "Cursor Pro 代充", "需人工开通",
                new BigDecimal("22.00"), DeliveryType.MANUAL, 8, 1, 3, 2, false);
        productService.saveProductDetail(cursor.getId(), ProductForm.SLOT, "28 天质保", "12 个月");

        // 1. 全量页：表格中展示规格标签，编辑按钮携带完整回填属性
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"productModal\"")))
                .andExpect(content().string(containsString("data-product-form=\"ACCOUNT\"")))
                .andExpect(content().string(containsString("data-duration=\"1 个月\"")))
                .andExpect(content().string(containsString("data-warranty=\"full warranty\"")))
                .andExpect(content().string(containsString("Netflix 4K 独享")))
                .andExpect(content().string(containsString("Cursor Pro 代充")));

        // 2. 空查询参数提交兼容性
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB)
                        .param("keyword", "")
                        .param("categoryId", "")
                        .param("deliveryType", "")
                        .param("enabled", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("共 2 条")));

        // 3. 多条件组合筛选（支持命中扩展保修字段 + 分类 + 发货方式 + 上架状态）
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB)
                        .param("keyword", "28 天质保")
                        .param("categoryId", String.valueOf(tools.getId()))
                        .param("deliveryType", DeliveryType.MANUAL.name())
                        .param("enabled", "false"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Cursor Pro 代充")))
                .andExpect(content().string(not(containsString("Netflix 4K 独享"))))
                .andExpect(content().string(containsString("筛选结果 1 / 2 条")));

        // 4. 兼容 editId 直链自动弹出编辑弹框
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB)
                        .param("editId", String.valueOf(netflix.getId())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-auto-open=\"true\"")))
                .andExpect(content().string(containsString("编辑商品 #" + netflix.getId())));
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void announcementsPageSupportsFilterAndModalCreateAndEdit() throws Exception {
        Announcement published = announcementService.createAnnouncement(
                AnnouncementType.RESTOCK, "GPT Plus 大量补货", "现货充足，下单自动发卡");
        published.setPublishedAt(LocalDateTime.now().minusHours(1));
        announcementRepository.save(published);

        Announcement draft = announcementService.createAnnouncement(
                AnnouncementType.FLASH_SALE, "周末闪购活动", "全场会员立减 20%");

        // 1. 按类型与推送状态筛选（已推送）
        mockMvc.perform(get(ApiPathConstants.ADMIN_ANNOUNCEMENTS)
                        .param("keyword", "补货")
                        .param("type", AnnouncementType.RESTOCK.name())
                        .param("publishStatus", AdminViewConstants.PUBLISH_STATUS_PUBLISHED))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"announcementModal\"")))
                .andExpect(content().string(containsString("GPT Plus 大量补货")))
                .andExpect(content().string(not(containsString("周末闪购活动"))))
                .andExpect(content().string(containsString("筛选结果 1 / 2 条")));

        // 2. 按未推送状态筛选
        mockMvc.perform(get(ApiPathConstants.ADMIN_ANNOUNCEMENTS)
                        .param("publishStatus", AdminViewConstants.PUBLISH_STATUS_UNPUBLISHED))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("周末闪购活动")))
                .andExpect(content().string(not(containsString("GPT Plus 大量补货"))));

        // 3. 通过弹框表单 POST 编辑既有公告，校验内容更新且保留原推送时间
        LocalDateTime originalPublishedAt = published.getPublishedAt();
        mockMvc.perform(post(ApiPathConstants.ADMIN_ANNOUNCEMENTS + ApiPathConstants.ANNOUNCEMENT_SAVE_SUB)
                        .with(csrf())
                        .param("id", String.valueOf(published.getId()))
                        .param("type", AnnouncementType.PRICE_DROP.name())
                        .param("title", "GPT Plus 限时降价")
                        .param("content", "单价已下调，老用户同享"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ApiPathConstants.ADMIN_ANNOUNCEMENTS));

        Announcement updated = announcementService.getById(published.getId());
        assertThat(updated).isNotNull();
        assertThat(updated.getType()).isEqualTo(AnnouncementType.PRICE_DROP);
        assertThat(updated.getTitle()).isEqualTo("GPT Plus 限时降价");
        assertThat(updated.getContent()).isEqualTo("单价已下调，老用户同享");
        assertThat(updated.getPublishedAt()).isEqualTo(originalPublishedAt);

        // 4. 校验静态弹框脚本可访问且 editId 直链自动弹出
        mockMvc.perform(get("/js/admin-modal.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("handleCategoryModalTrigger")));

        mockMvc.perform(get(ApiPathConstants.ADMIN_ANNOUNCEMENTS)
                        .param("editId", String.valueOf(draft.getId())))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-auto-open=\"true\"")))
                .andExpect(content().string(containsString("编辑公告 #" + draft.getId())));
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void productsPageSupportsDiverseIconPickerSaveAndValidation() throws Exception {
        Category aiCat = productService.saveCategory(null, "AI 会员", "智能大模型工具", 1, true);

        // 1. 保存带预设图标的新商品（🤖）
        mockMvc.perform(post(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SAVE_SUB)
                        .with(csrf())
                        .param("categoryId", String.valueOf(aiCat.getId()))
                        .param("name", "Claude Pro 独享")
                        .param("icon", ProductIconPreset.ROBOT.getSymbol())
                        .param("price", "21.99")
                        .param("deliveryType", DeliveryType.AUTO_CARD.name())
                        .param("enabled", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB));

        Product saved = productRepository.findByName("Claude Pro 独享").orElseThrow();
        assertThat(saved.getIcon()).isEqualTo("🤖");
        assertThat(saved.getEffectiveIcon()).isEqualTo("🤖");

        // 2. 页面渲染包含图标选择器、分组标签、表格图标徽章与编辑回填 data-icon
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"productIconPicker\"")))
                .andExpect(content().string(containsString("AI与软件")))
                .andExpect(content().string(containsString("影音阅读")))
                .andExpect(content().string(containsString("游戏充值")))
                .andExpect(content().string(containsString("账号与网络")))
                .andExpect(content().string(containsString("data-icon=\"🤖\"")))
                .andExpect(content().string(containsString("product-icon-badge")));

        // 3. 编辑修改为自定义 Emoji（🍿）并验证持久化
        mockMvc.perform(post(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SAVE_SUB)
                        .with(csrf())
                        .param("id", String.valueOf(saved.getId()))
                        .param("categoryId", String.valueOf(aiCat.getId()))
                        .param("name", "Claude Pro 独享")
                        .param("icon", "🍿")
                        .param("price", "21.99")
                        .param("deliveryType", DeliveryType.AUTO_CARD.name())
                        .param("enabled", "true"))
                .andExpect(status().is3xxRedirection());

        Product edited = productService.getProduct(saved.getId());
        assertThat(edited.getIcon()).isEqualTo("🍿");
        assertThat(edited.getEffectiveIcon()).isEqualTo("🍿");

        // 4. 清空图标则回退至默认图标 📦
        mockMvc.perform(post(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SAVE_SUB)
                        .with(csrf())
                        .param("id", String.valueOf(saved.getId()))
                        .param("categoryId", String.valueOf(aiCat.getId()))
                        .param("name", "Claude Pro 独享")
                        .param("icon", "   ")
                        .param("price", "21.99")
                        .param("deliveryType", DeliveryType.AUTO_CARD.name())
                        .param("enabled", "true"))
                .andExpect(status().is3xxRedirection());

        Product reset = productService.getProduct(saved.getId());
        assertThat(reset.getIcon()).isNull();
        assertThat(reset.getEffectiveIcon()).isEqualTo(ProductIconPreset.DEFAULT_ICON);

        // 5. 超长文本误填入图标字段被安全拦截并返回错误提示
        mockMvc.perform(post(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SAVE_SUB)
                        .with(csrf())
                        .param("id", String.valueOf(saved.getId()))
                        .param("categoryId", String.valueOf(aiCat.getId()))
                        .param("name", "Claude Pro 独享")
                        .param("icon", "this-is-way-too-long-for-an-icon-string")
                        .param("price", "21.99")
                        .param("deliveryType", DeliveryType.AUTO_CARD.name())
                        .param("enabled", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute(AdminViewConstants.ATTR_ERROR_MESSAGE, containsString("不能超过 16 个字符")));
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void categoriesPageSupportsDiverseIconPickerSaveAndValidation() throws Exception {
        // 1. 新建带预设图标的分类（🎬）
        mockMvc.perform(post(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_CATEGORIES_SAVE_SUB)
                        .with(csrf())
                        .param("name", "影音娱乐")
                        .param("icon", ProductIconPreset.CLAPPER.getSymbol())
                        .param("description", "Netflix 与 Disney+ 订阅")
                        .param("sortOrder", "1")
                        .param("enabled", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_CATEGORIES_SUB));

        Category saved = categoryRepository.findAllByOrderBySortOrderAscIdAsc().stream()
                .filter(c -> "影音娱乐".equals(c.getName()))
                .findFirst()
                .orElseThrow();
        assertThat(saved.getIcon()).isEqualTo("🎬");
        assertThat(saved.getEffectiveIcon()).isEqualTo("🎬");

        // 2. 分类页渲染包含图标选择器、表格图标与编辑回填 data-icon；商品页分类下拉同步展示图标
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_CATEGORIES_SUB))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"categoryIconPicker\"")))
                .andExpect(content().string(containsString("data-default-icon=\"📁\"")))
                .andExpect(content().string(containsString("data-icon=\"🎬\"")))
                .andExpect(content().string(containsString("AI与软件")));

        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("🎬 影音娱乐")));

        // 3. 编辑修改为自定义 Emoji（🍿）并验证持久化
        mockMvc.perform(post(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_CATEGORIES_SAVE_SUB)
                        .with(csrf())
                        .param("id", String.valueOf(saved.getId()))
                        .param("name", "影音娱乐")
                        .param("icon", "🍿")
                        .param("description", "Netflix 与 Disney+ 订阅")
                        .param("sortOrder", "1")
                        .param("enabled", "true"))
                .andExpect(status().is3xxRedirection());

        Category edited = productService.getCategory(saved.getId());
        assertThat(edited.getIcon()).isEqualTo("🍿");
        assertThat(edited.getEffectiveIcon()).isEqualTo("🍿");

        // 4. 清空图标则回退至默认分类图标 📁
        mockMvc.perform(post(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_CATEGORIES_SAVE_SUB)
                        .with(csrf())
                        .param("id", String.valueOf(saved.getId()))
                        .param("name", "影音娱乐")
                        .param("icon", "  ")
                        .param("description", "Netflix 与 Disney+ 订阅")
                        .param("sortOrder", "1")
                        .param("enabled", "true"))
                .andExpect(status().is3xxRedirection());

        Category reset = productService.getCategory(saved.getId());
        assertThat(reset.getIcon()).isNull();
        assertThat(reset.getEffectiveIcon()).isEqualTo(ProductIconPreset.DEFAULT_CATEGORY_ICON);

        // 5. 超长文本误填入分类图标字段被安全拦截
        mockMvc.perform(post(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_CATEGORIES_SAVE_SUB)
                        .with(csrf())
                        .param("id", String.valueOf(saved.getId()))
                        .param("name", "影音娱乐")
                        .param("icon", "this-is-way-too-long-for-category-icon")
                        .param("sortOrder", "1")
                        .param("enabled", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute(AdminViewConstants.ATTR_ERROR_MESSAGE, containsString("不能超过 16 个字符")));
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void settingsPageUsesTabsAndPersistsCategoryColumnsWithoutCrossTabOverwrite() throws Exception {
        // 预设已有 Bot 与商城配置
        settingService.updateSettings(Map.of(
                SettingKeyConstants.STORE_NAME, "原始商城名",
                SettingKeyConstants.BOT_TOKEN, "bot-token-keep-9999",
                SettingKeyConstants.BOT_WEBHOOK_URL, "https://shop.example.com/api/telegram/webhook",
                SettingKeyConstants.BOT_WEBHOOK_SECRET, "webhook-secret-keep-8888"
        ), SettingKeyConstants.CATEGORY_BOT);

        // 1. 访问设置页，验证 5 个主 Tab、4 个支付子 Tab 及分类列数配置项存在
        mockMvc.perform(get(ApiPathConstants.ADMIN_SETTINGS)
                        .param("tab", AdminViewConstants.SETTINGS_TAB_PAYMENTS)
                        .param("payTab", AdminViewConstants.PAY_SUBTAB_USDT))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-tab-target=\"store\"")))
                .andExpect(content().string(containsString("data-tab-target=\"bot\"")))
                .andExpect(content().string(containsString("data-tab-target=\"payments\"")))
                .andExpect(content().string(containsString("data-tab-target=\"membership\"")))
                .andExpect(content().string(containsString("data-tab-target=\"security\"")))
                .andExpect(content().string(containsString("name=\"categoryColumns\"")))
                .andExpect(content().string(containsString("data-tab-target=\"usdt\"")))
                .andExpect(content().string(containsString("value=\"usdt\"")));

        // 2. 提交「商城与展示」Tab：更新商城名与分类列数（2 列），不得破坏 Bot Token 与 Webhook
        mockMvc.perform(post(ApiPathConstants.ADMIN_SETTINGS + ApiPathConstants.SETTINGS_STORE_SUB)
                        .with(csrf())
                        .param("storeName", "星辰数字商城")
                        .param("storeCurrency", "USD")
                        .param("orderExpireMinutes", "25")
                        .param("categoryColumns", "2")
                        .param("announceChannel", "@star_shop")
                        .param("welcomeMessage", "欢迎光临")
                        .param("helpMessage", "自助购买说明")
                        .param("supportContact", "@star_support"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ApiPathConstants.ADMIN_SETTINGS))
                .andExpect(flash().attribute(AdminViewConstants.ATTR_ACTIVE_TAB, AdminViewConstants.SETTINGS_TAB_STORE));

        assertThat(settingService.get(SettingKeyConstants.STORE_NAME, "")).isEqualTo("星辰数字商城");
        assertThat(settingService.getRaw(SettingKeyConstants.BOT_CATEGORY_COLUMNS)).isEqualTo("2");
        assertThat(settingService.getSecret(SettingKeyConstants.BOT_TOKEN)).isEqualTo("bot-token-keep-9999");
        assertThat(settingService.getRaw(SettingKeyConstants.BOT_WEBHOOK_URL))
                .isEqualTo("https://shop.example.com/api/telegram/webhook");

        // 3. 越界列数（99）提交时自动安全收敛至最大值 3 列
        mockMvc.perform(post(ApiPathConstants.ADMIN_SETTINGS + ApiPathConstants.SETTINGS_STORE_SUB)
                        .with(csrf())
                        .param("storeName", "星辰数字商城")
                        .param("storeCurrency", "USD")
                        .param("orderExpireMinutes", "25")
                        .param("categoryColumns", "99"))
                .andExpect(status().is3xxRedirection());
        assertThat(settingService.getRaw(SettingKeyConstants.BOT_CATEGORY_COLUMNS)).isEqualTo("3");

        // 4. 提交「Bot 与 Webhook」Tab（不含商城字段）：不覆盖已保存的商城名与分类列数，且回显 bot Tab
        mockMvc.perform(post(ApiPathConstants.ADMIN_SETTINGS + ApiPathConstants.SETTINGS_BOT_SUB)
                        .with(csrf())
                        .param("botUsername", "star_store_bot")
                        .param("webhookUrl", "https://new.example.com/api/telegram/webhook")
                        .param("rateLimitPerSecond", "5")
                        .param("proxyEnabled", "false")
                        .param("proxyHost", "127.0.0.1")
                        .param("proxyPort", "7890"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ApiPathConstants.ADMIN_SETTINGS))
                .andExpect(flash().attribute(AdminViewConstants.ATTR_ACTIVE_TAB, AdminViewConstants.SETTINGS_TAB_BOT));

        assertThat(settingService.get(SettingKeyConstants.STORE_NAME, "")).isEqualTo("星辰数字商城");
        assertThat(settingService.getRaw(SettingKeyConstants.BOT_CATEGORY_COLUMNS)).isEqualTo("3");
        assertThat(settingService.getRaw(SettingKeyConstants.BOT_USERNAME)).isEqualTo("star_store_bot");

        // 5. 提交「支付渠道」Tab 携带 activePayTab=gateway，重定向后自动回显 gateway 子 Tab
        mockMvc.perform(post(ApiPathConstants.ADMIN_SETTINGS + ApiPathConstants.SETTINGS_PAYMENTS_SUB)
                        .with(csrf())
                        .param("balanceEnabled", "true")
                        .param("activePayTab", AdminViewConstants.PAY_SUBTAB_GATEWAY))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ApiPathConstants.ADMIN_SETTINGS))
                .andExpect(flash().attribute(AdminViewConstants.ATTR_ACTIVE_TAB, AdminViewConstants.SETTINGS_TAB_PAYMENTS))
                .andExpect(flash().attribute(AdminViewConstants.ATTR_ACTIVE_PAY_TAB, AdminViewConstants.PAY_SUBTAB_GATEWAY));
    }

    @Test
    void telegramCategoriesRespectConfiguredColumnLayoutAndIcons() {
        productService.saveCategory(null, "AI 工具", "🤖", "AI", 1, true);
        productService.saveCategory(null, "流媒体", "🎬", "影视", 2, true);
        productService.saveCategory(null, "音乐", "🎵", "音乐", 3, true);
        productService.saveCategory(null, "游戏", "🎮", "游戏", 4, true);
        productService.saveCategory(null, "网络代理", "🌐", "代理", 5, true);

        TelegramDtos.Update shopUpdate = new TelegramDtos.Update(
                9001L,
                new TelegramDtos.Message(
                        10L,
                        new TelegramDtos.TgApiUser(880011L, "layout_tester", "Layout", "Tester"),
                        new TelegramDtos.Chat(880011L, "private"),
                        "/shop",
                        null,
                        null
                ),
                null
        );

        // 1. 每行 2 列：5 个分类应排为 [2, 2, 1] + 末行 [1 个返回主菜单] = 4 行
        settingService.updateSettings(Map.of(SettingKeyConstants.BOT_CATEGORY_COLUMNS, "2"), SettingKeyConstants.CATEGORY_BOT);
        reset(telegramApiClient);
        when(telegramApiClient.sendMessage(eq(880011L), any(), any()))
                .thenReturn(new TelegramDtos.TelegramApiResponse(true, null, null, null));

        telegramBotUpdateService.handleUpdate(shopUpdate);

        ArgumentCaptor<TelegramDtos.InlineKeyboardMarkup> markup2Captor =
                ArgumentCaptor.forClass(TelegramDtos.InlineKeyboardMarkup.class);
        verify(telegramApiClient, atLeastOnce()).sendMessage(eq(880011L), any(), markup2Captor.capture());
        List<List<TelegramDtos.InlineKeyboardButton>> rows2 = markup2Captor.getValue().inlineKeyboard();
        assertThat(rows2).hasSize(4);
        assertThat(rows2.get(0)).hasSize(2);
        assertThat(rows2.get(0).get(0).text()).isEqualTo("🤖 AI 工具");
        assertThat(rows2.get(0).get(1).text()).isEqualTo("🎬 流媒体");
        assertThat(rows2.get(1)).hasSize(2);
        assertThat(rows2.get(2)).hasSize(1);
        assertThat(rows2.get(2).get(0).text()).isEqualTo("🌐 网络代理");
        assertThat(rows2.get(3)).hasSize(1);

        // 2. 切换为每行 3 列：5 个分类应热更新为 [3, 2] + 末行 [1 个返回主菜单] = 3 行
        settingService.updateSettings(Map.of(SettingKeyConstants.BOT_CATEGORY_COLUMNS, "3"), SettingKeyConstants.CATEGORY_BOT);
        reset(telegramApiClient);
        when(telegramApiClient.sendMessage(eq(880011L), any(), any()))
                .thenReturn(new TelegramDtos.TelegramApiResponse(true, null, null, null));

        telegramBotUpdateService.handleUpdate(shopUpdate);

        ArgumentCaptor<TelegramDtos.InlineKeyboardMarkup> markup3Captor =
                ArgumentCaptor.forClass(TelegramDtos.InlineKeyboardMarkup.class);
        verify(telegramApiClient, atLeastOnce()).sendMessage(eq(880011L), any(), markup3Captor.capture());
        List<List<TelegramDtos.InlineKeyboardButton>> rows3 = markup3Captor.getValue().inlineKeyboard();
        assertThat(rows3).hasSize(3);
        assertThat(rows3.get(0)).hasSize(3);
        assertThat(rows3.get(1)).hasSize(2);
        assertThat(rows3.get(2)).hasSize(1);

        // 3. 切换为每行 1 列：5 个分类应为 [1, 1, 1, 1, 1] + 末行 [1 个返回主菜单] = 6 行
        settingService.updateSettings(Map.of(SettingKeyConstants.BOT_CATEGORY_COLUMNS, "1"), SettingKeyConstants.CATEGORY_BOT);
        reset(telegramApiClient);
        when(telegramApiClient.sendMessage(eq(880011L), any(), any()))
                .thenReturn(new TelegramDtos.TelegramApiResponse(true, null, null, null));

        telegramBotUpdateService.handleUpdate(shopUpdate);

        ArgumentCaptor<TelegramDtos.InlineKeyboardMarkup> markup1Captor =
                ArgumentCaptor.forClass(TelegramDtos.InlineKeyboardMarkup.class);
        verify(telegramApiClient, atLeastOnce()).sendMessage(eq(880011L), any(), markup1Captor.capture());
        List<List<TelegramDtos.InlineKeyboardButton>> rows1 = markup1Captor.getValue().inlineKeyboard();
        assertThat(rows1).hasSize(6);
        assertThat(rows1.get(0)).hasSize(1);
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void productsModalSplitsBasicAndTyporaDetailTabsAndSyncsAcrossShopAndTelegram() throws Exception {
        Category cat = productService.saveCategory(null, "尊享会员", "💎", "流金尊享专区", 1, true);
        String typoraDetail = """
                [TOC]

                ## 核心权益说明
                - **独享成品账号**：一人一号不挤线
                - ==30 天全额质保==，异常秒换新
                - [x] 支持全平台登录
                - [ ] 请勿修改主邮箱密码

                | 项目 | 参数 |
                | :--- | :--- |
                | 交付形态 | `EMAIL----PASS` |

                > [!TIP]
                > 付款后可在订单页直接提取卡密。<script>alert(1)</script>
                """;

        // 1. 通过商品保存接口提交含 Typora 语法（含 CRLF 换行）的商品详情
        mockMvc.perform(post(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SAVE_SUB)
                        .with(csrf())
                        .param("categoryId", String.valueOf(cat.getId()))
                        .param("name", "ChatGPT Pro 独享年卡")
                        .param("icon", "🤖")
                        .param("description", typoraDetail.replace("\n", "\r\n"))
                        .param("price", "99.00")
                        .param("deliveryType", DeliveryType.AUTO_CARD.name())
                        .param("enabled", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB));

        Product saved = productRepository.findByName("ChatGPT Pro 独享年卡").orElseThrow();
        assertThat(saved.getDescription()).doesNotContain("\r");
        assertThat(saved.getDescription()).contains("## 核心权益说明", "==30 天全额质保==");

        // 2. 管理端商品页包含「基本信息 / 商品详情」双 Tab、Typora 预览工作台及静态解析引擎脚本
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-tab-group=\"productModal\"")))
                .andExpect(content().string(containsString("data-tab-target=\"basic\"")))
                .andExpect(content().string(containsString("data-tab-target=\"detail\"")))
                .andExpect(content().string(containsString("id=\"typoraWorkbench\"")))
                .andExpect(content().string(containsString("id=\"prodDetailPreview\"")))
                .andExpect(content().string(containsString("/js/typora-markdown.js")))
                .andExpect(content().string(not(containsString(">Typora 详情</span>"))))
                .andExpect(content().string(not(containsString("核心权益说明 · 独享成品账号：一人一号不挤线"))));

        mockMvc.perform(get("/js/typora-markdown.js"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("TyporaMarkdown")));

        // 3. 携带 editId 与 productTab=detail 直链访问时，弹框自动激活「商品详情」Tab
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB)
                        .param("editId", String.valueOf(saved.getId()))
                        .param("productTab", AdminViewConstants.PRODUCT_TAB_DETAIL))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-auto-open=\"true\"")))
                .andExpect(content().string(containsString("已填写")));

        // 4. Web 前台商城详情接口完整返回 Typora 源码，且卡片 highlightText 自动剥离 Markdown 标记
        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + "/products/" + saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productCard.description", containsString("## 核心权益说明")))
                .andExpect(jsonPath("$.productCard.highlightText").value("核心权益说明"));

        // 5. Telegram 端商品详情自动转换为安全 HTML 并彻底转义潜在 <script> 标签
        reset(telegramApiClient);
        when(telegramApiClient.editMessageText(eq(880022L), eq(55L), any(), any()))
                .thenReturn(new TelegramDtos.TelegramApiResponse(true, null, null, null));

        TelegramDtos.Update prodCallback = new TelegramDtos.Update(
                9002L,
                null,
                new TelegramDtos.CallbackQuery(
                        "cb-prod-md",
                        new TelegramDtos.TgApiUser(880022L, "md_buyer", "Md", "Buyer"),
                        new TelegramDtos.Message(
                                55L,
                                null,
                                new TelegramDtos.Chat(880022L, "private"),
                                null,
                                null,
                                null
                        ),
                        "prod:" + saved.getId()
                )
        );
        telegramBotUpdateService.handleUpdate(prodCallback);

        ArgumentCaptor<String> textCaptor = ArgumentCaptor.forClass(String.class);
        verify(telegramApiClient).editMessageText(eq(880022L), eq(55L), textCaptor.capture(), any());
        String tgHtml = textCaptor.getValue();
        assertThat(tgHtml).contains("<b>核心权益说明</b>");
        assertThat(tgHtml).contains("<b>独享成品账号</b>");
        assertThat(tgHtml).contains("<u>30 天全额质保</u>");
        assertThat(tgHtml).contains("✅ 支持全平台登录");
        assertThat(tgHtml).contains("<code>EMAIL----PASS</code>");
        assertThat(tgHtml).contains("&lt;script&gt;alert(1)&lt;/script&gt;");
        assertThat(tgHtml).doesNotContain("<script>");
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void announcementsModalSplitsBasicAndMarkdownTabsAndSyncsAcrossShopAndTelegramBroadcast() throws Exception {
        String mdContent = """
                ## 限时补货通知
                - **ChatGPT Plus 独享月卡**：现货 50 张
                - ==全场秒发==，支持余额抵扣
                - [x] 已开启自动发卡

                > [!IMPORTANT]
                > 遇到问题请提交工单。<img src=x onerror=alert(1)>
                """;

        // 1. 通过公告保存接口提交 Markdown 正文（含 CRLF 换行）
        mockMvc.perform(post(ApiPathConstants.ADMIN_ANNOUNCEMENTS + ApiPathConstants.ANNOUNCEMENT_SAVE_SUB)
                        .with(csrf())
                        .param("type", AnnouncementType.RESTOCK.name())
                        .param("title", "周末大批补货 <VIP>")
                        .param("content", mdContent.replace("\n", "\r\n")))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ApiPathConstants.ADMIN_ANNOUNCEMENTS));

        Announcement savedAnn = announcementService.listAllAnnouncements().get(0);
        assertThat(savedAnn.getContent()).doesNotContain("\r");
        assertThat(savedAnn.getContent()).contains("## 限时补货通知", "==全场秒发==");

        // 2. 管理端公告页包含「基本信息 / 公告正文」双 Tab、Markdown 预览工作台及去语法摘要
        mockMvc.perform(get(ApiPathConstants.ADMIN_ANNOUNCEMENTS))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-tab-group=\"announcementModal\"")))
                .andExpect(content().string(containsString("data-tab-target=\"basic\"")))
                .andExpect(content().string(containsString("data-tab-target=\"detail\"")))
                .andExpect(content().string(containsString("id=\"annTyporaWorkbench\"")))
                .andExpect(content().string(containsString("id=\"annContentPreview\"")))
                .andExpect(content().string(containsString("限时补货通知 · ChatGPT Plus 独享月卡：现货 50 张")));

        // 3. 携带 editId 与 annTab=detail 直链访问时自动激活「公告正文」Tab
        mockMvc.perform(get(ApiPathConstants.ADMIN_ANNOUNCEMENTS)
                        .param("editId", String.valueOf(savedAnn.getId()))
                        .param("annTab", AdminViewConstants.PRODUCT_TAB_DETAIL))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-auto-open=\"true\"")))
                .andExpect(content().string(containsString("已填写")));

        // 4. Web 前台商城公告接口与全局初始化接口同时返回 Markdown 原文 content 与纯文本摘要 summary
        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ANNOUNCEMENTS_SUB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.announcements[0].content", containsString("## 限时补货通知")))
                .andExpect(jsonPath("$.announcements[0].summary", containsString("限时补货通知 · ChatGPT Plus 独享月卡：现货 50 张")));

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_BOOTSTRAP_SUB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pinnedNotice.content", containsString("==全场秒发==")))
                .andExpect(jsonPath("$.pinnedNotice.summary", containsString("限时补货通知")));

        // 5. Telegram 端查看公告详情及后台一键广播均安全渲染 HTML 并彻底转义危险标签
        reset(telegramApiClient);
        when(telegramApiClient.editMessageText(eq(880033L), eq(66L), any(), any()))
                .thenReturn(new TelegramDtos.TelegramApiResponse(true, null, null, null));

        TelegramDtos.Update newsCallback = new TelegramDtos.Update(
                9003L,
                null,
                new TelegramDtos.CallbackQuery(
                        "cb-news-md",
                        new TelegramDtos.TgApiUser(880033L, "news_reader", "News", "Reader"),
                        new TelegramDtos.Message(
                                66L,
                                null,
                                new TelegramDtos.Chat(880033L, "private"),
                                null,
                                null,
                                null
                        ),
                        "news:" + savedAnn.getId()
                )
        );
        telegramBotUpdateService.handleUpdate(newsCallback);

        ArgumentCaptor<String> detailCaptor = ArgumentCaptor.forClass(String.class);
        verify(telegramApiClient).editMessageText(eq(880033L), eq(66L), detailCaptor.capture(), any());
        String tgDetail = detailCaptor.getValue();
        assertThat(tgDetail).contains("<b>周末大批补货 &lt;VIP&gt;</b>");
        assertThat(tgDetail).contains("<b>限时补货通知</b>");
        assertThat(tgDetail).contains("<u>全场秒发</u>");
        assertThat(tgDetail).contains("✅ 已开启自动发卡");
        assertThat(tgDetail).contains("&lt;img src=x onerror=alert(1)&gt;");
        assertThat(tgDetail).doesNotContain("<img");

        reset(telegramApiClient);
        int sent = announcementService.broadcast(savedAnn);
        assertThat(sent).isGreaterThanOrEqualTo(1);
        ArgumentCaptor<String> broadcastCaptor = ArgumentCaptor.forClass(String.class);
        verify(telegramApiClient, atLeastOnce()).notifyUser(eq(880033L), broadcastCaptor.capture());
        String broadcastHtml = broadcastCaptor.getValue();
        assertThat(broadcastHtml).contains("<b>周末大批补货 &lt;VIP&gt;</b>");
        assertThat(broadcastHtml).contains("<b>ChatGPT Plus 独享月卡</b>");
        assertThat(broadcastHtml).doesNotContain("<img");
    }
}
