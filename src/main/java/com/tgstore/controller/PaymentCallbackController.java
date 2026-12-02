package com.tgstore.controller;

import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.PaymentConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.enums.UsdtNetwork;
import com.tgstore.service.OrderService;
import com.tgstore.service.PaymentGatewayService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import java.util.Optional;

/**
 * 外部支付异步回调接口控制器（USDT 自动监听与第三方支付网关）。
 */
@RestController
@RequestMapping(ApiPathConstants.PAYMENTS_BASE)
public class PaymentCallbackController {

    private static final Logger log = LoggerFactory.getLogger(PaymentCallbackController.class);

    private final PaymentGatewayService paymentGatewayService;
    private final OrderService orderService;

    public PaymentCallbackController(PaymentGatewayService paymentGatewayService, OrderService orderService) {
        this.paymentGatewayService = paymentGatewayService;
        this.orderService = orderService;
    }

    /**
     * 校验 USDT 回调密钥（仅允许请求头传递，见 M2）。
     * <p>请求体中出现 {@code secret} 字段即直接拒绝——无论请求头是否有效。
     * 请求体字段比请求头更容易落入代理日志或被持久化，且监听方理应只用请求头传密钥。</p>
     *
     * @param headerSecret 请求头携带的回调密钥
     * @param body         JSON 请求体
     * @return 密钥校验是否通过（未通过时调用方应直接返回 403）
     */
    private boolean verifyUsdtSecretHeaderOnly(String headerSecret, Map<String, Object> body) {
        if (body.containsKey(PaymentConstants.FIELD_SECRET)) {
            log.warn("USDT 回调请求体中携带 secret 字段，已拒绝（密钥只允许通过请求头传递）");
            return false;
        }
        return paymentGatewayService.verifyUsdtCallbackSecret(headerSecret);
    }

