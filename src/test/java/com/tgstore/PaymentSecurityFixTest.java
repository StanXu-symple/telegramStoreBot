package com.tgstore;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.DataDirConstants;
import com.tgstore.service.SecretCrypto;
import java.security.SecureRandom;
import java.util.Base64;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.PaymentConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.Category;
import com.tgstore.model.entity.Product;
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.entity.TgUser;
import com.tgstore.model.enums.DeliveryType;
import com.tgstore.model.enums.OrderStatus;
import com.tgstore.model.enums.PaymentMethod;
import com.tgstore.model.enums.UsdtNetwork;
import com.tgstore.service.OrderService;
import com.tgstore.service.PaymentGatewayService;
import com.tgstore.service.ProductService;
import com.tgstore.service.ResellerApiService;
import com.tgstore.service.SystemSettingService;
import com.tgstore.service.TgUserService;
import com.tgstore.telegram.TelegramApiClient;
import com.tgstore.telegram.TelegramDtos;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 支付回调 / Telegram API 解析 / 分销商密钥安全修复回归测试
 * （安全审计 2026-12-02：H3、H4、M1、M2、M3、M5、L1、L4）。
 */
@SpringBootTest
@AutoConfigureMockMvc
class PaymentSecurityFixTest {

    private static Path tempDataDir;

    /** Test-only random encryption key (regenerated per run; never a real key). */
    private static final String TEST_SECRET_ENCRYPTION_KEY = Base64.getEncoder()
            .encodeToString(new SecureRandom().generateSeed(32));

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws Exception {
        tempDataDir = Files.createTempDirectory("tg-store-payfix-test-");
        registry.add(DataDirConstants.PROP_DATA_DIR, () -> tempDataDir.toAbsolutePath().toString());
        registry.add("app.default-admin.username", () -> TestAdminCredentials.USERNAME);
        registry.add("app.default-admin.password", () -> TestAdminCredentials.PASSWORD);
        registry.add(SecretCrypto.ENV_SECRET_ENCRYPTION_KEY, () -> TEST_SECRET_ENCRYPTION_KEY);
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
    private PaymentGatewayService paymentGatewayService;

    @Autowired
    private ResellerApiService resellerApiService;

    @MockBean
    private TelegramApiClient telegramApiClient;

    private final ObjectMapper objectMapper = new ObjectMapper();

    // ==================== H4：setWebhook 布尔 result 解析 ====================

    @Test
    void setWebhookBooleanResultParses() throws Exception {
        TelegramDtos.TelegramApiResponse resp = objectMapper.readValue(
                "{\"ok\":true,\"result\":true}", TelegramDtos.TelegramApiResponse.class);
        assertThat(resp.ok()).isTrue();
        assertThat(resp.result()).isNotNull();
        assertThat(resp.result().isBoolean()).isTrue();
        assertThat(resp.result().asBoolean()).isTrue();
    }

    @Test
    void objectResultStillParses() throws Exception {
        TelegramDtos.TelegramApiResponse resp = objectMapper.readValue(
                "{\"ok\":true,\"result\":{\"id\":1,\"username\":\"my_store_bot\"}}",
                TelegramDtos.TelegramApiResponse.class);
        assertThat(resp.ok()).isTrue();
        assertThat(resp.result().get("username").asText()).isEqualTo("my_store_bot");
    }

    // ==================== H3 + M1：网关回调金额校验与 POST only ====================

    @Test
    void gatewayNotifyRejectsWrongMoneyAmountAndGet() throws Exception {
        settingService.updateSettings(Map.of(
                SettingKeyConstants.PAY_GATEWAY_ENABLED, SettingKeyConstants.VALUE_TRUE,
                SettingKeyConstants.PAY_GATEWAY_API_URL, "https://pay.example.com/submit",
                SettingKeyConstants.PAY_GATEWAY_MERCHANT_ID, "1001",
                SettingKeyConstants.PAY_GATEWAY_SECRET_KEY, "gw-test-secret"
        ), SettingKeyConstants.CATEGORY_PAYMENT);

        TgUser user = tgUserService.upsertFromTelegram(300001L, "gw_user", "Gw", "User");
        Category cat = productService.saveCategory(null, "网关测试分类", null, 1, true);
        Product prod = productService.saveProduct(
                null, cat.getId(), "网关测试商品", null, new BigDecimal("25.00"),
                DeliveryType.MANUAL, 10, 1, 5, 1, true);
        StoreOrder order = orderService.createProductOrder(user.getId(), prod.getId(), 1, PaymentMethod.THIRD_PARTY);
        assertThat(order.getTotalAmount()).isEqualByComparingTo("25.00");

        // GET 直接拒绝（405）
        mockMvc.perform(get(ApiPathConstants.GATEWAY_NOTIFY)
                        .param(PaymentConstants.PARAM_PID, "1001")
                        .param(PaymentConstants.PARAM_OUT_TRADE_NO, order.getOrderNo())
                        .param(PaymentConstants.PARAM_MONEY, "25.00")
                        .param(PaymentConstants.PARAM_TRADE_STATUS, PaymentConstants.TRADE_STATUS_SUCCESS))
                .andExpect(status().isMethodNotAllowed());

        // 金额不符（签名正确）：拒绝且不确认收款
        mockMvc.perform(post(ApiPathConstants.GATEWAY_NOTIFY)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .params(signedGatewayParams(order.getOrderNo(), "1.00")))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(PaymentConstants.NOTIFY_RESPONSE_FAIL));
        assertThat(orderService.getOrder(order.getId()).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);

        // 金额相符：正常确认
        mockMvc.perform(post(ApiPathConstants.GATEWAY_NOTIFY)
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .params(signedGatewayParams(order.getOrderNo(), "25.00")))
                .andExpect(status().isOk())
                .andExpect(content().string(PaymentConstants.NOTIFY_RESPONSE_SUCCESS));
        assertThat(orderService.getOrder(order.getId()).getStatus()).isEqualTo(OrderStatus.PAID_WAITING_DELIVERY);
    }

