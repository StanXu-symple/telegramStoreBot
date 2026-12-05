package com.tgstore;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.DataDirConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.SecurityConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.CardKey;
import com.tgstore.model.entity.Category;
import com.tgstore.model.entity.Product;
import com.tgstore.model.entity.ProductDetail;
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.entity.TgUser;
import com.tgstore.model.enums.BalanceLogType;
import com.tgstore.model.enums.CardBatchAction;
import com.tgstore.model.enums.CardDispatchMode;
import com.tgstore.model.enums.CardExportPostAction;
import com.tgstore.model.enums.CardKeyStatus;
import com.tgstore.model.enums.DeliveryType;
import com.tgstore.model.enums.OrderStatus;
import com.tgstore.model.enums.PaymentMethod;
import com.tgstore.model.enums.ProductForm;
import com.tgstore.repository.CardKeyRepository;
import com.tgstore.repository.CategoryRepository;
import com.tgstore.repository.ProductDetailRepository;
import com.tgstore.repository.ProductRepository;
import com.tgstore.repository.StoreOrderRepository;
import com.tgstore.service.DataPortabilityService;
import com.tgstore.service.OrderService;
import com.tgstore.service.ProductService;
import com.tgstore.service.SecretCrypto;
import com.tgstore.service.SystemSettingService;
import com.tgstore.service.TgUserService;
import com.tgstore.telegram.TelegramApiClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 商品管理「发货设置」标签页（仅保留卡密自动发货）与独立「卡密管理」页面集成测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
class AdminDeliveryTabAndCardManagementTest {

    private static Path tempDataDir;

    /** 仅供测试使用的随机加密密钥 */
    private static final String TEST_SECRET_ENCRYPTION_KEY = Base64.getEncoder()
            .encodeToString(new SecureRandom().generateSeed(32));

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws Exception {
        tempDataDir = Files.createTempDirectory("tg-store-delivery-cards-test-");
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
    private OrderService orderService;

    @Autowired
    private TgUserService tgUserService;

    @Autowired
    private SystemSettingService settingService;

    @Autowired
    private DataPortabilityService dataPortabilityService;

    @Autowired
    private StoreOrderRepository orderRepository;

    @Autowired
    private CardKeyRepository cardKeyRepository;

    @Autowired
    private ProductDetailRepository productDetailRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @MockBean
    private TelegramApiClient telegramApiClient;

    @BeforeEach
    void cleanDatabase() {
        orderRepository.deleteAll();
        cardKeyRepository.deleteAll();
        productDetailRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void productsModalIncludesDeliveryTabEnforcesAutoCardOnlyAndPersistsDeliverySettings() throws Exception {
        Category cat = productService.saveCategory(null, "游戏点卡", "🎮", "官方直充兑换码", 1, true);

        // 1. 商品页渲染「基本信息 / 发货设置 / 商品详情」三 Tab 及商品简称输入框，且不包含人工发货或供应商代发选项
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-tab-target=\"basic\"")))
                .andExpect(content().string(containsString("data-tab-target=\"delivery\"")))
                .andExpect(content().string(containsString("data-tab-target=\"detail\"")))
                .andExpect(content().string(containsString("id=\"prodFieldShortName\"")))
                .andExpect(content().string(containsString("仅支持卡密发货")))
                .andExpect(content().string(containsString("id=\"prodFieldCardDispatchMode\"")))
                .andExpect(content().string(containsString("id=\"prodFieldDeliveryMessage\"")))
                .andExpect(content().string(not(containsString("人工发货（后台手动填写内容）"))))
                .andExpect(content().string(not(containsString("供应商代发（供应商完成订单"))));

