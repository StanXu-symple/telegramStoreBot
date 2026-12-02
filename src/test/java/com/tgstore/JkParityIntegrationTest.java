package com.tgstore;

import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.DataDirConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.PaymentConstants;
import com.tgstore.constant.SecurityConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.constant.TelegramApiConstants;
import com.tgstore.model.entity.Category;
import com.tgstore.model.entity.Product;
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.entity.TgUser;
import com.tgstore.model.enums.AnnouncementType;
import com.tgstore.model.enums.BalanceLogType;
import com.tgstore.model.enums.DeliveryType;
import com.tgstore.model.enums.MembershipLevel;
import com.tgstore.model.enums.OrderStatus;
import com.tgstore.model.enums.PaymentMethod;
import com.tgstore.model.enums.TicketStatus;
import com.tgstore.model.enums.UsdtNetwork;
import com.tgstore.repository.UserReferralRepository;
import com.tgstore.service.AnnouncementService;
import com.tgstore.service.FavoriteService;
import com.tgstore.service.LanguageService;
import com.tgstore.service.MembershipService;
import com.tgstore.service.OrderService;
import com.tgstore.service.ProductService;
import com.tgstore.service.ReferralService;
import com.tgstore.service.ResellerApiService;
import com.tgstore.service.SystemSettingService;
import com.tgstore.service.SecretCrypto;
import com.tgstore.service.TgUserService;
import com.tgstore.service.TicketService;
import com.tgstore.telegram.TelegramApiClient;
import com.tgstore.telegram.TelegramDtos;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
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
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Jk Digital 对等功能集成测试：会员等级、邀请、USDT 精确金额、工单、语言、收藏、
 * 分销商 API、公告，以及 Webhook 层面的新指令行为（未知指令静默忽略等）。
 */
@SpringBootTest
@AutoConfigureMockMvc
class JkParityIntegrationTest {

    private static Path tempDataDir;

