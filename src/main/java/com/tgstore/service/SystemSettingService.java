package com.tgstore.service;

import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.SystemSetting;
import com.tgstore.model.enums.PaymentMethod;
import com.tgstore.repository.SystemSettingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 系统配置管理与内存缓存服务。
 * <p>负责初始化商城、Bot Webhook 及支付渠道默认配置，支持管理后台热更新。</p>
 */
@Service
public class SystemSettingService {

    private final SystemSettingRepository settingRepository;
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    public SystemSettingService(SystemSettingRepository settingRepository) {
        this.settingRepository = settingRepository;
    }

    /**
     * 首次启动时向 sys_setting 表写入缺失的默认配置项并刷新缓存。
     */
    @Transactional
    public void initializeDefaults() {
        String randomSecret = generateSecret();
        String randomUsdtSecret = generateSecret();

        Map<String, SettingDefault> defaults = new LinkedHashMap<>();
        defaults.put(SettingKeyConstants.STORE_NAME,
                new SettingDefault(SettingKeyConstants.DEFAULT_STORE_NAME, SettingKeyConstants.CATEGORY_STORE, "商城名称"));
        defaults.put(SettingKeyConstants.STORE_CURRENCY,
                new SettingDefault(SettingKeyConstants.DEFAULT_CURRENCY, SettingKeyConstants.CATEGORY_STORE, "基础计价货币（如 CNY / USD）"));
        defaults.put(SettingKeyConstants.STORE_ORDER_EXPIRE_MINUTES,
                new SettingDefault(SettingKeyConstants.DEFAULT_ORDER_EXPIRE_MINUTES_STR, SettingKeyConstants.CATEGORY_STORE, "未支付订单自动过期时间（分钟）"));

        defaults.put(SettingKeyConstants.BOT_TOKEN,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_BOT, "Telegram Bot Token（从 @BotFather 获取）"));
        defaults.put(SettingKeyConstants.BOT_USERNAME,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_BOT, "机器人用户名（不含 @）"));
        defaults.put(SettingKeyConstants.BOT_WEBHOOK_URL,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_BOT, "公网 HTTPS Webhook 地址"));
        defaults.put(SettingKeyConstants.BOT_WEBHOOK_SECRET,
                new SettingDefault(randomSecret, SettingKeyConstants.CATEGORY_BOT, "Webhook 校验密钥"));
        defaults.put(SettingKeyConstants.BOT_WELCOME_MESSAGE,
                new SettingDefault(SettingKeyConstants.DEFAULT_WELCOME_MESSAGE, SettingKeyConstants.CATEGORY_BOT, "/start 欢迎语"));
        defaults.put(SettingKeyConstants.BOT_HELP_MESSAGE,
                new SettingDefault(SettingKeyConstants.DEFAULT_HELP_MESSAGE, SettingKeyConstants.CATEGORY_BOT, "帮助说明文案"));
        defaults.put(SettingKeyConstants.BOT_SUPPORT_CONTACT,
                new SettingDefault(SettingKeyConstants.DEFAULT_SUPPORT_CONTACT, SettingKeyConstants.CATEGORY_BOT, "客服联系方式"));
        defaults.put(SettingKeyConstants.BOT_PROXY_ENABLED,
                new SettingDefault(SettingKeyConstants.VALUE_FALSE, SettingKeyConstants.CATEGORY_BOT, "是否启用 HTTP 代理访问 Telegram API"));
        defaults.put(SettingKeyConstants.BOT_PROXY_HOST,
                new SettingDefault(SettingKeyConstants.DEFAULT_PROXY_HOST, SettingKeyConstants.CATEGORY_BOT, "代理主机地址"));
        defaults.put(SettingKeyConstants.BOT_PROXY_PORT,
                new SettingDefault(SettingKeyConstants.DEFAULT_PROXY_PORT_STR, SettingKeyConstants.CATEGORY_BOT, "代理端口"));
        defaults.put(SettingKeyConstants.BOT_RATE_LIMIT_PER_SECOND,
                new SettingDefault(SettingKeyConstants.DEFAULT_RATE_LIMIT_PER_SECOND_STR, SettingKeyConstants.CATEGORY_BOT, "机器人每秒对外请求上限（Jk 实测为 3 请求/秒）"));
        defaults.put(SettingKeyConstants.BOT_ANNOUNCE_CHANNEL,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_BOT, "公告频道用户名（展示用，如 @allAiTools_claude_gpt）"));

        defaults.put(SettingKeyConstants.PAY_BALANCE_ENABLED,
                new SettingDefault(SettingKeyConstants.VALUE_TRUE, SettingKeyConstants.CATEGORY_PAYMENT, "是否启用站内余额支付"));

        defaults.put(SettingKeyConstants.PAY_USDT_ENABLED,
                new SettingDefault(SettingKeyConstants.VALUE_TRUE, SettingKeyConstants.CATEGORY_PAYMENT, "是否启用 USDT 支付"));
        defaults.put(SettingKeyConstants.PAY_USDT_NETWORK,
                new SettingDefault(SettingKeyConstants.DEFAULT_USDT_NETWORK, SettingKeyConstants.CATEGORY_PAYMENT, "USDT 收款网络（如 TRC20 / BEP20）"));
        defaults.put(SettingKeyConstants.PAY_USDT_ADDRESS,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_PAYMENT, "USDT 收款钱包地址（旧版单地址，保留作兜底）"));
        defaults.put(SettingKeyConstants.PAY_USDT_ADDRESS_BEP20,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_PAYMENT, "USDT BEP20（BSC）收款地址"));
        defaults.put(SettingKeyConstants.PAY_USDT_ADDRESS_TON,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_PAYMENT, "USDT TON 收款地址"));
        defaults.put(SettingKeyConstants.PAY_USDT_ADDRESS_POLYGON,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_PAYMENT, "USDT Polygon（MATIC）收款地址"));
        defaults.put(SettingKeyConstants.PAY_USDT_EXPIRE_MINUTES,
                new SettingDefault(SettingKeyConstants.DEFAULT_USDT_EXPIRE_MINUTES_STR, SettingKeyConstants.CATEGORY_PAYMENT, "USDT 精确金额订单过期时间（分钟，Jk 实测 15 分钟）"));
        defaults.put(SettingKeyConstants.PAY_USDT_EXACT_SUFFIX,
                new SettingDefault(SettingKeyConstants.DEFAULT_USDT_EXACT_SUFFIX_STR, SettingKeyConstants.CATEGORY_PAYMENT, "USDT 精确金额识别后缀（默认 0.0001，每单递增避免冲突）"));
        defaults.put(SettingKeyConstants.RECHARGE_MIN_AMOUNT,
                new SettingDefault(SettingKeyConstants.DEFAULT_RECHARGE_MIN_AMOUNT_STR, SettingKeyConstants.CATEGORY_PAYMENT, "充值金额下限（Jk 实测 $0 起）"));
        defaults.put(SettingKeyConstants.RECHARGE_MAX_AMOUNT,
                new SettingDefault(SettingKeyConstants.DEFAULT_RECHARGE_MAX_AMOUNT_STR, SettingKeyConstants.CATEGORY_PAYMENT, "充值金额上限（Jk 实测 $500 封顶）"));
        defaults.put(SettingKeyConstants.PAY_USDT_RATE,
                new SettingDefault(SettingKeyConstants.DEFAULT_USDT_RATE_STR, SettingKeyConstants.CATEGORY_PAYMENT, "1 基础货币对应的 USDT 汇率"));
        defaults.put(SettingKeyConstants.PAY_USDT_CALLBACK_SECRET,
                new SettingDefault(randomUsdtSecret, SettingKeyConstants.CATEGORY_PAYMENT, "USDT 自动监听回调密钥"));
        defaults.put(SettingKeyConstants.PAY_USDT_NOTE,
                new SettingDefault(SettingKeyConstants.DEFAULT_USDT_NOTE, SettingKeyConstants.CATEGORY_PAYMENT, "USDT 支付提示语"));

        defaults.put(SettingKeyConstants.PAY_GATEWAY_ENABLED,
                new SettingDefault(SettingKeyConstants.VALUE_FALSE, SettingKeyConstants.CATEGORY_PAYMENT, "是否启用第三方支付网关"));
        defaults.put(SettingKeyConstants.PAY_GATEWAY_NAME,
                new SettingDefault(SettingKeyConstants.DEFAULT_GATEWAY_NAME, SettingKeyConstants.CATEGORY_PAYMENT, "第三方支付展示名称"));
        defaults.put(SettingKeyConstants.PAY_GATEWAY_API_URL,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_PAYMENT, "第三方支付收银台/下单地址"));
        defaults.put(SettingKeyConstants.PAY_GATEWAY_MERCHANT_ID,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_PAYMENT, "商户号（pid / merchant_id）"));
        defaults.put(SettingKeyConstants.PAY_GATEWAY_SECRET_KEY,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_PAYMENT, "商户签名密钥"));
        defaults.put(SettingKeyConstants.PAY_GATEWAY_NOTIFY_URL,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_PAYMENT, "异步通知地址"));
        defaults.put(SettingKeyConstants.PAY_GATEWAY_RETURN_URL,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_PAYMENT, "支付完成跳转地址"));

        defaults.put(SettingKeyConstants.PAY_MANUAL_ENABLED,
                new SettingDefault(SettingKeyConstants.VALUE_TRUE, SettingKeyConstants.CATEGORY_PAYMENT, "是否启用人工转账确认"));
        defaults.put(SettingKeyConstants.PAY_MANUAL_TITLE,
                new SettingDefault(SettingKeyConstants.DEFAULT_MANUAL_TITLE, SettingKeyConstants.CATEGORY_PAYMENT, "人工支付展示名称"));
        defaults.put(SettingKeyConstants.PAY_MANUAL_INSTRUCTIONS,
                new SettingDefault(SettingKeyConstants.DEFAULT_MANUAL_INSTRUCTIONS, SettingKeyConstants.CATEGORY_PAYMENT, "人工转账说明"));

        // 会员等级门槛与邀请返利的默认值为保守估计，Jk 侧真实数值未验证，待手机核对后在后台调整
        defaults.put(SettingKeyConstants.LEVEL_SILVER_MIN_SPEND,
                new SettingDefault(SettingKeyConstants.DEFAULT_LEVEL_SILVER_MIN_SPEND_STR, SettingKeyConstants.CATEGORY_MEMBERSHIP, "升至 Silver 所需累计消费"));
        defaults.put(SettingKeyConstants.LEVEL_GOLD_MIN_SPEND,
                new SettingDefault(SettingKeyConstants.DEFAULT_LEVEL_GOLD_MIN_SPEND_STR, SettingKeyConstants.CATEGORY_MEMBERSHIP, "升至 Gold 所需累计消费"));
        defaults.put(SettingKeyConstants.LEVEL_VIP_MIN_SPEND,
                new SettingDefault(SettingKeyConstants.DEFAULT_LEVEL_VIP_MIN_SPEND_STR, SettingKeyConstants.CATEGORY_MEMBERSHIP, "升至 VIP 所需累计消费"));
        defaults.put(SettingKeyConstants.INVITE_COMMISSION_RATE,
                new SettingDefault(SettingKeyConstants.DEFAULT_INVITE_COMMISSION_RATE_STR, SettingKeyConstants.CATEGORY_INVITE, "邀请返利比例（小数，如 0.05 表示 5%，待手机核对）"));
        defaults.put(SettingKeyConstants.INVITE_COMMISSION_AUTO_CREDIT,
                new SettingDefault(SettingKeyConstants.VALUE_FALSE, SettingKeyConstants.CATEGORY_INVITE, "邀请佣金是否自动发放到余额（默认仅统计不自动入账）"));
        defaults.put(SettingKeyConstants.INVITE_WITHDRAW_NOTE,
                new SettingDefault(SettingKeyConstants.DEFAULT_INVITE_WITHDRAW_NOTE, SettingKeyConstants.CATEGORY_INVITE, "邀请页提现/结算说明文案"));
        defaults.put(SettingKeyConstants.RESELLER_ENABLED,
                new SettingDefault(SettingKeyConstants.VALUE_TRUE, SettingKeyConstants.CATEGORY_RESELLER, "是否启用分销商 API"));
        defaults.put(SettingKeyConstants.RESELLER_DOCS_URL,
                new SettingDefault(SettingKeyConstants.DEFAULT_RESELLER_DOCS_URL, SettingKeyConstants.CATEGORY_RESELLER, "分销商 API 文档地址"));

        LocalDateTime now = LocalDateTime.now();
        for (Map.Entry<String, SettingDefault> entry : defaults.entrySet()) {
            if (!settingRepository.existsById(entry.getKey())) {
                SettingDefault def = entry.getValue();
                settingRepository.save(new SystemSetting(entry.getKey(), def.value(), def.category(), def.description(), now));
            }
        }
        reloadCache();
    }

    /**
     * 从数据库全量重载配置缓存。
     */
    public void reloadCache() {
        cache.clear();
        for (SystemSetting setting : settingRepository.findAll()) {
            cache.put(setting.getSettingKey(), setting.getSettingValue() == null ? SettingKeyConstants.EMPTY : setting.getSettingValue());
        }
    }

    /**
     * 获取配置项字符串值，若为空则返回默认值。
     *
     * @param key          配置键
     * @param defaultValue 默认值
     * @return 配置值
     */
    public String get(String key, String defaultValue) {
        if (cache.isEmpty()) {
            reloadCache();
        }
        String value = cache.get(key);
        return (value == null || value.isEmpty()) ? defaultValue : value;
    }

    /**
     * 获取配置项原始值（未配置时返回空串）。
     *
     * @param key 配置键
     * @return 原始配置字符串
     */
    public String getRaw(String key) {
        if (cache.isEmpty()) {
            reloadCache();
        }
        return cache.getOrDefault(key, SettingKeyConstants.EMPTY);
    }

    /**
     * 读取布尔类型配置项。
     *
     * @param key          配置键
     * @param defaultValue 默认值
     * @return 布尔值
     */
    public boolean getBoolean(String key, boolean defaultValue) {
        String val = getRaw(key);
        if (val.isBlank()) {
            return defaultValue;
        }
        return SettingKeyConstants.VALUE_TRUE.equalsIgnoreCase(val)
                || SettingKeyConstants.VALUE_ONE.equals(val)
                || SettingKeyConstants.VALUE_ON.equalsIgnoreCase(val);
    }

    /**
     * 读取整数类型配置项。
     *
     * @param key          配置键
     * @param defaultValue 默认值
     * @return 整数值
     */
    public int getInt(String key, int defaultValue) {
        try {
            String val = getRaw(key);
            return val.isBlank() ? defaultValue : Integer.parseInt(val.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /**
     * 读取高精度十进制数值配置项。
     *
     * @param key          配置键
     * @param defaultValue 默认值
     * @return BigDecimal 数值
     */
    public BigDecimal getBigDecimal(String key, BigDecimal defaultValue) {
        try {
            String val = getRaw(key);
            return val.isBlank() ? defaultValue : new BigDecimal(val.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /**
     * 返回全部配置项的有序副本，供后台表单渲染。
     *
     * @return 配置键值映射
     */
    public Map<String, String> getAllAsMap() {
        if (cache.isEmpty()) {
            reloadCache();
        }
        return new LinkedHashMap<>(cache);
    }

    /**
     * 批量保存配置并同步刷新内存缓存。
     *
     * @param values   待更新配置键值集合
     * @param category 所属配置分类
     */
    @Transactional
    public void updateSettings(Map<String, String> values, String category) {
        LocalDateTime now = LocalDateTime.now();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            String key = entry.getKey();
            String val = entry.getValue() == null ? SettingKeyConstants.EMPTY : entry.getValue().trim();
            SystemSetting setting = settingRepository.findById(key)
                    .orElseGet(() -> new SystemSetting(key, val, category, SettingKeyConstants.EMPTY, now));
            setting.setSettingValue(val);
            setting.setUpdatedAt(now);
            settingRepository.save(setting);
            cache.put(key, val);
        }
    }

    /**
     * 查询当前已启用的支付方式列表。
     *
     * @param forRecharge 是否用于余额充值（充值场景排除站内余额自身）
     * @return 可用支付方式列表
     */
    public List<PaymentMethod> getEnabledPaymentMethods(boolean forRecharge) {
        List<PaymentMethod> methods = new ArrayList<>();
        if (!forRecharge && getBoolean(SettingKeyConstants.PAY_BALANCE_ENABLED, true)) {
            methods.add(PaymentMethod.BALANCE);
        }
        if (getBoolean(SettingKeyConstants.PAY_USDT_ENABLED, false)) {
            methods.add(PaymentMethod.USDT);
        }
        if (getBoolean(SettingKeyConstants.PAY_GATEWAY_ENABLED, false)) {
            methods.add(PaymentMethod.THIRD_PARTY);
        }
        if (getBoolean(SettingKeyConstants.PAY_MANUAL_ENABLED, false)) {
            methods.add(PaymentMethod.MANUAL);
        }
        return methods;
    }

    /**
     * 判断指定支付方式在当前场景下是否启用。
     *
     * @param method      支付方式枚举
     * @param forRecharge 是否充值场景
     * @return 是否可用
     */
    public boolean isPaymentMethodEnabled(PaymentMethod method, boolean forRecharge) {
        return getEnabledPaymentMethods(forRecharge).contains(method);
    }

    /**
     * 获取面向用户展示的支付方式名称。
     *
     * @param method 支付方式枚举
     * @return 中文展示名称
     */
    public String getPaymentDisplayName(PaymentMethod method) {
        return switch (method) {
            case BALANCE -> MessageConstants.PAY_LABEL_BALANCE;
            case USDT -> MessageConstants.PAY_LABEL_USDT_PREFIX
                    + get(SettingKeyConstants.PAY_USDT_NETWORK, SettingKeyConstants.DEFAULT_USDT_NETWORK)
                    + MessageConstants.PAY_LABEL_USDT_SUFFIX;
            case THIRD_PARTY -> get(SettingKeyConstants.PAY_GATEWAY_NAME, SettingKeyConstants.DEFAULT_GATEWAY_NAME);
            case MANUAL -> get(SettingKeyConstants.PAY_MANUAL_TITLE, SettingKeyConstants.DEFAULT_MANUAL_TITLE);
        };
    }

    private String generateSecret() {
        byte[] bytes = new byte[OrderConstants.SECRET_BYTE_LENGTH];
        new SecureRandom().nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    private record SettingDefault(String value, String category, String description) {
    }
}