        // 2. 即使请求参数传入 MANUAL，保存商品接口也强制收敛为 AUTO_CARD，并保存商品简称、出卡顺序与发货留言
        mockMvc.perform(post(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SAVE_SUB)
                        .with(csrf())
                        .param("categoryId", String.valueOf(cat.getId()))
                        .param("name", "Steam $20 美区官方钱包充值兑换码")
                        .param("shortName", "Steam $20")
                        .param("icon", "🎮")
                        .param("price", "19.80")
                        .param("sortOrder", "1")
                        .param("deliveryType", DeliveryType.MANUAL.name())
                        .param("productForm", ProductForm.CDK.name())
                        .param("cardDispatchMode", CardDispatchMode.LIFO.name())
                        .param("deliveryMessage", "兑换地址：https://store.steampowered.com/account/redeemwalletcode\r\n请勿泄露激活码 <tag>")
                        .param("duration", "永久有效")
                        .param("warranty", "官方质保")
                        .param("enabled", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB));

        Product saved = productRepository.findByName("Steam $20 美区官方钱包充值兑换码").orElseThrow();
        assertThat(saved.getShortName()).isEqualTo("Steam $20");
        assertThat(saved.getEffectiveShortName()).isEqualTo("Steam $20");
        assertThat(saved.getDeliveryType()).isEqualTo(DeliveryType.AUTO_CARD);
        assertThat(saved.getManualStock()).isZero();

        ProductDetail detail = productService.getProductDetail(saved.getId());
        assertThat(detail).isNotNull();
        assertThat(detail.getForm()).isEqualTo(ProductForm.CDK);
        assertThat(detail.getEffectiveCardDispatchMode()).isEqualTo(CardDispatchMode.LIFO);
        assertThat(detail.getDeliveryMessage()).doesNotContain("\r")
                .contains("redeemwalletcode", "<tag>");

        // 新增一个未填写商品简称的商品，验证商城 gt-bank-headline 优先展示商品简称、为空时回退完整商品名称
        Product fallbackProd = productService.saveProduct(
                null, cat.getId(), "游戏点卡 PlayStation Plus 12个月港服会员", "   ", "🎮", "无简称商品",
                new BigDecimal("49.90"), DeliveryType.AUTO_CARD, 0, 1, 5, 2, true);
        assertThat(fallbackProd.getShortName()).isNull();
        assertThat(fallbackProd.getEffectiveShortName()).isEqualTo("游戏点卡 PlayStation Plus 12个月港服会员");

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_HOME_SUB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.heroCards[0].title").value("Steam $20"))
                .andExpect(jsonPath("$.heroCards[1].title").value("游戏点卡 PlayStation Plus 12个月港服会员"))
                .andExpect(jsonPath("$.productCards[0].shortName").value("Steam $20"))
                .andExpect(jsonPath("$.productCards[0].cardHeadline").value("Steam $20"))
                .andExpect(jsonPath("$.productCards[1].shortName").doesNotExist())
                .andExpect(jsonPath("$.productCards[1].cardHeadline").value("游戏点卡 PlayStation Plus 12个月港服会员"));

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + "/products/" + saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productCard.name").value("Steam $20 美区官方钱包充值兑换码"))
                .andExpect(jsonPath("$.productCard.shortName").value("Steam $20"))
                .andExpect(jsonPath("$.productCard.cardHeadline").value("Steam $20"));

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + "/products/" + fallbackProd.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productCard.shortName").doesNotExist())
                .andExpect(jsonPath("$.productCard.cardHeadline").value("游戏点卡 PlayStation Plus 12个月港服会员"));

