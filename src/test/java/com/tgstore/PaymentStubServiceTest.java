package com.tgstore;

import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.DataDirConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.Product;
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.entity.TgUser;
import com.tgstore.model.enums.CardKeyStatus;
import com.tgstore.model.enums.DeliveryType;
import com.tgstore.model.enums.OrderStatus;
import com.tgstore.model.enums.PaymentMethod;
import com.tgstore.model.enums.StubScenario;
import com.tgstore.model.enums.UsdtNetwork;
import com.tgstore.repository.CardKeyRepository;
import com.tgstore.repository.StoreOrderRepository;
import com.tgstore.service.AdminAccountService;
import com.tgstore.service.DashboardService;
import com.tgstore.service.OrderService;
import com.tgstore.service.PaymentStubService;
import com.tgstore.service.ProductService;
import com.tgstore.service.SecretCrypto;
import com.tgstore.service.SystemSettingService;
import com.tgstore.service.TgUserService;
import com.tgstore.telegram.TelegramApiClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.PageRequest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 挡板支付单测（TESTS ONLY）：覆盖 PaymentStubService 全部模拟场景与安全门禁。
 * <p>所有模拟只打到本地 Spring 上下文与内存 SQLite，不触碰真实链上网络、不产生
 * 真实资金流动；桩数据只存在于本测试与挡板服务中，生产回调控制器本身未改动。
 * 各测试用不同商品价格隔离精确金额，避免待支付订单互相撞车。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
class PaymentStubServiceTest {

    private static Path tempDataDir;

