package com.tgstore.service;

import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.PaymentConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.constant.TestStubConstants;
import com.tgstore.controller.PaymentCallbackController;
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.enums.OrderStatus;
import com.tgstore.model.enums.PaymentMethod;
import com.tgstore.model.enums.StubScenario;
import com.tgstore.model.enums.UsdtNetwork;
import com.tgstore.repository.StoreOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 挡板支付服务（TEST ONLY，仅测试模式可用）。
 * <p>用假钱复现三条真实支付链路的数据结构与校验逻辑，供上线前全流程验证：</p>
 * <ul>
 *   <li>USDT 精确金额回调：按（网络，精确金额 + 0.0001 后缀）构造与真实监听方相同的
 *   回调体（network / amount / tx_hash，TxHash 以 TEST- 开头），连同配置的真实
 *   回调密钥，直接调用 {@link PaymentCallbackController#usdtExactMatch}——与真实
 *   监听走同一段代码，唯一区别是不查链，只认桩数据；</li>
 *   <li>第三方网关异步通知：按 MD5 签名协议构造与真实网关相同的通知参数
 *   （out_trade_no / money / sign 等），直接调用
 *   {@link PaymentCallbackController#gatewayNotify}；</li>
 *   <li>人工转账审核：走与管理员后台相同的提交凭证 + 确认收款（submitPaymentProof +
 *   confirmPayment），凭证与流水号均为 TEST-STUB 桩数据。</li>
 * </ul>
 * <p>安全边界：测试模式关闭时全部入口直接拒绝；非测试订单一律拒绝模拟；
 * 生产回调控制器本身未做任何改动，桩数据永远不进入生产回调路径。</p>
 */
@Service
public class PaymentStubService {

    private static final Logger log = LoggerFactory.getLogger(PaymentStubService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PaymentCallbackController paymentCallbackController;
    private final OrderService orderService;
    private final PaymentGatewayService paymentGatewayService;
    private final SystemSettingService settingService;
    private final StoreOrderRepository orderRepository;

    public PaymentStubService(PaymentCallbackController paymentCallbackController,
                              OrderService orderService,
                              PaymentGatewayService paymentGatewayService,
                              SystemSettingService settingService,
                              StoreOrderRepository orderRepository) {
        this.paymentCallbackController = paymentCallbackController;
        this.orderService = orderService;
        this.paymentGatewayService = paymentGatewayService;
        this.settingService = settingService;
        this.orderRepository = orderRepository;
    }

    /**
     * 模拟到账统一入口：按订单支付渠道分发到对应模拟器。
     *
     * @param orderNo  订单号
     * @param channel  模拟渠道（USDT / THIRD_PARTY / MANUAL）
     * @param scenario 模拟场景
     * @return 模拟结果（含真实回调处理返回的状态码与结论）
     * @throws IllegalStateException    测试模式未开启、非测试订单或订单非待支付时抛出
     * @throws IllegalArgumentException 渠道不支持该场景时抛出
     */
    public StubResult simulate(String orderNo, PaymentMethod channel, StubScenario scenario) {
        requireTestMode();
        StoreOrder order = orderService.getByOrderNo(orderNo);
        requireTestOrder(order);
        return switch (channel) {
            case USDT -> simulateUsdtExactMatch(order, scenario, null);
            case THIRD_PARTY -> simulateGatewayNotify(order, scenario);
            case MANUAL -> simulateManualApproval(order, scenario);
            default -> throw new IllegalArgumentException(MessageConstants.ERR_STUB_SCENARIO_UNSUPPORTED);
        };
    }

    /**
     * USDT 精确金额回调模拟（公开入口，供单测精确控制 TxHash）。
     * <p>成功场景按订单实际网络与精确应付金额构造回调体；金额不符场景在
     * 应付金额上加 0.01 起步递增，直至不与任何待支付订单撞车；重复场景复用
     * 已被其他订单使用的 TxHash（或调用方显式传入）；密钥错误场景故意用
     * 错误密钥投递；过期场景先将订单置为过期再投递。</p>
     *
     * @param orderNo       订单号
     * @param scenario      模拟场景
     * @param txHashOverride 显式指定的 TxHash（为空时随机生成 TEST-…，仅重复场景单测使用）
     * @return 模拟结果
     */
    public StubResult simulateUsdtExactMatch(String orderNo, StubScenario scenario, String txHashOverride) {
        requireTestMode();
        StoreOrder order = orderService.getByOrderNo(orderNo);
        requireTestOrder(order);
        return simulateUsdtExactMatch(order, scenario, txHashOverride);
    }

    /**
     * 将待支付/待审核订单标记为测试订单（仅测试模式可标记）。
     * <p>机器人「🧪 测试支付」入口下单后调用本方法打标；只有打标订单能走模拟到账。</p>
     *
     * @param orderId 订单主键 ID
     * @return 打标后的订单
     */
    @Transactional
    public StoreOrder markAsTestOrder(Long orderId) {
        requireTestMode();
        StoreOrder order = orderService.getOrder(orderId);
        requirePendingPayment(order);
        order.setTestOrder(true);
        order.setUpdatedAt(LocalDateTime.now());
        return orderRepository.save(order);
    }

    /**
     * 列出可模拟的测试订单（待支付/待审核，供管理后台挡板页）。
     * <p>测试模式关闭时返回空列表，不抛异常，页面只展示“测试模式未开启”提示。</p>
     *
     * @return 待模拟测试订单列表
     */
    public List<StoreOrder> listPendingTestOrders() {
        if (!settingService.isTestModeEnabled()) {
            return List.of();
        }
        return orderRepository.findByTestOrderTrueAndStatusInOrderByCreatedAtDesc(
                List.of(OrderStatus.PENDING_PAYMENT, OrderStatus.PENDING_REVIEW));
    }

    /**
     * 测试模式是否开启（环境变量 TEST_MODE 覆盖后台开关）。
     *
     * @return 测试模式是否开启
     */
    public boolean isTestModeEnabled() {
        return settingService.isTestModeEnabled();
    }

    private StubResult simulateUsdtExactMatch(StoreOrder order, StubScenario scenario, String txHashOverride) {
        requireTestMode();
        requireTestOrder(order);
        requirePendingPayment(order);
        UsdtNetwork network = usdtNetworkOf(order);
        String realSecret = settingService.getSecret(SettingKeyConstants.PAY_USDT_CALLBACK_SECRET);

        return switch (scenario) {
            case SUCCESS -> {
                String txHash = txHashOverride != null ? txHashOverride : generateTxHash();
                yield deliverUsdtExactMatch(network, order.getPayAmount(), txHash, realSecret);
            }
            case AMOUNT_MISMATCH -> {
                // 金额故意加错：从 +0.01 起递增，避免撞上另一单待支付订单的精确金额
                BigDecimal wrongAmount = nextUnmatchedAmount(order, network);
                yield deliverUsdtExactMatch(network, wrongAmount, generateTxHash(), realSecret);
            }
            case EXPIRED -> {
                // 先按真实过期逻辑关闭订单（释放预占库存），再投递回调：应无待支付订单可匹配
                orderService.expireOrder(order.getId());
                yield deliverUsdtExactMatch(network, order.getPayAmount(), generateTxHash(), realSecret);
            }
            case DUPLICATE_TX_HASH -> {
                // 复用已被其他订单使用的 TxHash：去重校验应返回 409
                String usedTxHash = txHashOverride != null ? txHashOverride : findUsedTxHashOrThrow();
                yield deliverUsdtExactMatch(network, order.getPayAmount(), usedTxHash, realSecret);
            }
            case WRONG_SECRET -> {
                // 故意用错误密钥投递：验签应返回 403
                yield deliverUsdtExactMatch(network, order.getPayAmount(), generateTxHash(),
                        TestStubConstants.WRONG_USDT_SECRET_VALUE);
            }
        };
    }

    private StubResult simulateGatewayNotify(StoreOrder order, StubScenario scenario) {
        requireTestMode();
        requireTestOrder(order);
        requirePendingPayment(order);

        return switch (scenario) {
            case SUCCESS, AMOUNT_MISMATCH, WRONG_SECRET -> {
                String secret = scenario == StubScenario.WRONG_SECRET
                        ? TestStubConstants.WRONG_GATEWAY_SECRET_VALUE
                        : settingService.getSecret(SettingKeyConstants.PAY_GATEWAY_SECRET_KEY);
                if (scenario != StubScenario.WRONG_SECRET && secret.isBlank()) {
                    throw new IllegalStateException(MessageConstants.ERR_STUB_GATEWAY_SECRET_UNSET);
                }
                // 金额不符场景：通知金额故意比订单应付多 1.00，签名本身合法，金额校验应拒绝
                BigDecimal notifiedMoney = scenario == StubScenario.AMOUNT_MISMATCH
                        ? order.getTotalAmount().add(BigDecimal.ONE).setScale(2, RoundingMode.HALF_UP)
                        : order.getTotalAmount().setScale(2, RoundingMode.HALF_UP);
                yield deliverGatewayNotify(order, notifiedMoney, secret);
            }
            case EXPIRED -> {
                // 先按真实过期逻辑关闭订单，再投递网关通知：确认收款应失败
                orderService.expireOrder(order.getId());
                StoreOrder expired = orderService.getByOrderNo(order.getOrderNo());
                String secret = settingService.getSecret(SettingKeyConstants.PAY_GATEWAY_SECRET_KEY);
                if (secret.isBlank()) {
                    throw new IllegalStateException(MessageConstants.ERR_STUB_GATEWAY_SECRET_UNSET);
                }
                yield deliverGatewayNotify(expired, expired.getTotalAmount().setScale(2, RoundingMode.HALF_UP), secret);
            }
            default -> throw new IllegalArgumentException(MessageConstants.ERR_STUB_SCENARIO_UNSUPPORTED);
        };
    }

    private StubResult simulateManualApproval(StoreOrder order, StubScenario scenario) {
        requireTestMode();
        requireTestOrder(order);
        requirePendingPayment(order);

        return switch (scenario) {
            case SUCCESS -> {
                // 与真实人工流程相同：先提交凭证（TEST-STUB 桩数据），再确认收款
                orderService.submitPaymentProof(order.getOrderNo(), order.getTgUserId(),
                        MessageConstants.REMARK_TEST_MANUAL_PROOF);
                StoreOrder paid = orderService.confirmPayment(order.getOrderNo(),
                        TestStubConstants.MANUAL_TRADE_NO_PREFIX + randomHex(8),
                        MessageConstants.REMARK_TEST_MANUAL_APPROVED);
                log.info("挡板模拟人工审核通过：订单 {}，状态 {}", paid.getOrderNo(), paid.getStatus());
                yield new StubResult(true, 200, TestStubConstants.OUTCOME_SUCCESS,
                        "人工审核模拟通过，订单状态：" + paid.getStatus().getLabel(),
                        paid.getPaymentTradeNo());
            }
            case EXPIRED -> {
                // 先按真实过期逻辑关闭订单，再尝试提交凭证：应被状态校验拒绝
                orderService.expireOrder(order.getId());
                try {
                    orderService.submitPaymentProof(order.getOrderNo(), order.getTgUserId(),
                            MessageConstants.REMARK_TEST_MANUAL_PROOF);
                    yield new StubResult(false, 400, TestStubConstants.OUTCOME_REJECTED,
                            "过期订单仍可提交凭证（不符合预期）", null);
                } catch (Exception e) {
                    yield new StubResult(false, 400, TestStubConstants.OUTCOME_REJECTED,
                            "订单已过期，模拟被拒绝：" + e.getMessage(), null);
                }
            }
            default -> throw new IllegalArgumentException(MessageConstants.ERR_STUB_SCENARIO_UNSUPPORTED);
        };
    }

    /**
     * 向真实 USDT 精确金额回调入口投递模拟回调体并转换结果。
     * <p>直接调用生产回调控制器方法（同一段验签 + 去重 + 精确金额匹配代码），
     * 不经过 HTTP，不查链。</p>
     */
    private StubResult deliverUsdtExactMatch(UsdtNetwork network, BigDecimal amount, String txHash, String secret) {
        Map<String, Object> body = Map.of(
                PaymentConstants.FIELD_NETWORK, network.getCode(),
                PaymentConstants.FIELD_AMOUNT, amount.setScale(4, RoundingMode.HALF_UP).toPlainString(),
                PaymentConstants.FIELD_TX_HASH, txHash);
        ResponseEntity<Map<String, Object>> response = paymentCallbackController.usdtExactMatch(secret, body);
        boolean ok = response.getStatusCode().is2xxSuccessful();
        String message = response.getBody() == null ? null
                : String.valueOf(response.getBody().getOrDefault(PaymentConstants.FIELD_MESSAGE, SettingKeyConstants.EMPTY));
        log.info("挡板模拟 USDT 精确金额回调：网络 {} 金额 {} TxHash {} -> HTTP {} {}",
                network.getCode(), amount.toPlainString(), txHash, response.getStatusCode().value(),
                ok ? "成功" : "被拒绝");
        return new StubResult(ok, response.getStatusCode().value(),
                ok ? TestStubConstants.OUTCOME_SUCCESS : TestStubConstants.OUTCOME_REJECTED,
                ok ? "USDT 模拟到账成功" : "USDT 模拟到账被拒绝：" + message, txHash);
    }

    /**
     * 向真实第三方网关异步通知入口投递 MD5 签名的模拟通知并转换结果。
     * <p>签名算法与生产下单链接共用 {@link PaymentGatewayService#signParams}，
     * 验签与金额校验走生产回调控制器同一段代码。</p>
     */
    private StubResult deliverGatewayNotify(StoreOrder order, BigDecimal notifiedMoney, String secret) {
        TreeMap<String, String> params = new TreeMap<>();
        params.put(PaymentConstants.PARAM_PID, settingService.getRaw(SettingKeyConstants.PAY_GATEWAY_MERCHANT_ID));
        params.put(PaymentConstants.PARAM_OUT_TRADE_NO, order.getOrderNo());
        params.put(PaymentConstants.PARAM_NAME, order.getProductName());
        params.put(PaymentConstants.PARAM_MONEY, notifiedMoney.toPlainString());
        params.put(PaymentConstants.PARAM_TRADE_STATUS, PaymentConstants.TRADE_STATUS_SUCCESS);
        String tradeNo = TestStubConstants.GATEWAY_TRADE_NO_PREFIX + randomHex(8);
        params.put(PaymentConstants.PARAM_TRADE_NO, tradeNo);
        params.put(PaymentConstants.PARAM_SIGN, paymentGatewayService.signParams(params, secret));
        ResponseEntity<String> response = paymentCallbackController.gatewayNotify(params);
        boolean ok = response.getStatusCode().is2xxSuccessful()
                && PaymentConstants.NOTIFY_RESPONSE_SUCCESS.equals(response.getBody());
        log.info("挡板模拟网关通知：订单 {} 通知金额 {} -> HTTP {} {}",
                order.getOrderNo(), notifiedMoney.toPlainString(), response.getStatusCode().value(),
                ok ? "成功" : "被拒绝");
        return new StubResult(ok, response.getStatusCode().value(),
                ok ? TestStubConstants.OUTCOME_SUCCESS : TestStubConstants.OUTCOME_REJECTED,
                ok ? "网关模拟通知成功" : "网关模拟通知被拒绝（HTTP " + response.getStatusCode().value() + "）",
                tradeNo);
    }

    /** 生成一个与任何待支付订单都不撞车的错误金额（应付金额 + 0.01 起步递增） */
    private BigDecimal nextUnmatchedAmount(StoreOrder order, UsdtNetwork network) {
        String payCurrency = OrderConstants.PAY_CURRENCY_USDT_PREFIX + network.getCode();
        BigDecimal candidate = order.getPayAmount().add(new BigDecimal("0.01")).setScale(4, RoundingMode.HALF_UP);
        for (int i = 0; i < 10; i++) {
            if (orderRepository.findByStatusAndPayCurrencyAndPayAmount(
                    OrderStatus.PENDING_PAYMENT, payCurrency, candidate).isEmpty()) {
                return candidate;
            }
            candidate = candidate.add(new BigDecimal("0.01")).setScale(4, RoundingMode.HALF_UP);
        }
        return candidate;
    }

    /** 取最近一单已被使用的外部交易流水号（供重复 TxHash 场景复用） */
    private String findUsedTxHashOrThrow() {
        return orderRepository.findFirstByPaymentTradeNoIsNotNullOrderByIdDesc()
                .map(StoreOrder::getPaymentTradeNo)
                .filter(txHash -> !txHash.isBlank())
                .orElseThrow(() -> new IllegalStateException(MessageConstants.ERR_STUB_NO_USED_TX_HASH));
    }

    /** 从订单计价币种（如 USDT-BEP20）解析收款网络，与机器人端解析逻辑一致 */
    private UsdtNetwork usdtNetworkOf(StoreOrder order) {
        String payCurrency = order.getPayCurrency();
        if (payCurrency != null && payCurrency.startsWith(OrderConstants.PAY_CURRENCY_USDT_PREFIX)) {
            return UsdtNetwork.fromCode(payCurrency.substring(OrderConstants.PAY_CURRENCY_USDT_PREFIX.length()));
        }
        return UsdtNetwork.fromCode(settingService.get(SettingKeyConstants.PAY_USDT_NETWORK,
                SettingKeyConstants.DEFAULT_USDT_NETWORK));
    }

    /** 生成模拟 TxHash：TEST- + 12 位随机十六进制 */
    private String generateTxHash() {
        return TestStubConstants.TX_HASH_PREFIX + randomHex(TestStubConstants.TX_HASH_RANDOM_SUFFIX_LENGTH);
    }

    private String randomHex(int length) {
        byte[] bytes = new byte[(length + 1) / 2];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes).substring(0, length);
    }

    /** 测试模式关闭时挡板支付所有入口直接拒绝 */
    private void requireTestMode() {
        if (!settingService.isTestModeEnabled()) {
            throw new IllegalStateException(MessageConstants.ERR_TEST_MODE_DISABLED);
        }
    }

    /** 仅测试订单可走模拟到账；真实订单一律拒绝 */
    private void requireTestOrder(StoreOrder order) {
        if (!order.isTestOrder()) {
            throw new IllegalStateException(MessageConstants.ERR_NOT_TEST_ORDER);
        }
    }

    /** 仅待支付订单可模拟到账 */
    private void requirePendingPayment(StoreOrder order) {
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new IllegalStateException(
                    MessageConstants.ERR_STUB_ORDER_NOT_PENDING_PREFIX + order.getStatus().getLabel());
        }
    }

    /**
     * 一次模拟到账的结果视图对象。
     *
     * @param ok         模拟是否成功完成订单
     * @param httpStatus 真实回调入口返回的 HTTP 状态码
     * @param outcome    结论（SUCCESS / REJECTED）
     * @param message    中文结论说明
     * @param txHash     本次模拟使用的交易流水号（USDT TxHash / 网关 trade_no / 人工流水号）
     */
    public record StubResult(boolean ok, int httpStatus, String outcome, String message, String txHash) {
    }
}
