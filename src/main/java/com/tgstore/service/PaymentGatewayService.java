package com.tgstore.service;

import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.PaymentConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.StoreOrder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;

/**
 * 支付通道金额换算、第三方网关下单链接生成及回调验签服务。
 */
@Service
public class PaymentGatewayService {

    private final SystemSettingService settingService;

    public PaymentGatewayService(SystemSettingService settingService) {
        this.settingService = settingService;
    }

    /**
     * 按系统配置汇率将基础货币金额换算为 USDT 应付金额（向上保留 2 位小数）。
     *
     * @param baseAmount 商城基础货币金额
     * @return USDT 金额
     */
    public BigDecimal calculateUsdtAmount(BigDecimal baseAmount) {
        BigDecimal rate = settingService.getBigDecimal(SettingKeyConstants.PAY_USDT_RATE, PaymentConstants.DEFAULT_USDT_RATE);
        if (rate.compareTo(BigDecimal.ZERO) <= 0) {
            rate = BigDecimal.ONE;
        }
        return baseAmount.multiply(rate).setScale(2, RoundingMode.UP);
    }

    /**
     * 生成兼容标准易支付 / 自定义商户网关的 MD5 签名收银台链接。
     *
     * @param order 订单实体
     * @return 签名后的支付链接，未配置网关地址时返回空串
     */
    public String buildThirdPartyPayUrl(StoreOrder order) {
        String apiUrl = settingService.getRaw(SettingKeyConstants.PAY_GATEWAY_API_URL);
        if (apiUrl.isBlank()) {
            return SettingKeyConstants.EMPTY;
        }
        String merchantId = settingService.getRaw(SettingKeyConstants.PAY_GATEWAY_MERCHANT_ID);
        String secretKey = settingService.getRaw(SettingKeyConstants.PAY_GATEWAY_SECRET_KEY);
        String notifyUrl = settingService.getRaw(SettingKeyConstants.PAY_GATEWAY_NOTIFY_URL);
        String returnUrl = settingService.getRaw(SettingKeyConstants.PAY_GATEWAY_RETURN_URL);

        TreeMap<String, String> params = new TreeMap<>();
        params.put(PaymentConstants.PARAM_PID, merchantId);
        params.put(PaymentConstants.PARAM_OUT_TRADE_NO, order.getOrderNo());
        params.put(PaymentConstants.PARAM_NAME, order.getProductName());
        params.put(PaymentConstants.PARAM_MONEY, order.getTotalAmount().setScale(2, RoundingMode.HALF_UP).toPlainString());
        if (!notifyUrl.isBlank()) {
            params.put(PaymentConstants.PARAM_NOTIFY_URL, notifyUrl);
        }
        if (!returnUrl.isBlank()) {
            params.put(PaymentConstants.PARAM_RETURN_URL, returnUrl);
        }

        String sign = signParams(params, secretKey);
        StringBuilder query = new StringBuilder();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if (!query.isEmpty()) {
                query.append(PaymentConstants.QUERY_SEP_AMP);
            }
            query.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8))
                    .append(PaymentConstants.KV_EQUALS)
                    .append(URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8));
        }
        query.append(PaymentConstants.QUERY_SEP_AMP)
                .append(PaymentConstants.PARAM_SIGN).append(PaymentConstants.KV_EQUALS).append(sign)
                .append(PaymentConstants.QUERY_SEP_AMP)
                .append(PaymentConstants.PARAM_SIGN_TYPE).append(PaymentConstants.KV_EQUALS).append(PaymentConstants.SIGN_TYPE_MD5);

        String separator = apiUrl.contains(PaymentConstants.QUERY_SEP_QUESTION)
                ? PaymentConstants.QUERY_SEP_AMP : PaymentConstants.QUERY_SEP_QUESTION;
        return apiUrl + separator + query;
    }

    /**
     * 校验第三方支付网关回调参数的 MD5 签名。
     *
     * @param params 回调参数集合
     * @return 签名是否合法
     */
    public boolean verifyGatewayCallback(Map<String, String> params) {
        String secretKey = settingService.getRaw(SettingKeyConstants.PAY_GATEWAY_SECRET_KEY);
        if (secretKey.isBlank()) {
            return false;
        }
        String receivedSign = params.get(PaymentConstants.PARAM_SIGN);
        if (receivedSign == null || receivedSign.isBlank()) {
            return false;
        }
        TreeMap<String, String> sorted = new TreeMap<>();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            String key = entry.getKey();
            String val = entry.getValue();
            if (PaymentConstants.PARAM_SIGN.equalsIgnoreCase(key)
                    || PaymentConstants.PARAM_SIGN_TYPE.equalsIgnoreCase(key)
                    || val == null || val.isBlank()) {
                continue;
            }
            sorted.put(key, val);
        }
        String expected = signParams(sorted, secretKey);
        // 使用常量时间比较防止时序侧信道攻击
        return MessageDigest.isEqual(
                expected.toLowerCase().getBytes(StandardCharsets.UTF_8),
                receivedSign.trim().toLowerCase().getBytes(StandardCharsets.UTF_8)
        );
    }

    /**
     * 校验 USDT 自动监听回调接口密钥。
     *
     * @param providedSecret 调用方传入的回调密钥
     * @return 密钥是否匹配
     */
    public boolean verifyUsdtCallbackSecret(String providedSecret) {
        String configured = settingService.getRaw(SettingKeyConstants.PAY_USDT_CALLBACK_SECRET);
        if (configured.isBlank() || providedSecret == null || providedSecret.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(
                configured.getBytes(StandardCharsets.UTF_8),
                providedSecret.trim().getBytes(StandardCharsets.UTF_8)
        );
    }

    /**
     * 按字典序拼接参数并追加商户密钥后计算小写 MD5 十六进制摘要。
     *
     * @param sortedParams 已排序参数映射
     * @param secretKey    商户签名密钥
     * @return MD5 签名结果
     */
    public String signParams(TreeMap<String, String> sortedParams, String secretKey) {
        StringBuilder raw = new StringBuilder();
        for (Map.Entry<String, String> entry : sortedParams.entrySet()) {
            if (!raw.isEmpty()) {
                raw.append(PaymentConstants.QUERY_SEP_AMP);
            }
            raw.append(entry.getKey()).append(PaymentConstants.KV_EQUALS).append(entry.getValue());
        }
        raw.append(secretKey);
        return md5Hex(raw.toString());
    }

    private String md5Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance(PaymentConstants.SIGN_TYPE_MD5);
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(MessageConstants.ERR_MD5_UNAVAILABLE, e);
        }
    }
}