    /** Test-only random encryption key (regenerated per run; never a real key). */
    private static final String TEST_SECRET_ENCRYPTION_KEY = Base64.getEncoder()
            .encodeToString(new SecureRandom().generateSeed(32));

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws Exception {
        tempDataDir = Files.createTempDirectory("tg-store-payment-stub-service-test-");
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
    private PaymentStubService paymentStubService;

    @Autowired
    private DashboardService dashboardService;

    @Autowired
    private AdminAccountService adminAccountService;

    @Autowired
    private StoreOrderRepository orderRepository;

    @Autowired
    private CardKeyRepository cardKeyRepository;

    @MockBean
    private TelegramApiClient telegramApiClient;

    @Test
    void stubDisabledWhenTestModeOff() {
        // 本测试显式关闭测试模式（与其他测试共享数据库，开关状态由各测试自行设定）
        settingService.updateSettings(Map.of(
                SettingKeyConstants.TEST_MODE_ENABLED, SettingKeyConstants.VALUE_FALSE
        ), SettingKeyConstants.CATEGORY_PAYMENT);

        TgUser user = tgUserService.upsertFromTelegram(300101L, "stub_off", "Stub", "Off");
        Product product = newManualProduct("挡板关闭测试商品", "24.00");
        StoreOrder order = orderService.createProductOrder(
                user.getId(), product.getId(), 1, PaymentMethod.USDT, UsdtNetwork.BEP20);

        // 打标与模拟在测试模式关闭时一律拒绝
        assertThatThrownBy(() -> paymentStubService.markAsTestOrder(order.getId()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(MessageConstants.ERR_TEST_MODE_DISABLED);
        assertThatThrownBy(() -> paymentStubService.simulate(
                order.getOrderNo(), PaymentMethod.USDT, StubScenario.SUCCESS))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(MessageConstants.ERR_TEST_MODE_DISABLED);
        assertThat(orderService.getOrder(order.getId()).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    @Test
    void usdtSuccessCompletesOrderWithTestStubKey() {
        enableTestMode();
        TgUser user = tgUserService.upsertFromTelegram(300111L, "stub_usdt_ok", "Stub", "Ok");
        Product product = newAutoCardProduct("挡板成功测试商品", "25.00");
        StoreOrder order = orderService.createProductOrder(
                user.getId(), product.getId(), 1, PaymentMethod.USDT, UsdtNetwork.BEP20);
        assertThat(order.getPayAmount()).isEqualByComparingTo("3.5001");
        paymentStubService.markAsTestOrder(order.getId());

        PaymentStubService.StubResult result = paymentStubService.simulate(
                order.getOrderNo(), PaymentMethod.USDT, StubScenario.SUCCESS);

        assertThat(result.ok()).isTrue();
        assertThat(result.httpStatus()).isEqualTo(200);
        assertThat(result.txHash()).startsWith("TEST-");
        StoreOrder paid = orderService.getOrder(order.getId());
        assertThat(paid.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(paid.getPaymentTradeNo()).isEqualTo(result.txHash());
        // 交付内容只能是 TEST-STUB 桩卡密，真实卡密池 3 张全部回流为可用
        assertThat(paid.getDeliveryContent()).isEqualTo("TEST-STUB-" + order.getOrderNo() + "-1");
        assertThat(cardKeyRepository.findByProductIdAndStatusOrderByIdAsc(
                product.getId(), CardKeyStatus.AVAILABLE, PageRequest.of(0, 10)))
                .hasSize(3);
    }

    @Test
    void usdtAmountMismatchRejected() {
        enableTestMode();
        StoreOrder order = newTestUsdtOrder(300121L, "stub_mismatch", "26.00");

        PaymentStubService.StubResult result = paymentStubService.simulate(
                order.getOrderNo(), PaymentMethod.USDT, StubScenario.AMOUNT_MISMATCH);

        assertThat(result.ok()).isFalse();
        assertThat(result.httpStatus()).isEqualTo(404);
        assertThat(orderService.getOrder(order.getId()).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    @Test
    void usdtDuplicateTxHashRejected() {
        enableTestMode();
        StoreOrder first = newTestUsdtOrder(300131L, "stub_dup_first", "27.00");
        PaymentStubService.StubResult firstResult = paymentStubService.simulate(
                first.getOrderNo(), PaymentMethod.USDT, StubScenario.SUCCESS);
        assertThat(firstResult.ok()).isTrue();

        // 第二单用第一单已使用的 TxHash 模拟：去重校验应返回 409，第二单保持待支付
        StoreOrder second = newTestUsdtOrder(300132L, "stub_dup_second", "27.00");
        PaymentStubService.StubResult dupResult = paymentStubService.simulateUsdtExactMatch(
                second.getOrderNo(), StubScenario.DUPLICATE_TX_HASH, firstResult.txHash());

        assertThat(dupResult.ok()).isFalse();
        assertThat(dupResult.httpStatus()).isEqualTo(409);
        assertThat(orderService.getOrder(second.getId()).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    @Test
    void usdtWrongSecretRejected() {
        enableTestMode();
        StoreOrder order = newTestUsdtOrder(300141L, "stub_wrong_secret", "28.00");

        PaymentStubService.StubResult result = paymentStubService.simulate(
                order.getOrderNo(), PaymentMethod.USDT, StubScenario.WRONG_SECRET);

        assertThat(result.ok()).isFalse();
        assertThat(result.httpStatus()).isEqualTo(403);
        assertThat(orderService.getOrder(order.getId()).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    @Test
    void usdtExpiredRejected() {
        enableTestMode();
        StoreOrder order = newTestUsdtOrder(300151L, "stub_expired", "29.00");

        PaymentStubService.StubResult result = paymentStubService.simulate(
                order.getOrderNo(), PaymentMethod.USDT, StubScenario.EXPIRED);

        assertThat(result.ok()).isFalse();
        assertThat(result.httpStatus()).isEqualTo(404);
        assertThat(orderService.getOrder(order.getId()).getStatus()).isEqualTo(OrderStatus.EXPIRED);
    }

    @Test
    void gatewayScenarios() {
        enableTestMode();
        settingService.updateSettings(Map.of(
                SettingKeyConstants.PAY_GATEWAY_ENABLED, SettingKeyConstants.VALUE_TRUE,
                SettingKeyConstants.PAY_GATEWAY_API_URL, "https://pay.example.test/submit",
                SettingKeyConstants.PAY_GATEWAY_MERCHANT_ID, "TEST-MERCHANT-STUB",
                SettingKeyConstants.PAY_GATEWAY_SECRET_KEY, "test-stub-gateway-secret"
        ), SettingKeyConstants.CATEGORY_PAYMENT);

        // 成功：网关通知确认收款，人工发货订单进入待发货
        StoreOrder okOrder = newTestGatewayOrder(300161L, "stub_gw_ok", "30.00");
        PaymentStubService.StubResult okResult = paymentStubService.simulate(
                okOrder.getOrderNo(), PaymentMethod.THIRD_PARTY, StubScenario.SUCCESS);
        assertThat(okResult.ok()).isTrue();
        assertThat(okResult.httpStatus()).isEqualTo(200);
        assertThat(okResult.txHash()).startsWith("TEST-GW-");
        assertThat(orderService.getOrder(okOrder.getId()).getStatus())
                .isEqualTo(OrderStatus.PAID_WAITING_DELIVERY);

        // 金额不符：签名合法但金额校验拒绝，订单保持待支付
        StoreOrder mismatchOrder = newTestGatewayOrder(300162L, "stub_gw_mismatch", "33.00");
        PaymentStubService.StubResult mismatchResult = paymentStubService.simulate(
                mismatchOrder.getOrderNo(), PaymentMethod.THIRD_PARTY, StubScenario.AMOUNT_MISMATCH);
        assertThat(mismatchResult.ok()).isFalse();
        assertThat(mismatchResult.httpStatus()).isEqualTo(400);
        assertThat(orderService.getOrder(mismatchOrder.getId()).getStatus())
                .isEqualTo(OrderStatus.PENDING_PAYMENT);

        // 密钥错误：MD5 验签失败返回 403，订单保持待支付
        StoreOrder wrongSecretOrder = newTestGatewayOrder(300163L, "stub_gw_secret", "34.00");
        PaymentStubService.StubResult wrongSecretResult = paymentStubService.simulate(
                wrongSecretOrder.getOrderNo(), PaymentMethod.THIRD_PARTY, StubScenario.WRONG_SECRET);
        assertThat(wrongSecretResult.ok()).isFalse();
        assertThat(wrongSecretResult.httpStatus()).isEqualTo(403);
        assertThat(orderService.getOrder(wrongSecretOrder.getId()).getStatus())
                .isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    @Test
    void manualApprovalSuccessAndExpired() {
        enableTestMode();
        TgUser user = tgUserService.upsertFromTelegram(300171L, "stub_manual", "Stub", "Manual");
        Product product = newManualProduct("挡板人工测试商品", "35.00");

        StoreOrder okOrder = orderService.createProductOrder(
                user.getId(), product.getId(), 1, PaymentMethod.MANUAL);
        paymentStubService.markAsTestOrder(okOrder.getId());
        PaymentStubService.StubResult okResult = paymentStubService.simulate(
                okOrder.getOrderNo(), PaymentMethod.MANUAL, StubScenario.SUCCESS);
        assertThat(okResult.ok()).isTrue();
        assertThat(okResult.txHash()).startsWith("TEST-MANUAL-");
        assertThat(orderService.getOrder(okOrder.getId()).getStatus())
                .isEqualTo(OrderStatus.PAID_WAITING_DELIVERY);

        StoreOrder expiredOrder = orderService.createProductOrder(
                user.getId(), product.getId(), 1, PaymentMethod.MANUAL);
        paymentStubService.markAsTestOrder(expiredOrder.getId());
        PaymentStubService.StubResult expiredResult = paymentStubService.simulate(
                expiredOrder.getOrderNo(), PaymentMethod.MANUAL, StubScenario.EXPIRED);
        assertThat(expiredResult.ok()).isFalse();
        assertThat(orderService.getOrder(expiredOrder.getId()).getStatus()).isEqualTo(OrderStatus.EXPIRED);
    }

    @Test
    void nonTestOrderRejected() {
        enableTestMode();
        TgUser user = tgUserService.upsertFromTelegram(300181L, "stub_real_order", "Stub", "Real");
        Product product = newManualProduct("挡板非测试订单商品", "31.00");
        StoreOrder realOrder = orderService.createProductOrder(
                user.getId(), product.getId(), 1, PaymentMethod.USDT, UsdtNetwork.BEP20);

        // 未打标的真实订单一律拒绝模拟
        assertThatThrownBy(() -> paymentStubService.simulate(
                realOrder.getOrderNo(), PaymentMethod.USDT, StubScenario.SUCCESS))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(MessageConstants.ERR_NOT_TEST_ORDER);
        assertThat(orderService.getOrder(realOrder.getId()).getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
    }

    @Test
    void testRechargeDoesNotCreditRealBalance() {
        enableTestMode();
        TgUser user = tgUserService.upsertFromTelegram(300191L, "stub_recharge", "Stub", "Recharge");
        assertThat(user.getBalance()).isEqualByComparingTo("0");
        StoreOrder recharge = orderService.createRechargeOrder(
                user.getId(), new BigDecimal("12.00"), PaymentMethod.USDT, UsdtNetwork.BEP20);
        paymentStubService.markAsTestOrder(recharge.getId());

        PaymentStubService.StubResult result = paymentStubService.simulate(
                recharge.getOrderNo(), PaymentMethod.USDT, StubScenario.SUCCESS);

        assertThat(result.ok()).isTrue();
        StoreOrder paid = orderService.getOrder(recharge.getId());
        assertThat(paid.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(paid.getDeliveryContent()).contains("未实际入账");
        // 假钱不入账：用户真实余额保持为 0
        assertThat(tgUserService.getById(user.getId()).getBalance()).isEqualByComparingTo("0");
    }

    @Test
    void dashboardExcludesTestOrders() {
        enableTestMode();
        // 一笔真实订单走真实确认收款路径，应计入仪表盘成交额
        TgUser realUser = tgUserService.upsertFromTelegram(300201L, "stub_real_sales", "Stub", "Sales");
        Product realProduct = newManualProduct("挡板统计真实商品", "40.00");
        StoreOrder realOrder = orderService.createProductOrder(
                realUser.getId(), realProduct.getId(), 1, PaymentMethod.MANUAL);
        orderService.confirmPayment(realOrder.getOrderNo(), "REAL-TEST-TRADE-1", "统计测试真实收款");

        // 一笔测试订单走模拟到账完成，不应计入仪表盘成交额与会员累计消费
        TgUser testUser = tgUserService.upsertFromTelegram(300202L, "stub_test_sales", "Stub", "TestSales");
        Product testProduct = newAutoCardProduct("挡板统计测试商品", "32.00");
        StoreOrder testOrder = orderService.createProductOrder(
                testUser.getId(), testProduct.getId(), 1, PaymentMethod.USDT, UsdtNetwork.BEP20);
        paymentStubService.markAsTestOrder(testOrder.getId());
        PaymentStubService.StubResult result = paymentStubService.simulate(
                testOrder.getOrderNo(), PaymentMethod.USDT, StubScenario.SUCCESS);
        assertThat(result.ok()).isTrue();
        assertThat(orderService.getOrder(testOrder.getId()).getStatus()).isEqualTo(OrderStatus.COMPLETED);

        assertThat(dashboardService.getStats().totalSales()).isEqualByComparingTo("40.00");
        assertThat(orderRepository.sumUserPaidAmount(testUser.getId(),
                List.of(OrderStatus.PAID_WAITING_DELIVERY, OrderStatus.COMPLETED)))
                .isEqualByComparingTo("0");
    }

    @Test
    void adminTestPaymentsPageRequiresLoginAndRenders() throws Exception {
        // 未登录访问挡板页应跳转登录页
        mockMvc.perform(get(ApiPathConstants.ADMIN_TEST_PAYMENTS))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**" + "/login"));

        // 登录后首次需先改密（与 AdminSecurityTest 相同的强制改密流程），再打开挡板页
        MvcResult loginResult = mockMvc.perform(post("/login")
                        .param("username", TestAdminCredentials.USERNAME)
                        .param("password", TestAdminCredentials.PASSWORD)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"))
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();

        String newPassword = TestAdminCredentials.generateStrongPassword();
        mockMvc.perform(post("/admin/settings/password").session(session)
                        .param("oldPassword", TestAdminCredentials.PASSWORD)
                        .param("newPassword", newPassword)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"));
        assertThat(adminAccountService.isPasswordChangeRequired(TestAdminCredentials.USERNAME)).isFalse();

        mockMvc.perform(get(ApiPathConstants.ADMIN_TEST_PAYMENTS).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("挡板配置 / 测试支付")))
                .andExpect(content().string(containsString("测试模式")));
    }

    private void enableTestMode() {
        settingService.updateSettings(Map.of(
                SettingKeyConstants.TEST_MODE_ENABLED, SettingKeyConstants.VALUE_TRUE
        ), SettingKeyConstants.CATEGORY_PAYMENT);
    }

    /** 创建一个 USDT（BEP20）测试订单：自动发卡商品 + 打标 */
    private StoreOrder newTestUsdtOrder(long telegramId, String username, String price) {
        TgUser user = tgUserService.upsertFromTelegram(telegramId, username, "Stub", "Usdt");
        Product product = newAutoCardProduct("挡板 USDT 测试商品-" + price, price);
        StoreOrder order = orderService.createProductOrder(
                user.getId(), product.getId(), 1, PaymentMethod.USDT, UsdtNetwork.BEP20);
        return paymentStubService.markAsTestOrder(order.getId());
    }

    /** 创建一个第三方网关测试订单：人工发货商品 + 打标 */
    private StoreOrder newTestGatewayOrder(long telegramId, String username, String price) {
        TgUser user = tgUserService.upsertFromTelegram(telegramId, username, "Stub", "Gateway");
        Product product = newManualProduct("挡板网关测试商品-" + price, price);
        StoreOrder order = orderService.createProductOrder(
                user.getId(), product.getId(), 1, PaymentMethod.THIRD_PARTY);
        return paymentStubService.markAsTestOrder(order.getId());
    }

    private Product newAutoCardProduct(String name, String price) {
        var category = productService.saveCategory(null, "挡板测试分类-" + name, null, 1, true);
        Product product = productService.saveProduct(
                null, category.getId(), name, "挡板支付测试专用商品（TEST 桩数据）",
                new BigDecimal(price), DeliveryType.AUTO_CARD, 10, 1, 5, 1, true);
        productService.importCards(product.getId(), "CARD-001\nCARD-002\nCARD-003");
        return product;
    }

    private Product newManualProduct(String name, String price) {
        var category = productService.saveCategory(null, "挡板测试分类-" + name, null, 1, true);
        return productService.saveProduct(
                null, category.getId(), name, "挡板支付测试专用商品（TEST 桩数据）",
                new BigDecimal(price), DeliveryType.MANUAL, 10, 1, 5, 1, true);
    }
}
