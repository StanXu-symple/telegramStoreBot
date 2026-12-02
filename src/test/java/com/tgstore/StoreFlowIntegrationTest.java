package com.tgstore;

import com.tgstore.constant.DataDirConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.PaymentConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.Category;
import com.tgstore.model.entity.Product;
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.entity.TgUser;
import com.tgstore.model.enums.DeliveryType;
import com.tgstore.model.enums.OrderStatus;
import com.tgstore.model.enums.PaymentMethod;
import com.tgstore.service.OrderService;
import com.tgstore.service.PaymentGatewayService;
import com.tgstore.service.ProductService;
import com.tgstore.service.SecretCrypto;
import com.tgstore.service.SystemSettingService;
import com.tgstore.service.TgUserService;
import com.tgstore.telegram.TelegramApiClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@SpringBootTest
class StoreFlowIntegrationTest {

    private static Path tempDataDir;

    /** 仅供测试使用的随机加密密钥（每次运行重新生成，不提交任何真实密钥）。 */
    private static final String TEST_SECRET_ENCRYPTION_KEY = Base64.getEncoder()
            .encodeToString(new SecureRandom().generateSeed(32));

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws Exception {
        tempDataDir = Files.createTempDirectory("tg-store-flow-test-");
        registry.add(DataDirConstants.PROP_DATA_DIR, () -> tempDataDir.toAbsolutePath().toString());
        registry.add(SecretCrypto.ENV_SECRET_ENCRYPTION_KEY, () -> TEST_SECRET_ENCRYPTION_KEY);
        // Startup validation requires the initial admin password to be >= 12 chars and not a default (audit C2); test uses a randomly generated strong password
        registry.add("app.default-admin.username", () -> TestAdminCredentials.USERNAME);
        registry.add("app.default-admin.password", () -> TestAdminCredentials.PASSWORD);
    }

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

    @MockBean
    private TelegramApiClient telegramApiClient;