    /** 仅供测试使用的随机加密密钥（每次运行重新生成，不提交任何真实密钥）。 */
    private static final String TEST_SECRET_ENCRYPTION_KEY = Base64.getEncoder()
            .encodeToString(new SecureRandom().generateSeed(32));

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws Exception {
        tempDataDir = Files.createTempDirectory("tg-store-jk-parity-test-");
        registry.add(DataDirConstants.PROP_DATA_DIR, () -> tempDataDir.toAbsolutePath().toString());
        registry.add(SecretCrypto.ENV_SECRET_ENCRYPTION_KEY, () -> TEST_SECRET_ENCRYPTION_KEY);
        // Startup validation requires the initial admin password to be >= 12 chars and not a default (audit C2); test uses a randomly generated strong password
        registry.add("app.default-admin.username", () -> TestAdminCredentials.USERNAME);
        registry.add("app.default-admin.password", () -> TestAdminCredentials.PASSWORD);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SystemSettingService settingService;

    @Autowired
    private ProductService productService;

    @Autowired
    private TgUserService tgUserService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private MembershipService membershipService;

    @Autowired
    private ReferralService referralService;

    @Autowired
    private FavoriteService favoriteService;

    @Autowired
    private TicketService ticketService;

    @Autowired
    private LanguageService languageService;

    @Autowired
    private ResellerApiService resellerApiService;

    @Autowired
    private AnnouncementService announcementService;

    @Autowired
    private UserReferralRepository userReferralRepository;

    @MockBean
    private TelegramApiClient telegramApiClient;

    @Test
    void membershipLevelProgressesWithSpending() {
        TgUser user = tgUserService.upsertFromTelegram(200001L, "level_user", "Level", "User");
        MembershipService.MembershipInfo info = membershipService.membershipInfo(user.getId());
        assertThat(info.level()).isEqualTo(MembershipLevel.BRONZE);
        assertThat(info.amountToNext()).isEqualByComparingTo("500");
        assertThat(info.totalOrders()).isZero();

        Category cat = productService.saveCategory(null, "等级测试分类", null, 1, true);
        Product manualProd = productService.saveProduct(
                null, cat.getId(), "等级测试商品", null, new BigDecimal("600.00"),
                DeliveryType.MANUAL, 10, 1, 5, 1, true);
        StoreOrder order = orderService.createProductOrder(user.getId(), manualProd.getId(), 1, PaymentMethod.MANUAL);
        orderService.confirmPayment(order.getOrderNo(), "PROOF-1", "测试确认");

        MembershipService.MembershipInfo after = membershipService.membershipInfo(user.getId());
        assertThat(after.level()).isEqualTo(MembershipLevel.SILVER);
        assertThat(after.cumulativeSpend()).isEqualByComparingTo("600.00");
        assertThat(after.amountToNext()).isEqualByComparingTo("1400");
        assertThat(after.totalOrders()).isEqualTo(1);
        assertThat(after.waitingDelivery()).isEqualTo(1);
        assertThat(after.pendingPayment()).isZero();
        assertThat(after.completed()).isZero();
    }

    @Test
    void inviteLinkAndReferralRecording() {
        String link = referralService.buildInviteLink("my_store_bot", 12345L);
        assertThat(link).isEqualTo("https://t.me/my_store_bot?start=ref_12345");

        TgUser referrer = tgUserService.upsertFromTelegram(200011L, "referrer", "Ref", "Errer");
        TgUser invited = tgUserService.upsertFromTelegram(200012L, "invited", "Inv", "Ited");
        referralService.recordReferral(invited.getId(), referrer.getId());
        assertThat(referralService.inviteCount(referrer.getId())).isEqualTo(1);
        // 重复登记不重复计数
        referralService.recordReferral(invited.getId(), referrer.getId());
        assertThat(referralService.inviteCount(referrer.getId())).isEqualTo(1);
        // 自邀不登记
        referralService.recordReferral(referrer.getId(), referrer.getId());
        assertThat(referralService.inviteCount(referrer.getId())).isEqualTo(1);
        assertThat(userReferralRepository.findByTgUserId(invited.getId())).isPresent();
    }

    @Test
    void usdtExactAmountUniquenessAndMatching() {
        TgUser user = tgUserService.upsertFromTelegram(200021L, "usdt_user", "Usdt", "User");
        Category cat = productService.saveCategory(null, "USDT 测试分类", null, 1, true);
        Product manualProd = productService.saveProduct(
                null, cat.getId(), "USDT 测试商品", null, new BigDecimal("25.00"),
                DeliveryType.MANUAL, 10, 1, 5, 1, true);

        StoreOrder first = orderService.createProductOrder(user.getId(), manualProd.getId(), 1,
                PaymentMethod.USDT, UsdtNetwork.BEP20);
        assertThat(first.getPayCurrency()).isEqualTo("USDT-BEP20");
        // 25.00 × 0.14 = 3.50，精确金额加 0.0001 后缀
        assertThat(first.getPayAmount()).isEqualByComparingTo("3.5001");
        assertThat(first.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);

        StoreOrder second = orderService.createProductOrder(user.getId(), manualProd.getId(), 1,
                PaymentMethod.USDT, UsdtNetwork.BEP20);
        // 同网络同金额冲突时后缀递增
        assertThat(second.getPayAmount()).isEqualByComparingTo("3.5002");

        // 不同网络互不干扰
        StoreOrder tonOrder = orderService.createProductOrder(user.getId(), manualProd.getId(), 1,
                PaymentMethod.USDT, UsdtNetwork.TON);
        assertThat(tonOrder.getPayCurrency()).isEqualTo("USDT-TON");
        assertThat(tonOrder.getPayAmount()).isEqualByComparingTo("3.5001");

        // 精确金额匹配：命中第一单
        Optional<StoreOrder> matched = orderService.confirmPaymentByExactAmount(
                UsdtNetwork.BEP20, new BigDecimal("3.5001"), "TX-EXACT-1");
        assertThat(matched).isPresent();
        assertThat(matched.get().getOrderNo()).isEqualTo(first.getOrderNo());
        assertThat(matched.get().getStatus()).isEqualTo(OrderStatus.PAID_WAITING_DELIVERY);

        // 未命中金额返回空，不产生状态变更
        assertThat(orderService.confirmPaymentByExactAmount(
                UsdtNetwork.BEP20, new BigDecimal("3.5009"), "TX-EXACT-9")).isEmpty();
        // 网络不匹配也不命中
        assertThat(orderService.confirmPaymentByExactAmount(
                UsdtNetwork.POLYGON, new BigDecimal("3.5002"), "TX-EXACT-2")).isEmpty();
    }

    @Test
    void usdtOrderExpiresInFifteenMinutesByDefault() {
        TgUser user = tgUserService.upsertFromTelegram(200031L, "expire_user", "Expire", "User");
        Category cat = productService.saveCategory(null, "过期测试分类", null, 1, true);
        Product manualProd = productService.saveProduct(
                null, cat.getId(), "过期测试商品", null, new BigDecimal("10.00"),
                DeliveryType.MANUAL, 10, 1, 5, 1, true);
        StoreOrder order = orderService.createProductOrder(user.getId(), manualProd.getId(), 1,
                PaymentMethod.USDT, UsdtNetwork.BEP20);
        LocalDateTime now = LocalDateTime.now();
        assertThat(order.getExpiresAt()).isAfter(now.plusMinutes(14));
        assertThat(order.getExpiresAt()).isBefore(now.plusMinutes(16));
    }

    @Test
    void rechargeBoundsFollowSettings() {
        TgUser user = tgUserService.upsertFromTelegram(200041L, "recharge_user", "Recharge", "User");
        // 默认上下限 0 ~ 500
        StoreOrder ok = orderService.createRechargeOrder(user.getId(), new BigDecimal("500.00"), PaymentMethod.USDT);
        assertThat(ok.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThatThrownBy(() -> orderService.createRechargeOrder(user.getId(), new BigDecimal("500.01"), PaymentMethod.USDT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> orderService.createRechargeOrder(user.getId(), new BigDecimal("10.123"), PaymentMethod.USDT))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> orderService.createRechargeOrder(user.getId(), new BigDecimal("-1"), PaymentMethod.USDT))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void ticketLifecycle() {
        TgUser user = tgUserService.upsertFromTelegram(200051L, "ticket_user", "Ticket", "User");
        var ticket = ticketService.createTicket(user.getId(), "支付问题", "我付了款但订单没到账");
        assertThat(ticket.getTicketNo()).matches("#[A-Z0-9]{8}");
        assertThat(ticket.getStatus()).isEqualTo(TicketStatus.OPEN);
        assertThat(ticketService.listOpenTicketsByUser(user.getId())).hasSize(1);
        assertThat(ticketService.listReplies(ticket.getId())).hasSize(1);

        assertThat(ticketService.addAdminReply(ticket, "已核对，正在处理")).isTrue();
        assertThat(ticketService.getById(ticket.getId()).getStatus()).isEqualTo(TicketStatus.REPLIED);
        assertThat(ticketService.addUserFollowup(ticket, "补充：交易哈希是 abc123")).isTrue();
        assertThat(ticketService.getById(ticket.getId()).getStatus()).isEqualTo(TicketStatus.OPEN);

        ticketService.closeTicket(ticket);
        assertThat(ticketService.getById(ticket.getId()).getStatus()).isEqualTo(TicketStatus.CLOSED);
        assertThat(ticketService.listOpenTicketsByUser(user.getId())).isEmpty();
        // 已关闭工单不再接受回复
        assertThat(ticketService.addAdminReply(ticket, "迟到的回复")).isFalse();
    }

    @Test
    void languageSwitchAndNotifications() {
        TgUser user = tgUserService.upsertFromTelegram(200061L, "lang_user", "Lang", "User");
        assertThat(languageService.getLanguage(user.getId())).isEqualTo(MessageConstants.DEFAULT_LANGUAGE_CODE);
        assertThat(languageService.setLanguage(user.getId(), "en")).isTrue();
        assertThat(languageService.getLanguage(user.getId())).isEqualTo("en");
        assertThat(languageService.setLanguage(user.getId(), "xx")).isFalse();
        assertThat(languageService.getLanguage(user.getId())).isEqualTo("en");
        assertThat(languageService.languageDisplayName("en")).isEqualTo("English");

        assertThat(languageService.notificationsEnabled(user.getId())).isTrue();
        assertThat(languageService.toggleNotifications(user.getId())).isFalse();
        assertThat(languageService.toggleNotifications(user.getId())).isTrue();
    }

    @Test
    void favoritesToggleAndList() {
        TgUser user = tgUserService.upsertFromTelegram(200071L, "fav_user", "Fav", "User");
        Category cat = productService.saveCategory(null, "收藏测试分类", null, 1, true);
        Product product = productService.saveProduct(
                null, cat.getId(), "收藏测试商品", null, new BigDecimal("9.99"),
                DeliveryType.MANUAL, 5, 1, 5, 1, true);
        assertThat(favoriteService.isFavorite(user.getId(), product.getId())).isFalse();
        assertThat(favoriteService.toggleFavorite(user.getId(), product.getId())).isTrue();
        assertThat(favoriteService.listFavoriteProducts(user.getId())).hasSize(1);
        assertThat(favoriteService.toggleFavorite(user.getId(), product.getId())).isFalse();
        assertThat(favoriteService.listFavoriteProducts(user.getId())).isEmpty();
    }

    @Test
    void resellerApiKeyLifecycle() {
        TgUser user = tgUserService.upsertFromTelegram(200081L, "api_user", "Api", "User");
        String rawKey = resellerApiService.createApiKey(user.getId(), "我的店铺");
        assertThat(rawKey).startsWith(MessageConstants.RESELLER_KEY_PREFIX);
        assertThat(resellerApiService.validateApiKey(rawKey)).isPresent();
        assertThat(resellerApiService.validateApiKey("tgk_00000000000000000000000000000000")).isEmpty();
        assertThat(resellerApiService.validateApiKey(null)).isEmpty();
        assertThat(resellerApiService.docsUrl()).isEqualTo(SettingKeyConstants.DEFAULT_RESELLER_DOCS_URL);

        Long keyId = resellerApiService.listApiKeys(user.getId()).get(0).getId();
        assertThat(resellerApiService.revokeApiKey(user.getId(), keyId)).isTrue();
        assertThat(resellerApiService.validateApiKey(rawKey)).isEmpty();
    }

    @Test
    void announcementsVisibleAndBroadcast() {
        TgUser user = tgUserService.upsertFromTelegram(200091L, "news_user", "News", "User");
        var announcement = announcementService.createAnnouncement(
                AnnouncementType.FLASH_SALE, "闪购：Muse 1B tokens $0.20", "限时 1 天，先到先得");
        assertThat(announcementService.listVisibleAnnouncements())
                .anyMatch(a -> a.getId().equals(announcement.getId()));
        int sent = announcementService.broadcast(announcement);
        assertThat(sent).isGreaterThanOrEqualTo(1);
        assertThat(announcementService.getById(announcement.getId()).getPublishedAt()).isNotNull();
        assertThat(user.getId()).isNotNull();
    }

    @Test
    void supplierDeliveryOrderFlow() {
        TgUser user = tgUserService.upsertFromTelegram(200101L, "supplier_user", "Supplier", "User");
        Category cat = productService.saveCategory(null, "代发测试分类", null, 1, true);
        Product supplierProd = productService.saveProduct(
                null, cat.getId(), "供应商代发商品", null, new BigDecimal("15.00"),
                DeliveryType.SUPPLIER, 3, 1, 5, 1, true);
        assertThat(productService.getAvailableStock(supplierProd)).isEqualTo(3);
        StoreOrder order = orderService.createProductOrder(user.getId(), supplierProd.getId(), 1, PaymentMethod.MANUAL);
        assertThat(order.getDeliveryType()).isEqualTo(DeliveryType.SUPPLIER);
        orderService.confirmPayment(order.getOrderNo(), "PROOF-SUP", "确认");
        assertThat(orderService.getOrder(order.getId()).getStatus()).isEqualTo(OrderStatus.PAID_WAITING_DELIVERY);
        orderService.deliverManualOrder(order.getId(), "账号：test@example.com / 密码：secret", "供应商已发货");
        StoreOrder completed = orderService.getOrder(order.getId());
        assertThat(completed.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        verify(telegramApiClient).notifyUser(eq(200101L), contains(MessageConstants.TG_SUPPLIER_DELIVERED));
    }

    @Test
    void webhookWalletLanguageAndPaysupportCommands() throws Exception {
        when(telegramApiClient.sendMessage(any(), any(), any()))
                .thenReturn(new TelegramDtos.TelegramApiResponse(true, null, null, null));
        String secret = settingService.getSecret(SettingKeyConstants.BOT_WEBHOOK_SECRET);

        postWebhook(secret, 200111L, "/wallet");
        verify(telegramApiClient).sendMessage(eq(200111L), contains("钱包"), any());

        postWebhook(secret, 200112L, "/paysupport");
        verify(telegramApiClient).sendMessage(eq(200112L), contains("支付或退款问题"), any());

        postWebhook(secret, 200113L, "/language");
        verify(telegramApiClient).sendMessage(eq(200113L), contains("请选择语言"), any());
    }

    @Test
    void webhookIgnoresUnknownCommandsAndPlainText() throws Exception {
        clearInvocations(telegramApiClient);
        String secret = settingService.getSecret(SettingKeyConstants.BOT_WEBHOOK_SECRET);

        postWebhook(secret, 200121L, "/foobar");
        postWebhook(secret, 200122L, "你好");
        postWebhook(secret, 200123L, "/cancel");
        verify(telegramApiClient, never()).sendMessage(any(), any(), any());
    }

    @Test
    void webhookStartWithReferralRecordsInvite() throws Exception {
        when(telegramApiClient.sendMessage(any(), any(), any()))
                .thenReturn(new TelegramDtos.TelegramApiResponse(true, null, null, null));
        String secret = settingService.getSecret(SettingKeyConstants.BOT_WEBHOOK_SECRET);

        TgUser referrer = tgUserService.upsertFromTelegram(200131L, "ref_link", "Ref", "Link");
        postWebhook(secret, 200132L, "/start ref_200131");
        TgUser invited = tgUserService.getByTelegramId(200132L).orElseThrow();
        assertThat(userReferralRepository.findByTgUserId(invited.getId()))
                .isPresent()
                .get().satisfies(r -> assertThat(r.getReferrerTgUserId()).isEqualTo(referrer.getId()));
    }

    @Test
    void webhookUsdtExactMatchEndpoint() throws Exception {
        TgUser user = tgUserService.upsertFromTelegram(200141L, "exact_user", "Exact", "User");
        Category cat = productService.saveCategory(null, "精确匹配分类", null, 1, true);
        Product manualProd = productService.saveProduct(
                null, cat.getId(), "精确匹配商品", null, new BigDecimal("25.00"),
                DeliveryType.MANUAL, 10, 1, 5, 1, true);
        StoreOrder order = orderService.createProductOrder(user.getId(), manualProd.getId(), 1,
                PaymentMethod.USDT, UsdtNetwork.BEP20);
        String secret = settingService.getSecret(SettingKeyConstants.PAY_USDT_CALLBACK_SECRET);

        mockMvc.perform(post(ApiPathConstants.USDT_EXACT_MATCH)
                        .header(PaymentConstants.HEADER_USDT_CALLBACK_SECRET, secret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"network": "BEP20", "amount": "3.5001", "tx_hash": "TX-WEB-1"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.order_no").value(order.getOrderNo()));
        assertThat(orderService.getOrder(order.getId()).getStatus()).isEqualTo(OrderStatus.PAID_WAITING_DELIVERY);

        // 未命中金额返回 404
        mockMvc.perform(post(ApiPathConstants.USDT_EXACT_MATCH)
                        .header(PaymentConstants.HEADER_USDT_CALLBACK_SECRET, secret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"network": "BEP20", "amount": "9.9999", "tx_hash": "TX-WEB-9"}
                                """))
                .andExpect(status().isNotFound());

        // 密钥错误返回 403
        mockMvc.perform(post(ApiPathConstants.USDT_EXACT_MATCH)
                        .header(PaymentConstants.HEADER_USDT_CALLBACK_SECRET, "wrong-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"network": "BEP20", "amount": "3.5001"}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void newAdminPagesRenderAndTicketReplyWorks() throws Exception {
        mockMvc.perform(get(ApiPathConstants.ADMIN_TICKETS)).andExpect(status().isOk());
        mockMvc.perform(get(ApiPathConstants.ADMIN_ANNOUNCEMENTS)).andExpect(status().isOk());

        TgUser user = tgUserService.upsertFromTelegram(200151L, "admin_ticket_user", "Admin", "Ticket");
        var ticket = ticketService.createTicket(user.getId(), "后台回复测试", "请问到账了吗");
        mockMvc.perform(post(ApiPathConstants.ADMIN_TICKETS + "/" + ticket.getId() + "/reply")
                        .with(csrf())
                        .param("content", "已到账，请查收"))
                .andExpect(status().is3xxRedirection());
        assertThat(ticketService.getById(ticket.getId()).getStatus()).isEqualTo(TicketStatus.REPLIED);
        verify(telegramApiClient).notifyUser(eq(200151L), contains("已到账，请查收"));
    }

    @Test
    void resellerApiRequiresKeyAndListsProducts() throws Exception {
        TgUser user = tgUserService.upsertFromTelegram(200161L, "reseller_user", "Reseller", "User");
        String rawKey = resellerApiService.createApiKey(user.getId(), "测试密钥");

        mockMvc.perform(get(ApiPathConstants.RESELLER_BASE + ApiPathConstants.RESELLER_PRODUCTS_SUB))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get(ApiPathConstants.RESELLER_BASE + ApiPathConstants.RESELLER_PRODUCTS_SUB)
                        .header(MessageConstants.RESELLER_KEY_HEADER, rawKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.products").isArray());
        mockMvc.perform(get(ApiPathConstants.RESELLER_BASE + ApiPathConstants.RESELLER_DOCS_SUB))
                .andExpect(status().isOk());
    }

    private void postWebhook(String secret, Long telegramId, String text) throws Exception {
        String payload = """
                {
                  "update_id": 9001,
                  "message": {
                    "message_id": 1,
                    "from": {"id": %d, "username": "test_user", "first_name": "Test"},
                    "chat": {"id": %d, "type": "private"},
                    "text": "%s"
                  }
                }
                """.formatted(telegramId, telegramId, text);
        mockMvc.perform(post(ApiPathConstants.TELEGRAM_WEBHOOK)
                        .header(TelegramApiConstants.HEADER_SECRET_TOKEN, secret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk());
    }
}