    /** 构造一套 MD5 签名正确的网关通知表单参数。 */
    private org.springframework.util.MultiValueMap<String, String> signedGatewayParams(String orderNo, String money) {
        TreeMap<String, String> params = new TreeMap<>();
        params.put(PaymentConstants.PARAM_PID, "1001");
        params.put(PaymentConstants.PARAM_OUT_TRADE_NO, orderNo);
        params.put(PaymentConstants.PARAM_TRADE_NO, "GW-TRADE-1");
        params.put(PaymentConstants.PARAM_MONEY, money);
        params.put(PaymentConstants.PARAM_TRADE_STATUS, PaymentConstants.TRADE_STATUS_SUCCESS);
        String sign = paymentGatewayService.signParams(params, "gw-test-secret");
        org.springframework.util.MultiValueMap<String, String> form = new org.springframework.util.LinkedMultiValueMap<>();
        params.forEach((k, v) -> form.add(k, v));
        form.add(PaymentConstants.PARAM_SIGN, sign);
        return form;
    }

    // ==================== H3 + M2：USDT 回调密钥与 TxHash 去重 ====================

    @Test
    void usdtCallbackRejectsBodySuppliedSecret() throws Exception {
        TgUser user = tgUserService.upsertFromTelegram(300011L, "usdt_body_user", "Body", "User");
        StoreOrder order = orderService.createRechargeOrder(user.getId(), new BigDecimal("10.00"), PaymentMethod.USDT);
        String secret = settingService.getSecret(SettingKeyConstants.PAY_USDT_CALLBACK_SECRET);

        // 密钥只放请求体（请求头缺失）：403
        mockMvc.perform(post(ApiPathConstants.USDT_CALLBACK)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"order_no": "%s", "tx_hash": "TX-BODY-1", "secret": "%s"}
                                """.formatted(order.getOrderNo(), secret)))
                .andExpect(status().isForbidden());
        assertThat(orderService.getOrder(order.getId()).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    @Test
    void usdtCallbackRejectsReusedTxHash() throws Exception {
        TgUser user = tgUserService.upsertFromTelegram(300021L, "usdt_reuse_user", "Reuse", "User");
        StoreOrder first = orderService.createRechargeOrder(user.getId(), new BigDecimal("10.00"), PaymentMethod.USDT);
        StoreOrder second = orderService.createRechargeOrder(user.getId(), new BigDecimal("20.00"), PaymentMethod.USDT);
        String secret = settingService.getSecret(SettingKeyConstants.PAY_USDT_CALLBACK_SECRET);

        // 缺少 TxHash：400
        mockMvc.perform(post(ApiPathConstants.USDT_CALLBACK)
                        .header(PaymentConstants.HEADER_USDT_CALLBACK_SECRET, secret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"order_no": "%s"}
                                """.formatted(first.getOrderNo())))
                .andExpect(status().isBadRequest());

        // 第一单正常确认
        mockMvc.perform(post(ApiPathConstants.USDT_CALLBACK)
                        .header(PaymentConstants.HEADER_USDT_CALLBACK_SECRET, secret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"order_no": "%s", "tx_hash": "TX-REUSE-1"}
                                """.formatted(first.getOrderNo())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));
        assertThat(orderService.getOrder(first.getId()).getStatus()).isEqualTo(OrderStatus.COMPLETED);

        // 同一 TxHash 确认第二单：409，第二单保持待支付
        mockMvc.perform(post(ApiPathConstants.USDT_CALLBACK)
                        .header(PaymentConstants.HEADER_USDT_CALLBACK_SECRET, secret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"order_no": "%s", "tx_hash": "TX-REUSE-1"}
                                """.formatted(second.getOrderNo())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(MessageConstants.ERR_TX_HASH_REUSED));
        assertThat(orderService.getOrder(second.getId()).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);

        // 同一订单重复回调（幂等重放）：仍返回 200，不重复入账
        mockMvc.perform(post(ApiPathConstants.USDT_CALLBACK)
                        .header(PaymentConstants.HEADER_USDT_CALLBACK_SECRET, secret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"order_no": "%s", "tx_hash": "TX-REUSE-1"}
                                """.formatted(first.getOrderNo())))
                .andExpect(status().isOk());
        assertThat(tgUserService.getById(user.getId()).getBalance()).isEqualByComparingTo("10.00");
    }

    @Test
    void usdtExactMatchRejectsReusedTxHashAndRequiresTxHash() throws Exception {
        TgUser user = tgUserService.upsertFromTelegram(300031L, "usdt_exact_user", "Exact", "User");
        Category cat = productService.saveCategory(null, "精确去重分类", null, 1, true);
        Product prod = productService.saveProduct(
                null, cat.getId(), "精确去重商品", null, new BigDecimal("25.00"),
                DeliveryType.MANUAL, 10, 1, 5, 1, true);
        StoreOrder first = orderService.createProductOrder(user.getId(), prod.getId(), 1,
                PaymentMethod.USDT, UsdtNetwork.BEP20);
        StoreOrder second = orderService.createProductOrder(user.getId(), prod.getId(), 1,
                PaymentMethod.USDT, UsdtNetwork.BEP20);
        String secret = settingService.getSecret(SettingKeyConstants.PAY_USDT_CALLBACK_SECRET);

        // 缺少 TxHash：400
        mockMvc.perform(post(ApiPathConstants.USDT_EXACT_MATCH)
                        .header(PaymentConstants.HEADER_USDT_CALLBACK_SECRET, secret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"network": "BEP20", "amount": "%s"}
                                """.formatted(first.getPayAmount().toPlainString())))
                .andExpect(status().isBadRequest());

        // 第一单正常确认
        mockMvc.perform(post(ApiPathConstants.USDT_EXACT_MATCH)
                        .header(PaymentConstants.HEADER_USDT_CALLBACK_SECRET, secret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"network": "BEP20", "amount": "%s", "tx_hash": "TX-EXACT-1"}
                                """.formatted(first.getPayAmount().toPlainString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order_no").value(first.getOrderNo()));

        // 同一 TxHash 匹配第二单：409，第二单保持待支付
        mockMvc.perform(post(ApiPathConstants.USDT_EXACT_MATCH)
                        .header(PaymentConstants.HEADER_USDT_CALLBACK_SECRET, secret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"network": "BEP20", "amount": "%s", "tx_hash": "TX-EXACT-1"}
                                """.formatted(second.getPayAmount().toPlainString())))
                .andExpect(status().isConflict());
        assertThat(orderService.getOrder(second.getId()).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    // ==================== M5：分销商订单列表不含发货内容 ====================

    @Test
    void resellerListOrdersHidesDeliveryContentButPerOrderEndpointReturnsIt() throws Exception {
        TgUser user = tgUserService.upsertFromTelegram(300041L, "reseller_delivery_user", "Reseller", "User");
        TgUser other = tgUserService.upsertFromTelegram(300042L, "reseller_other_user", "Other", "User");
        Category cat = productService.saveCategory(null, "分销发货分类", null, 1, true);
        Product autoProd = productService.saveProduct(
                null, cat.getId(), "分销自动卡密商品", null, new BigDecimal("25.00"),
                DeliveryType.AUTO_CARD, 0, 1, 5, 1, true);
        productService.importCards(autoProd.getId(), "CARD-SECRET-1");
        StoreOrder recharge = orderService.createRechargeOrder(user.getId(), new BigDecimal("100.00"), PaymentMethod.USDT);
        orderService.confirmPayment(recharge.getOrderNo(), "TX-TOPUP-300041", "测试充值");
        StoreOrder autoOrder = orderService.createProductOrder(user.getId(), autoProd.getId(), 1, PaymentMethod.BALANCE);
        assertThat(autoOrder.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(autoOrder.getDeliveryContent()).contains("CARD-SECRET-1");

        String rawKey = resellerApiService.createApiKey(user.getId(), "发货测试密钥");
        String otherKey = resellerApiService.createApiKey(other.getId(), "他人密钥");

        // 列表不含 delivery_content，也不含卡密明文
        mockMvc.perform(get(ApiPathConstants.RESELLER_BASE + ApiPathConstants.RESELLER_ORDERS_SUB)
                        .header(MessageConstants.RESELLER_KEY_HEADER, rawKey))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("delivery_content"))))
                .andExpect(content().string(not(containsString("CARD-SECRET-1"))));

        // 按单拉取：本人可见发货内容
        mockMvc.perform(get(ApiPathConstants.RESELLER_BASE + "/orders/" + autoOrder.getId() + "/delivery")
                        .header(MessageConstants.RESELLER_KEY_HEADER, rawKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order_no").value(autoOrder.getOrderNo()))
                .andExpect(jsonPath("$.delivery_content").value(containsString("CARD-SECRET-1")));

        // 按单拉取：非本人订单 403
        mockMvc.perform(get(ApiPathConstants.RESELLER_BASE + "/orders/" + autoOrder.getId() + "/delivery")
                        .header(MessageConstants.RESELLER_KEY_HEADER, otherKey))
                .andExpect(status().isForbidden());

        // 按单拉取：无密钥 401
        mockMvc.perform(get(ApiPathConstants.RESELLER_BASE + "/orders/" + autoOrder.getId() + "/delivery"))
                .andExpect(status().isUnauthorized());
    }

    // ==================== M3：分销商密钥过期与轮换 ====================

    @Test
    void resellerKeyExpiryAndRotation() {
        TgUser user = tgUserService.upsertFromTelegram(300051L, "reseller_rotate_user", "Rotate", "User");

        // 已过期密钥直接失效
        String expiredKey = resellerApiService.createApiKey(user.getId(), "已过期",
                LocalDateTime.now().minusHours(1));
        assertThat(resellerApiService.validateApiKey(expiredKey)).isEmpty();

        // 轮换：旧密钥失效，新密钥可用
        String rawKey = resellerApiService.createApiKey(user.getId(), "待轮换");
        Long keyId = resellerApiService.listApiKeys(user.getId()).stream()
                .filter(k -> k.getName() != null && k.getName().equals("待轮换"))
                .findFirst().orElseThrow().getId();
        assertThat(resellerApiService.validateApiKey(rawKey)).isPresent();
        String rotated = resellerApiService.rotateApiKey(user.getId(), keyId).orElseThrow();
        assertThat(resellerApiService.validateApiKey(rawKey)).isEmpty();
        assertThat(resellerApiService.validateApiKey(rotated)).isPresent();

        // 存储前缀仅 4 字符（固定 tgk_），不含密钥随机部分
        assertThat(resellerApiService.listApiKeys(user.getId()).get(0).getKeyPrefix())
                .hasSize(4)
                .isEqualTo(MessageConstants.RESELLER_KEY_PREFIX);
    }

    // ==================== L4：订单号随机后缀 ====================

    @Test
    void orderNumberHasLongRandomSuffix() {
        TgUser user = tgUserService.upsertFromTelegram(300061L, "order_no_user", "OrderNo", "User");
        StoreOrder order = orderService.createRechargeOrder(user.getId(), new BigDecimal("5.00"), PaymentMethod.USDT);
        // 前缀 + 14 位时间戳 + 10 位 SecureRandom 字母数字后缀
        assertThat(order.getOrderNo()).matches("^(ORD|TOP)\\d{14}[0-9A-Za-z]{10}$");
    }
}
