package com.tgstore;

import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.DataDirConstants;
import com.tgstore.service.SecretCrypto;
import java.security.SecureRandom;
import java.util.Base64;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.PaymentConstants;
import com.tgstore.constant.SettingKeyConstants;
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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 支付回调桩测试（TESTS ONLY）：用伪造金额、伪造 TxHash（如 TEST-TX-…）与
 * 伪造网关签名，覆盖 USDT 精确金额匹配、USDT 旧版回调与第三方网关异步通知。
 * <p>所有请求都只打到本地 MockMvc，不触碰真实链上网络、不产生真实资金流动；
 * 桩数据只存在于 src/test，生产回调路径（PaymentCallbackController）本身未改动。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
class PaymentCallbackStubTest {

    private static Path tempDataDir;

    /** Test-only random encryption key (regenerated per run; never a real key). */
    private static final String TEST_SECRET_ENCRYPTION_KEY = Base64.getEncoder()
            .encodeToString(new SecureRandom().generateSeed(32));

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws Exception {
        tempDataDir = Files.createTempDirectory("tg-store-payment-stub-test-");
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

    @Test
    void usdtExactMatchStubFlow() throws Exception {
        TgUser user = tgUserService.upsertFromTelegram(300001L, "stub_exact", "Stub", "Exact");
        Product product = newManualProduct("桩测试商品-精确金额", "25.00");
        StoreOrder order = orderService.createProductOrder(
                user.getId(), product.getId(), 1, PaymentMethod.USDT, UsdtNetwork.BEP20);
        assertThat(order.getPayCurrency()).isEqualTo("USDT-BEP20");
        // 25.00 × 0.14 = 3.50，精确金额加 0.0001 后缀（与 Jk 实测机制一致）
        assertThat(order.getPayAmount()).isEqualByComparingTo("3.5001");
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        String secret = settingService.getSecret(SettingKeyConstants.PAY_USDT_CALLBACK_SECRET);

        // 伪造链上到账回调：金额命中，TxHash 为 TEST-TX-… 桩数据
        mockMvc.perform(post(ApiPathConstants.USDT_EXACT_MATCH)
                        .header(PaymentConstants.HEADER_USDT_CALLBACK_SECRET, secret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"network": "BEP20", "amount": "%s", "tx_hash": "TEST-TX-BEP20-0001"}
                                """.formatted(order.getPayAmount().toPlainString())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.order_no").value(order.getOrderNo()));
        StoreOrder paid = orderService.getOrder(order.getId());
        assertThat(paid.getStatus()).isEqualTo(OrderStatus.PAID_WAITING_DELIVERY);
        assertThat(paid.getPaymentTradeNo()).isEqualTo("TEST-TX-BEP20-0001");

        // 同一精确金额重放：已无待支付订单，返回 404，不产生状态变更
        mockMvc.perform(post(ApiPathConstants.USDT_EXACT_MATCH)
                        .header(PaymentConstants.HEADER_USDT_CALLBACK_SECRET, secret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"network": "BEP20", "amount": "%s", "tx_hash": "TEST-TX-BEP20-0002"}
                                """.formatted(order.getPayAmount().toPlainString())))
                .andExpect(status().isNotFound());
        assertThat(orderService.getOrder(order.getId()).getStatus()).isEqualTo(OrderStatus.PAID_WAITING_DELIVERY);

        // 密钥错误返回 403
        mockMvc.perform(post(ApiPathConstants.USDT_EXACT_MATCH)
                        .header(PaymentConstants.HEADER_USDT_CALLBACK_SECRET, "wrong-stub-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"network": "BEP20", "amount": "%s", "tx_hash": "TEST-TX-BEP20-0003"}
                                """.formatted(order.getPayAmount().toPlainString())))
                .andExpect(status().isForbidden());
    }

    @Test
    void usdtLegacyCallbackStubFlow() throws Exception {
        TgUser user = tgUserService.upsertFromTelegram(300011L, "stub_legacy", "Stub", "Legacy");
        StoreOrder recharge = orderService.createRechargeOrder(
                user.getId(), new BigDecimal("12.00"), PaymentMethod.USDT);
        assertThat(recharge.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        String secret = settingService.getSecret(SettingKeyConstants.PAY_USDT_CALLBACK_SECRET);

        mockMvc.perform(post(ApiPathConstants.USDT_CALLBACK)
                        .header(PaymentConstants.HEADER_USDT_CALLBACK_SECRET, secret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"order_no": "%s", "tx_hash": "TEST-TX-TRC20-0001"}
                                """.formatted(recharge.getOrderNo())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.order_no").value(recharge.getOrderNo()));
        assertThat(orderService.getOrder(recharge.getId()).getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(tgUserService.getById(user.getId()).getBalance()).isEqualByComparingTo("12.00");

        // 不存在的订单号返回 400
        mockMvc.perform(post(ApiPathConstants.USDT_CALLBACK)
                        .header(PaymentConstants.HEADER_USDT_CALLBACK_SECRET, secret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"order_no": "TEST-ORDER-NOT-EXIST", "tx_hash": "TEST-TX-TRC20-0002"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void gatewayNotifyStubFlow() throws Exception {
        settingService.updateSettings(Map.of(
                SettingKeyConstants.PAY_GATEWAY_ENABLED, SettingKeyConstants.VALUE_TRUE,
                SettingKeyConstants.PAY_GATEWAY_API_URL, "https://pay.example.test/submit",
                SettingKeyConstants.PAY_GATEWAY_MERCHANT_ID, "TEST-MERCHANT-STUB",
                SettingKeyConstants.PAY_GATEWAY_SECRET_KEY, "test-stub-gateway-secret"
        ), SettingKeyConstants.CATEGORY_PAYMENT);

        TgUser user = tgUserService.upsertFromTelegram(300021L, "stub_gateway", "Stub", "Gateway");
        Product product = newManualProduct("桩测试商品-网关", "30.00");
        StoreOrder order = orderService.createProductOrder(
                user.getId(), product.getId(), 1, PaymentMethod.THIRD_PARTY);
        assertThat(order.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);

        TreeMap<String, String> params = new TreeMap<>();
        params.put(PaymentConstants.PARAM_MONEY, "30.00");
        params.put(PaymentConstants.PARAM_OUT_TRADE_NO, order.getOrderNo());
        params.put(PaymentConstants.PARAM_PID, "TEST-MERCHANT-STUB");
        params.put(PaymentConstants.PARAM_TRADE_STATUS, PaymentConstants.TRADE_STATUS_SUCCESS);
        params.put(PaymentConstants.PARAM_TRADE_NO, "TEST-GATEWAY-TRADE-0001");
        String sign = paymentGatewayService.signParams(params, "test-stub-gateway-secret");

        mockMvc.perform(withGatewayParams(post(ApiPathConstants.GATEWAY_NOTIFY), params, sign))
                .andExpect(status().isOk())
                .andExpect(content().string(PaymentConstants.NOTIFY_RESPONSE_SUCCESS));
        assertThat(orderService.getOrder(order.getId()).getStatus()).isEqualTo(OrderStatus.PAID_WAITING_DELIVERY);
        assertThat(orderService.getOrder(order.getId()).getPaymentTradeNo()).isEqualTo("TEST-GATEWAY-TRADE-0001");

        // 签名错误返回 403 + fail
        mockMvc.perform(withGatewayParams(post(ApiPathConstants.GATEWAY_NOTIFY), params, "deadbeefstubsign"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(PaymentConstants.NOTIFY_RESPONSE_FAIL));
    }

    @Test
    void resellerProductsReportUsdCurrency() throws Exception {
        TgUser user = tgUserService.upsertFromTelegram(300031L, "stub_reseller", "Stub", "Reseller");
        String rawKey = resellerApiService.createApiKey(user.getId(), "stub-test-key");
        newManualProduct("桩测试商品-分销商货币", "9.99");

        mockMvc.perform(get(ApiPathConstants.RESELLER_BASE + ApiPathConstants.RESELLER_PRODUCTS_SUB)
                        .header(MessageConstants.RESELLER_KEY_HEADER, rawKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.products[*].currency", everyItem(is("USD"))));
    }

    private Product newManualProduct(String name, String price) {
        var category = productService.saveCategory(null, "桩测试分类-" + name, null, 1, true);
        return productService.saveProduct(
                null, category.getId(), name, "支付回调桩测试专用商品（TEST 桩数据）",
                new BigDecimal(price), DeliveryType.MANUAL, 10, 1, 5, 1, true);
    }

    private static MockHttpServletRequestBuilder withGatewayParams(
            MockHttpServletRequestBuilder request, Map<String, String> params, String sign) {
        for (Map.Entry<String, String> entry : params.entrySet()) {
            request.param(entry.getKey(), entry.getValue());
        }
        return request.param(PaymentConstants.PARAM_SIGN, sign);
    }
}