    @Test
    void fullStoreOrderAndPaymentLifecycleWorksOnSqlite() {
        assertThat(tempDataDir.resolve("sqlite/store.db")).exists();
        assertThat(tempDataDir.resolve("logs")).isDirectory();
        // 1. Create category, auto-card product, and import cards
        Category cat = productService.saveCategory(null, "数字会员", "自动发货专区", 1, true);
        Product autoProd = productService.saveProduct(
                null, cat.getId(), "月卡VIP", "付款秒发", new BigDecimal("25.00"),
                DeliveryType.AUTO_CARD, 0, 1, 5, 1, true);
        int imported = productService.importCards(autoProd.getId(), "CARD-001\nCARD-002\n\nCARD-003");
        assertThat(imported).isEqualTo(3);
        assertThat(productService.getAvailableStock(autoProd)).isEqualTo(3);

        // 2. Upsert Telegram user & top up balance via USDT recharge order
        TgUser user = tgUserService.upsertFromTelegram(100001L, "alice_tg", "Alice", "Wang");
        StoreOrder recharge = orderService.createRechargeOrder(user.getId(), new BigDecimal("100.00"), PaymentMethod.USDT);
        assertThat(recharge.getStatus()).isEqualTo(OrderStatus.PENDING_PAYMENT);
        assertThat(recharge.getPayCurrency()).startsWith(OrderConstants.PAY_CURRENCY_USDT_PREFIX);

        orderService.confirmPayment(recharge.getOrderNo(), "TX_HASH_123", "链上确认");
        TgUser afterRecharge = tgUserService.getById(user.getId());
        assertThat(afterRecharge.getBalance()).isEqualByComparingTo("100.00");

        // 3. Purchase 2 auto-card items using balance -> immediate deduction & auto delivery
        StoreOrder autoOrder = orderService.createProductOrder(user.getId(), autoProd.getId(), 2, PaymentMethod.BALANCE);
        assertThat(autoOrder.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(autoOrder.getDeliveryContent()).contains("CARD-001").contains("CARD-002");
        assertThat(productService.getAvailableStock(autoProd)).isEqualTo(1);
        assertThat(tgUserService.getById(user.getId()).getBalance()).isEqualByComparingTo("50.00");

        // 4. Create manual delivery product, buy via manual transfer, submit proof, confirm & manually deliver
        Product manualProd = productService.saveProduct(
                null, cat.getId(), "人工代充服务", "客服处理", new BigDecimal("30.00"),
                DeliveryType.MANUAL, 2, 1, 5, 2, true);
        StoreOrder manualOrder = orderService.createProductOrder(user.getId(), manualProd.getId(), 1, PaymentMethod.MANUAL);
        assertThat(productService.getAvailableStock(productService.getProduct(manualProd.getId()))).isEqualTo(1);

        orderService.submitPaymentProof(manualOrder.getOrderNo(), user.getId(), "ALIPAY-998877");
        assertThat(orderService.getOrder(manualOrder.getId()).getStatus()).isEqualTo(OrderStatus.PENDING_REVIEW);

        orderService.confirmPaymentById(manualOrder.getId(), "ALIPAY-998877", "核对无误");
        assertThat(orderService.getOrder(manualOrder.getId()).getStatus()).isEqualTo(OrderStatus.PAID_WAITING_DELIVERY);

        orderService.deliverManualOrder(manualOrder.getId(), "代充已完成，请查收", "已处理");
        StoreOrder completedManual = orderService.getOrder(manualOrder.getId());
        assertThat(completedManual.getStatus()).isEqualTo(OrderStatus.COMPLETED);
        assertThat(completedManual.getDeliveryContent()).isEqualTo("代充已完成，请查收");
        verify(telegramApiClient).notifyUser(eq(100001L), contains("代充已完成，请查收"));

        // 5. Cancel order restores reserved card stock
        StoreOrder toCancel = orderService.createProductOrder(user.getId(), autoProd.getId(), 1, PaymentMethod.MANUAL);
        assertThat(productService.getAvailableStock(autoProd)).isEqualTo(0);
        orderService.cancelOrderByUser(toCancel.getOrderNo(), user.getId());
        assertThat(productService.getAvailableStock(autoProd)).isEqualTo(1);

        // 6. Refund order credits balance back
        orderService.refundOrder(autoOrder.getId(), "售后退款");
        assertThat(tgUserService.getById(user.getId()).getBalance()).isEqualByComparingTo("100.00");
        assertThat(orderService.getOrder(autoOrder.getId()).getStatus()).isEqualTo(OrderStatus.REFUNDED);

        // 7. Third-party gateway signature check
        settingService.updateSettings(Map.of(
                SettingKeyConstants.PAY_GATEWAY_ENABLED, SettingKeyConstants.VALUE_TRUE,
                SettingKeyConstants.PAY_GATEWAY_API_URL, "https://pay.example.com/submit",
                SettingKeyConstants.PAY_GATEWAY_MERCHANT_ID, "1001",
                SettingKeyConstants.PAY_GATEWAY_SECRET_KEY, "my-secret-key"
        ), SettingKeyConstants.CATEGORY_PAYMENT);
        TreeMap<String, String> params = new TreeMap<>();
        params.put(PaymentConstants.PARAM_MONEY, "25.00");
        params.put(PaymentConstants.PARAM_OUT_TRADE_NO, autoOrder.getOrderNo());
        params.put(PaymentConstants.PARAM_PID, "1001");
        params.put(PaymentConstants.PARAM_TRADE_STATUS, PaymentConstants.TRADE_STATUS_SUCCESS);
        String sign = paymentGatewayService.signParams(params, "my-secret-key");
        params.put(PaymentConstants.PARAM_SIGN, sign);
        assertThat(paymentGatewayService.verifyGatewayCallback(params)).isTrue();
    }
}