        // 3. 支持按出卡顺序、商品简称与发货留言关键词筛选，并支持 productTab=delivery 直链激活「发货设置」Tab
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB)
                        .param("cardDispatchMode", CardDispatchMode.LIFO.name())
                        .param("keyword", "redeemwalletcode"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Steam $20 美区官方钱包充值兑换码")))
                .andExpect(content().string(containsString("简称: Steam $20")))
                .andExpect(content().string(containsString("data-short-name=\"Steam $20\"")))
                .andExpect(content().string(containsString("新卡先发")))
                .andExpect(content().string(containsString("含发货留言")))
                .andExpect(content().string(containsString("data-product-delivery-shortcut=\"true\"")));

        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB)
                        .param("editId", String.valueOf(saved.getId()))
                        .param("productTab", AdminViewConstants.PRODUCT_TAB_DELIVERY))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-auto-open=\"true\"")))
                .andExpect(content().string(containsString("/admin/cards?productId=" + saved.getId())));
    }

    @Test
    void dispatchModesLockedCardIsolationAndDeliveryMessageSnapshotWorkEndToEnd() {
        settingService.updateSettings(Map.of(
                SettingKeyConstants.PAY_BALANCE_ENABLED, SettingKeyConstants.VALUE_TRUE,
                SettingKeyConstants.PAY_USDT_ENABLED, SettingKeyConstants.VALUE_TRUE
        ), SettingKeyConstants.CATEGORY_PAYMENT);

        Category cat = productService.saveCategory(null, "AI 专区", "🤖", "自动发卡测试", 1, true);
        Product prod = productService.saveProduct(null, cat.getId(), "Claude 兑换卡", "🤖", "描述",
                new BigDecimal("10.00"), DeliveryType.AUTO_CARD, 0, 1, 5, 1, true);
        productService.saveProductDetail(prod.getId(), ProductForm.CARD_KEY, "7天", "1个月",
                CardDispatchMode.LIFO, "请在 https://claude.ai 激活 <VIP>");

        productService.importCards(prod.getId(), "CDK-FIRST\nCDK-SECOND\nCDK-THIRD", "批次A", true);
        List<CardKey> initialCards = productService.listCardsByProduct(prod.getId());
        // listCardsByProduct 按 id 倒序：0=CDK-THIRD, 1=CDK-SECOND, 2=CDK-FIRST
        CardKey thirdCard = initialCards.get(0);
        assertThat(thirdCard.getCardContent()).isEqualTo("CDK-THIRD");

        // 锁定最新卡密 CDK-THIRD 后，可用库存减为 2，且 LIFO 新卡先发应跳过锁定卡密而发 CDK-SECOND
        productService.lockCard(thirdCard.getId());
        assertThat(productService.getAvailableStock(prod)).isEqualTo(2);

        TgUser buyer = tgUserService.upsertFromTelegram(910001L, "card_buyer", "Card", "Buyer");
        tgUserService.changeBalance(buyer.getId(), new BigDecimal("100.00"),
                BalanceLogType.ADMIN_ADJUST, "INIT", "测试充值");

        reset(telegramApiClient);
        StoreOrder lifoPending = orderService.createProductOrder(buyer.getId(), prod.getId(), 1, PaymentMethod.USDT);
        StoreOrder lifoOrder = orderService.confirmPayment(lifoPending.getOrderNo(), "TX-LIFO-001", "确认到账");
        assertThat(lifoOrder.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(lifoOrder.getDeliveryContent()).isEqualTo("CDK-SECOND");
        assertThat(lifoOrder.getDeliveryMessage()).isEqualTo("请在 https://claude.ai 激活 <VIP>");

        // 验证 Telegram 发货通知同时携带卡密与 HTML 转义后的发货留言
        ArgumentCaptor<String> tgMsgCaptor = ArgumentCaptor.forClass(String.class);
        verify(telegramApiClient, atLeastOnce()).notifyUser(eq(910001L), tgMsgCaptor.capture());
        assertThat(tgMsgCaptor.getValue())
                .contains("CDK-SECOND")
                .contains("📌 发货留言：")
                .contains("请在 https://claude.ai 激活 &lt;VIP&gt;")
                .doesNotContain("<VIP>");

        // 后续管理员修改商品发货留言，不应篡改历史订单快照；解锁 CDK-THIRD 并切换为 FIFO 旧卡先发应发 CDK-FIRST
        productService.unlockCard(thirdCard.getId());
        productService.saveProductDetail(prod.getId(), ProductForm.CARD_KEY, "7天", "1个月",
                CardDispatchMode.FIFO, "第二版新发货留言");
        assertThat(orderService.getOrder(lifoOrder.getId()).getDeliveryMessage())
                .isEqualTo("请在 https://claude.ai 激活 <VIP>");

        StoreOrder fifoOrder = orderService.createProductOrder(buyer.getId(), prod.getId(), 1, PaymentMethod.BALANCE);
        assertThat(fifoOrder.getDeliveryContent()).isEqualTo("CDK-FIRST");
        assertThat(fifoOrder.getDeliveryMessage()).isEqualTo("第二版新发货留言");

        // 切换为 RANDOM 随机发卡，提取剩余最后一张可用卡密 CDK-THIRD
        productService.saveProductDetail(prod.getId(), ProductForm.CARD_KEY, "7天", "1个月",
                CardDispatchMode.RANDOM, "随机发卡留言");
        StoreOrder randomOrder = orderService.createProductOrder(buyer.getId(), prod.getId(), 1, PaymentMethod.BALANCE);
        assertThat(randomOrder.getDeliveryContent()).isEqualTo("CDK-THIRD");
        assertThat(productService.getAvailableStock(prod)).isZero();
    }

    @Test
    void cardsPageRequiresAuthentication() throws Exception {
        mockMvc.perform(get(ApiPathConstants.ADMIN_CARDS))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**" + SecurityConstants.LOGIN_PATH));
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void standaloneCardManagementSupportsImportDedupEditLockBatchFilterExportAndBackupRestore() throws Exception {
        settingService.updateSettings(Map.of(
                SettingKeyConstants.PAY_BALANCE_ENABLED, SettingKeyConstants.VALUE_TRUE
        ), SettingKeyConstants.CATEGORY_PAYMENT);

        Category cat = productService.saveCategory(null, "流媒体专区", "🎬", "会员卡密", 1, true);
        Product netflix = productService.saveProduct(null, cat.getId(), "Netflix 1个月4K独享月卡", "NF 4K月卡", "🎬", "4K UHD",
                new BigDecimal("15.00"), DeliveryType.AUTO_CARD, 0, 1, 10, 1, true);
        productService.saveProductDetail(netflix.getId(), ProductForm.ACCOUNT, "30天", "1个月",
                CardDispatchMode.RANDOM, "请使用独立 Profile 观看");

        // 1. 旧版 /admin/products/{id}/cards 兼容跳转至独立 /admin/cards?productId={id}
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + "/products/" + netflix.getId() + "/cards"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ApiPathConstants.ADMIN_CARDS + "?productId=" + netflix.getId()));

        // 2. 批量导入卡密（开启去重过滤：自动忽略输入内重复行 NF-001）
        mockMvc.perform(post(ApiPathConstants.ADMIN_CARDS + ApiPathConstants.CARD_IMPORT_SUB)
                        .with(csrf())
                        .param("productId", String.valueOf(netflix.getId()))
                        .param("note", "2026-12官方批次")
                        .param("deduplicate", "true")
                        .param("rawCards", "NF-001\nNF-002\nNF-001\nNF-003\nNF-004\n"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ApiPathConstants.ADMIN_CARDS + "?productId=" + netflix.getId()))
                .andExpect(flash().attribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                        containsString("成功导入 4 条卡密（已自动过滤重复卡密 1 条）")));

        // 再次导入包含库存池已存在卡密 NF-002 时，同样自动去重跳过
        mockMvc.perform(post(ApiPathConstants.ADMIN_CARDS + ApiPathConstants.CARD_IMPORT_SUB)
                        .with(csrf())
                        .param("productId", String.valueOf(netflix.getId()))
                        .param("note", "补货批次")
                        .param("deduplicate", "true")
                        .param("rawCards", "NF-002\nNF-005"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                        containsString("成功导入 1 条卡密（已自动过滤重复卡密 1 条）")));

        List<CardKey> allCards = productService.listCardsByProduct(netflix.getId());
        assertThat(allCards).hasSize(5);

        // 3. 购买消耗 1 张卡密以构造已售出关联订单记录
        ProductService.CardInventoryStats statsBeforeBuy = productService.getCardInventoryStats(netflix.getId());
        assertThat(statsBeforeBuy.available()).isEqualTo(5);

        TgUser buyer = tgUserService.upsertFromTelegram(920002L, "nf_buyer", "Nf", "Buyer");
        tgUserService.changeBalance(buyer.getId(), new BigDecimal("50.00"),
                BalanceLogType.ADMIN_ADJUST, "INIT", "测试余额");
        StoreOrder order = orderService.createProductOrder(buyer.getId(), netflix.getId(), 1, PaymentMethod.BALANCE);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.COMPLETED);

        CardKey soldCard = cardKeyRepository.findByOrderId(order.getId()).get(0);
        CardKey editableCard = productService.listCardsByProduct(netflix.getId()).stream()
                .filter(c -> c.getStatus() == CardKeyStatus.AVAILABLE)
                .findFirst()
                .orElseThrow();

        // 4. 在线编辑未售卡密成功；编辑已售出卡密被安全拦截
        mockMvc.perform(post(ApiPathConstants.ADMIN_CARDS + ApiPathConstants.CARD_EDIT_SUB)
                        .with(csrf())
                        .param("id", String.valueOf(editableCard.getId()))
                        .param("productId", String.valueOf(netflix.getId()))
                        .param("cardContent", "NF-EDITED-999")
                        .param("note", "人工校对备注")
                        .param("returnProductId", String.valueOf(netflix.getId())))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_CARD_UPDATED));

        CardKey updatedCard = productService.getCard(editableCard.getId());
        assertThat(updatedCard.getCardContent()).isEqualTo("NF-EDITED-999");
        assertThat(updatedCard.getNote()).isEqualTo("人工校对备注");

        mockMvc.perform(post(ApiPathConstants.ADMIN_CARDS + ApiPathConstants.CARD_EDIT_SUB)
                        .with(csrf())
                        .param("id", String.valueOf(soldCard.getId()))
                        .param("productId", String.valueOf(netflix.getId()))
                        .param("cardContent", "TAMPERED"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute(AdminViewConstants.ATTR_ERROR_MESSAGE, MessageConstants.ERR_CARD_CANNOT_EDIT));

        // 5. 单条锁定 / 解锁 与 批量锁定 / 批量删除（同时勾选已售卡密时自动保护跳过已售卡密）
        mockMvc.perform(post(ApiPathConstants.ADMIN_CARDS + "/" + editableCard.getId() + "/lock")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_CARD_LOCKED));
        assertThat(productService.getCard(editableCard.getId()).getStatus()).isEqualTo(CardKeyStatus.LOCKED);

        mockMvc.perform(post(ApiPathConstants.ADMIN_CARDS + "/" + editableCard.getId() + "/unlock")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_CARD_UNLOCKED));
        assertThat(productService.getCard(editableCard.getId()).getStatus()).isEqualTo(CardKeyStatus.AVAILABLE);

        // 批量锁定 editableCard + soldCard（锁定 1 条可用，跳过 1 条已售）
        mockMvc.perform(post(ApiPathConstants.ADMIN_CARDS + ApiPathConstants.CARD_BATCH_SUB)
                        .with(csrf())
                        .param("action", CardBatchAction.LOCK.name())
                        .param("cardIds", String.valueOf(editableCard.getId()), String.valueOf(soldCard.getId())))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                        containsString("成功锁定 1 条可用卡密（跳过非可用状态 1 条）")));
        assertThat(productService.getCard(editableCard.getId()).getStatus()).isEqualTo(CardKeyStatus.LOCKED);

        // 6. 多条件筛选页面渲染：按订单号检索命中已售卡密，按备注检索命中编辑卡密
        mockMvc.perform(get(ApiPathConstants.ADMIN_CARDS)
                        .param("orderNo", order.getOrderNo()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"cardImportModal\"")))
                .andExpect(content().string(containsString("id=\"cardEditModal\"")))
                .andExpect(content().string(containsString("id=\"cardExportModal\"")))
                .andExpect(content().string(containsString(order.getOrderNo())))
                .andExpect(content().string(containsString(soldCard.getCardContent())))
                .andExpect(content().string(not(containsString("NF-EDITED-999"))));

        mockMvc.perform(get(ApiPathConstants.ADMIN_CARDS)
                        .param("productId", String.valueOf(netflix.getId()))
                        .param("status", CardKeyStatus.LOCKED.name())
                        .param("note", "人工校对"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("NF-EDITED-999")));

        // 7. 导出卡密：GET 只读导出不改变状态；POST 指定 postAction=LOCK 自动锁定本次导出的可用卡密
        MvcResult readOnlyExport = mockMvc.perform(get(ApiPathConstants.ADMIN_CARDS + ApiPathConstants.CARD_EXPORT_SUB)
                        .param("productId", String.valueOf(netflix.getId()))
                        .param("status", CardKeyStatus.AVAILABLE.name()))
                .andExpect(status().isOk())
                .andReturn();
        String exportedTxt = readOnlyExport.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(exportedTxt.split("\n")).hasSize(3);
        assertThat(productService.getAvailableStock(netflix)).isEqualTo(3);

        // 解锁 NF-EDITED-999 后验证备份导出与无损恢复（含发货设置与卡密备注）
        productService.unlockCard(editableCard.getId());
        byte[] catBackup = dataPortabilityService.exportCategoriesJson();
        byte[] prodBackup = dataPortabilityService.exportProductsJson();

        // POST 导出并自动锁定全部可用卡密
        mockMvc.perform(post(ApiPathConstants.ADMIN_CARDS + ApiPathConstants.CARD_EXPORT_SUB)
                        .with(csrf())
                        .param("productId", String.valueOf(netflix.getId()))
                        .param("status", CardKeyStatus.AVAILABLE.name())
                        .param("postAction", CardExportPostAction.LOCK.name()))
                .andExpect(status().isOk());
        assertThat(productService.getAvailableStock(netflix)).isZero();

        // 批量删除已锁定的 4 张卡密，同时传入已售卡密验证已售卡密不被误删
        List<String> allIds = productService.listCardsByProduct(netflix.getId()).stream()
                .map(c -> String.valueOf(c.getId()))
                .toList();
        mockMvc.perform(post(ApiPathConstants.ADMIN_CARDS + ApiPathConstants.CARD_BATCH_SUB)
                        .with(csrf())
                        .param("action", CardBatchAction.DELETE.name())
                        .param("cardIds", allIds.toArray(new String[0])))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                        containsString("成功删除 4 条未售卡密（保护跳过已预占/已售出 1 条）")));
        assertThat(productService.listCardsByProduct(netflix.getId())).hasSize(1);

        // 8. 清空后通过 JSON 备份导入无损恢复商品「发货设置」与未售卡密备注
        orderRepository.deleteAll();
        cardKeyRepository.deleteAll();
        productDetailRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();

        mockMvc.perform(multipart(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_CATEGORIES_IMPORT_SUB)
                        .file(new MockMultipartFile("file", "cat.json", "application/json", catBackup))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(multipart(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_IMPORT_SUB)
                        .file(new MockMultipartFile("file", "prod.json", "application/json", prodBackup))
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());

        Product restoredProduct = productService.getProduct(netflix.getId());
        assertThat(restoredProduct.getShortName()).isEqualTo("NF 4K月卡");
        ProductDetail restoredDetail = productService.getProductDetail(netflix.getId());
        assertThat(restoredDetail.getEffectiveCardDispatchMode()).isEqualTo(CardDispatchMode.RANDOM);
        assertThat(restoredDetail.getDeliveryMessage()).isEqualTo("请使用独立 Profile 观看");
        CardKey restoredEdited = productService.getCard(editableCard.getId());
        assertThat(restoredEdited.getCardContent()).isEqualTo("NF-EDITED-999");
        assertThat(restoredEdited.getNote()).isEqualTo("人工校对备注");
    }
}
