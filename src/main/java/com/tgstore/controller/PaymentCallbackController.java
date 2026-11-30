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
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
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
     * 接收 USDT 链上监听服务推送的到账回调。
     *
     * @param headerSecret 请求头携带的回调密钥
     * @param body         JSON 请求体（含 order_no、tx_hash 等字段）
     * @return 处理结果 JSON
     */
    @PostMapping(ApiPathConstants.USDT_CALLBACK_SUB)
    public ResponseEntity<Map<String, Object>> usdtCallback(
            @RequestHeader(value = PaymentConstants.HEADER_USDT_CALLBACK_SECRET, required = false) String headerSecret,
            @RequestBody Map<String, Object> body) {
        String secret = headerSecret != null
                ? headerSecret
                : String.valueOf(body.getOrDefault(PaymentConstants.FIELD_SECRET, SettingKeyConstants.EMPTY));
        if (!paymentGatewayService.verifyUsdtCallbackSecret(secret)) {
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
     * 待支付订单，无需用户提交 TxHash。请求体含 network（BEP20 / TON / Polygon）、
     * amount（精确金额，如 12.0001）与可选 tx_hash；密钥校验与旧回调共用同一密钥。</p>
     *
     * @param headerSecret 请求头携带的回调密钥
     * @param body         JSON 请求体（含 network、amount、tx_hash 等字段）
     * @return 处理结果 JSON（命中返回订单号，未命中返回 404）
     */
    @PostMapping(ApiPathConstants.USDT_EXACT_MATCH_SUB)
    public ResponseEntity<Map<String, Object>> usdtExactMatch(
            @RequestHeader(value = PaymentConstants.HEADER_USDT_CALLBACK_SECRET, required = false) String headerSecret,
            @RequestBody Map<String, Object> body) {
        String secret = headerSecret != null
                ? headerSecret
                : String.valueOf(body.getOrDefault(PaymentConstants.FIELD_SECRET, SettingKeyConstants.EMPTY));
        if (!paymentGatewayService.verifyUsdtCallbackSecret(secret)) {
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
        } catch (Exception e) {
            log.warn("USDT 精确金额回调处理失败，网络 {} 金额 {}: {}", networkRaw, amountRaw, e.getMessage());
            return ResponseEntity.badRequest().body(Map.of(
                    PaymentConstants.FIELD_OK, false,
                    PaymentConstants.FIELD_MESSAGE, e.getMessage()
            ));
        }
    }

    /**
     * 接收第三方支付网关异步通知（兼容 GET/POST 表单参数与 MD5 验签）。
     *
     * @param params 网关推送参数映射
     * @return 标准应答文本（success / fail）
     */
    @RequestMapping(value = ApiPathConstants.GATEWAY_NOTIFY_SUB, method = {RequestMethod.GET, RequestMethod.POST})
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
        try {
            orderService.confirmPayment(orderNo, tradeNo, MessageConstants.REMARK_GATEWAY_AUTO_NOTIFY);
            return ResponseEntity.ok(PaymentConstants.NOTIFY_RESPONSE_SUCCESS);
        } catch (Exception e) {
            log.error("第三方支付异步通知处理异常，订单号 {}", orderNo, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(PaymentConstants.NOTIFY_RESPONSE_FAIL);
        }
    }
}