    /**
     * 接收 USDT 链上监听服务推送的到账回调。
     * <p>密钥只认请求头 {@code X-Callback-Secret}，请求体带 secret 字段直接拒绝（M2）。
     * TxHash 必填且全局去重：同一 TxHash 只能确认一单，复用直接拒绝（H3）；
     * 同一订单的重复回调由 confirmPayment 的幂等保护放行。</p>
     *
     * @param headerSecret 请求头携带的回调密钥
     * @param body         JSON 请求体（含 order_no、tx_hash 等字段）
     * @return 处理结果 JSON
     */
    @PostMapping(ApiPathConstants.USDT_CALLBACK_SUB)
    public ResponseEntity<Map<String, Object>> usdtCallback(
            @RequestHeader(value = PaymentConstants.HEADER_USDT_CALLBACK_SECRET, required = false) String headerSecret,
            @RequestBody Map<String, Object> body) {
        if (!verifyUsdtSecretHeaderOnly(headerSecret, body)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    PaymentConstants.FIELD_OK, false,
                    PaymentConstants.FIELD_MESSAGE, MessageConstants.ERR_INVALID_CALLBACK_SECRET
            ));
        }
        String orderNo = String.valueOf(body.getOrDefault(PaymentConstants.FIELD_ORDER_NO, SettingKeyConstants.EMPTY)).trim();
        String txHash = String.valueOf(body.getOrDefault(PaymentConstants.FIELD_TX_HASH, SettingKeyConstants.EMPTY)).trim();
        if (orderNo.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    PaymentConstants.FIELD_OK, false,
                    PaymentConstants.FIELD_MESSAGE, MessageConstants.ERR_ORDER_NO_REQUIRED
            ));
        }
        if (txHash.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    PaymentConstants.FIELD_OK, false,
                    PaymentConstants.FIELD_MESSAGE, MessageConstants.ERR_TX_HASH_REQUIRED
            ));
        }
        try {
            // 先确认订单存在，再做 TxHash 去重：避免用 409 响应向调用方泄露 TxHash 是否已被使用
            orderService.getByOrderNo(orderNo);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of(
                    PaymentConstants.FIELD_OK, false,
                    PaymentConstants.FIELD_MESSAGE, MessageConstants.ERR_ORDER_NOT_FOUND
            ));
        }
        if (orderService.isTxHashAlreadyUsed(txHash, orderNo)) {
            log.warn("USDT 回调 TxHash 已被其他订单使用，拒绝确认：订单号 {}，TxHash {}", orderNo, txHash);
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    PaymentConstants.FIELD_OK, false,
                    PaymentConstants.FIELD_MESSAGE, MessageConstants.ERR_TX_HASH_REUSED
            ));
        }
        try {
            orderService.confirmPayment(orderNo, txHash, MessageConstants.REMARK_USDT_AUTO_CALLBACK);
            return ResponseEntity.ok(Map.of(
                    PaymentConstants.FIELD_OK, true,
                    PaymentConstants.FIELD_ORDER_NO, orderNo
            ));
        } catch (Exception e) {
            log.warn("USDT 回调处理失败，订单号 {}: {}", orderNo, e.getMessage());
            return ResponseEntity.badRequest().body(Map.of(
                    PaymentConstants.FIELD_OK, false,
                    PaymentConstants.FIELD_MESSAGE, e.getMessage()
            ));
        }
    }

    /**
     * 接收 USDT 链上监听服务推送的精确金额到账回调。
     * <p>与 Jk Digital 的精确金额识别机制一致：监听方按（网络，精确到账金额）匹配
     * 待支付订单；密钥校验与旧回调共用同一密钥（仅请求头，M2）。
     * TxHash 自本版本起必填且全局去重，复用直接拒绝（H3）；服务层在匹配确认前
     * 会再次校验去重。</p>
     *
     * @param headerSecret 请求头携带的回调密钥
     * @param body         JSON 请求体（含 network、amount、tx_hash 等字段）
     * @return 处理结果 JSON（命中返回订单号，未命中返回 404）
     */
    @PostMapping(ApiPathConstants.USDT_EXACT_MATCH_SUB)
    public ResponseEntity<Map<String, Object>> usdtExactMatch(
            @RequestHeader(value = PaymentConstants.HEADER_USDT_CALLBACK_SECRET, required = false) String headerSecret,
            @RequestBody Map<String, Object> body) {
        if (!verifyUsdtSecretHeaderOnly(headerSecret, body)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    PaymentConstants.FIELD_OK, false,
                    PaymentConstants.FIELD_MESSAGE, MessageConstants.ERR_INVALID_CALLBACK_SECRET
            ));
        }
        String networkRaw = String.valueOf(body.getOrDefault(PaymentConstants.FIELD_NETWORK, SettingKeyConstants.EMPTY)).trim();
        String amountRaw = String.valueOf(body.getOrDefault(PaymentConstants.FIELD_AMOUNT, SettingKeyConstants.EMPTY)).trim();
        String txHash = String.valueOf(body.getOrDefault(PaymentConstants.FIELD_TX_HASH, SettingKeyConstants.EMPTY)).trim();
        if (networkRaw.isEmpty() || amountRaw.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    PaymentConstants.FIELD_OK, false,
                    PaymentConstants.FIELD_MESSAGE, PaymentConstants.ERR_EXACT_MATCH_PARAMS_REQUIRED
            ));
        }
        if (txHash.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of(
                    PaymentConstants.FIELD_OK, false,
                    PaymentConstants.FIELD_MESSAGE, MessageConstants.ERR_TX_HASH_REQUIRED
            ));
        }
        if (orderService.isTxHashAlreadyUsed(txHash, null)) {
            log.warn("USDT 精确金额回调 TxHash 已被其他订单使用，拒绝确认：网络 {} 金额 {} TxHash {}",
                    networkRaw, amountRaw, txHash);
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                    PaymentConstants.FIELD_OK, false,
                    PaymentConstants.FIELD_MESSAGE, MessageConstants.ERR_TX_HASH_REUSED
            ));
        }
        try {
            BigDecimal amount = new BigDecimal(amountRaw);
            Optional<StoreOrder> matched = orderService.confirmPaymentByExactAmount(
                    UsdtNetwork.fromCode(networkRaw), amount, txHash);
            if (matched.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                        PaymentConstants.FIELD_OK, false,
                        PaymentConstants.FIELD_MESSAGE, PaymentConstants.ERR_EXACT_MATCH_NOT_FOUND
                ));
            }
            return ResponseEntity.ok(Map.of(
                    PaymentConstants.FIELD_OK, true,
                    PaymentConstants.FIELD_ORDER_NO, matched.get().getOrderNo()
            ));
        } catch (NumberFormatException e) {
            return ResponseEntity.badRequest().body(Map.of(
                    PaymentConstants.FIELD_OK, false,
                    PaymentConstants.FIELD_MESSAGE, PaymentConstants.ERR_EXACT_MATCH_PARAMS_REQUIRED
            ));
        } catch (IllegalStateException e) {
            // TxHash 去重（服务层二次校验）与其他状态异常：去重返回 409，其余返回 400
            if (MessageConstants.ERR_TX_HASH_REUSED.equals(e.getMessage())) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of(
                        PaymentConstants.FIELD_OK, false,
                        PaymentConstants.FIELD_MESSAGE, MessageConstants.ERR_TX_HASH_REUSED
                ));
            }
            log.warn("USDT 精确金额回调处理失败，网络 {} 金额 {}: {}", networkRaw, amountRaw, e.getMessage());
            return ResponseEntity.badRequest().body(Map.of(
                    PaymentConstants.FIELD_OK, false,
                    PaymentConstants.FIELD_MESSAGE, e.getMessage()
            ));
        } catch (Exception e) {
            log.warn("USDT 精确金额回调处理失败，网络 {} 金额 {}: {}", networkRaw, amountRaw, e.getMessage());
            return ResponseEntity.badRequest().body(Map.of(
                    PaymentConstants.FIELD_OK, false,
                    PaymentConstants.FIELD_MESSAGE, e.getMessage()
            ));
        }
    }

    /**
     * 接收第三方支付网关异步通知（仅 POST + MD5 验签）。
     * <p>仅接受 POST：GET 会把签名参数（含签名值）暴露在 URL 中，易落入访问日志
     * 与 Referer（M1）。签名仍为 MD5——易支付类网关协议强制要求，不可更换。
     * 确认收款前校验通知金额 {@code money} 与订单应付总额一致，不一致直接拒绝
     * 并记告警日志，不确认收款（H3）。</p>
     *
     * @param params 网关推送参数映射
     * @return 标准应答文本（success / fail）
     */
    @PostMapping(ApiPathConstants.GATEWAY_NOTIFY_SUB)
    public ResponseEntity<String> gatewayNotify(@RequestParam Map<String, String> params) {
        if (!paymentGatewayService.verifyGatewayCallback(params)) {
            log.warn("第三方支付回调签名校验未通过，参数键集合: {}", params.keySet());
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(PaymentConstants.NOTIFY_RESPONSE_FAIL);
        }
        String tradeStatus = params.getOrDefault(PaymentConstants.PARAM_TRADE_STATUS, PaymentConstants.TRADE_STATUS_SUCCESS);
        if (!PaymentConstants.TRADE_STATUS_SUCCESS.equalsIgnoreCase(tradeStatus)
                && !PaymentConstants.TRADE_STATUS_SUCCESS_ALT.equalsIgnoreCase(tradeStatus)) {
            return ResponseEntity.ok(PaymentConstants.NOTIFY_RESPONSE_SUCCESS);
        }
        String orderNo = params.getOrDefault(PaymentConstants.PARAM_OUT_TRADE_NO, SettingKeyConstants.EMPTY).trim();
        String tradeNo = params.getOrDefault(PaymentConstants.PARAM_TRADE_NO, SettingKeyConstants.EMPTY).trim();
        if (orderNo.isEmpty()) {
            return ResponseEntity.badRequest().body(PaymentConstants.NOTIFY_RESPONSE_FAIL);
        }
        StoreOrder order;
        try {
            order = orderService.getByOrderNo(orderNo);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(PaymentConstants.NOTIFY_RESPONSE_FAIL);
        }
        BigDecimal notifiedMoney = parseMoney(params.get(PaymentConstants.PARAM_MONEY));
        BigDecimal orderTotal = order.getTotalAmount().setScale(2, RoundingMode.HALF_UP);
        if (notifiedMoney == null || notifiedMoney.setScale(2, RoundingMode.HALF_UP).compareTo(orderTotal) != 0) {
            log.warn("第三方支付回调金额与订单应付金额不一致，拒绝确认：订单号 {}，通知金额 {}，订单金额 {}",
                    orderNo, params.get(PaymentConstants.PARAM_MONEY), orderTotal.toPlainString());
            return ResponseEntity.badRequest().body(PaymentConstants.NOTIFY_RESPONSE_FAIL);
        }
        try {
            orderService.confirmPayment(orderNo, tradeNo, MessageConstants.REMARK_GATEWAY_AUTO_NOTIFY);
            return ResponseEntity.ok(PaymentConstants.NOTIFY_RESPONSE_SUCCESS);
        } catch (Exception e) {
            log.error("第三方支付异步通知处理异常，订单号 {}", orderNo, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(PaymentConstants.NOTIFY_RESPONSE_FAIL);
        }
    }

    private BigDecimal parseMoney(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(raw.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
