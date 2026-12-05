package com.tgstore.service;

import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.SystemSetting;
import com.tgstore.model.enums.PaymentMethod;
import com.tgstore.repository.SystemSettingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 系统配置管理与内存缓存服务。
 * <p>负责初始化商城、Bot Webhook 及支付渠道默认配置，支持管理后台热更新。</p>
 */
@Service
public class SystemSettingService {

    private static final Logger log = LoggerFactory.getLogger(SystemSettingService.class);

    /**
     * 必须加密存储的密钥配置键。缓存与数据库中保存的是 AES-256-GCM 密文信封，
     * 业务代码读取明文必须走 {@link #getSecret(String)}，禁止用 {@link #getRaw(String)} 读取这些键。
     */
    public static final Set<String> SECRET_KEYS = Set.of(
            SettingKeyConstants.BOT_TOKEN,
            SettingKeyConstants.BOT_WEBHOOK_SECRET,
            SettingKeyConstants.PAY_USDT_CALLBACK_SECRET,
            SettingKeyConstants.PAY_GATEWAY_SECRET_KEY,
            SettingKeyConstants.SMTP_PASSWORD,
            SettingKeyConstants.CAPTCHA_TURNSTILE_SECRET_KEY,
            SettingKeyConstants.CAPTCHA_HMAC_SECRET);

    /** 密钥掩码前缀（仅展示用，页面上只出现掩码，永不出现明文） */
    public static final String SECRET_MASK_PREFIX = "••••";

    private final SystemSettingRepository settingRepository;
    private final SecretCrypto secretCrypto;
    private final Map<String, String> cache = new ConcurrentHashMap<>();

    public SystemSettingService(SystemSettingRepository settingRepository, SecretCrypto secretCrypto) {
        this.settingRepository = settingRepository;
        this.secretCrypto = secretCrypto;
    }

    /**
     * 判断某配置键是否为必须加密存储的密钥。
     *
     * @param key 配置键
     * @return 是否为密钥配置键
     */
    public static boolean isSecretKey(String key) {
        return SECRET_KEYS.contains(key);
    }

    /**
     * 将明文密钥转为展示用掩码：{@code •••• + 末 4 位}；空值返回空串，4 位及以下仅返回掩码。
     *
     * @param plaintext 明文密钥
     * @return 掩码提示
     */
    public static String maskSecretValue(String plaintext) {
        if (plaintext == null || plaintext.isEmpty()) {
            return SettingKeyConstants.EMPTY;
        }
        if (plaintext.length() <= 4) {
            return SECRET_MASK_PREFIX;
        }
        return SECRET_MASK_PREFIX + plaintext.substring(plaintext.length() - 4);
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
        defaults.put(SettingKeyConstants.WEB_STORE_NAME,
                new SettingDefault(SettingKeyConstants.DEFAULT_WEB_STORE_NAME, SettingKeyConstants.CATEGORY_STORE, SettingKeyConstants.DESC_WEB_STORE_NAME));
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
        defaults.put(SettingKeyConstants.BOT_CATEGORY_COLUMNS,
                new SettingDefault(SettingKeyConstants.DEFAULT_CATEGORY_COLUMNS_STR, SettingKeyConstants.CATEGORY_BOT, "Telegram 分类列表每行展示按钮列数（1 / 2 / 3）"));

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
        defaults.put(SettingKeyConstants.TEST_MODE_ENABLED,
                new SettingDefault(SettingKeyConstants.DEFAULT_TEST_MODE_ENABLED_STR, SettingKeyConstants.CATEGORY_PAYMENT,
                        "是否启用测试模式（挡板支付）：开启后机器人才展示测试支付入口，默认关闭"));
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

        defaults.put(SettingKeyConstants.SMTP_ENABLED,
                new SettingDefault(SettingKeyConstants.VALUE_FALSE, SettingKeyConstants.CATEGORY_SMTP, SettingKeyConstants.DESC_SMTP_ENABLED));
        defaults.put(SettingKeyConstants.SMTP_HOST,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_SMTP, SettingKeyConstants.DESC_SMTP_HOST));
        defaults.put(SettingKeyConstants.SMTP_PORT,
                new SettingDefault(SettingKeyConstants.DEFAULT_SMTP_PORT_STR, SettingKeyConstants.CATEGORY_SMTP, SettingKeyConstants.DESC_SMTP_PORT));
        defaults.put(SettingKeyConstants.SMTP_USERNAME,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_SMTP, SettingKeyConstants.DESC_SMTP_USERNAME));
        defaults.put(SettingKeyConstants.SMTP_PASSWORD,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_SMTP, SettingKeyConstants.DESC_SMTP_PASSWORD));
        defaults.put(SettingKeyConstants.SMTP_FROM,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_SMTP, SettingKeyConstants.DESC_SMTP_FROM));
        defaults.put(SettingKeyConstants.SMTP_SSL_ENABLED,
                new SettingDefault(SettingKeyConstants.VALUE_TRUE, SettingKeyConstants.CATEGORY_SMTP, SettingKeyConstants.DESC_SMTP_SSL_ENABLED));

        String randomCaptchaSecret = generateSecret();
        defaults.put(SettingKeyConstants.CAPTCHA_MODE,
                new SettingDefault(SettingKeyConstants.CAPTCHA_MODE_POW, SettingKeyConstants.CATEGORY_CAPTCHA, SettingKeyConstants.DESC_CAPTCHA_MODE));
        defaults.put(SettingKeyConstants.CAPTCHA_TURNSTILE_SITE_KEY,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_CAPTCHA, SettingKeyConstants.DESC_CAPTCHA_TURNSTILE_SITE_KEY));
        defaults.put(SettingKeyConstants.CAPTCHA_TURNSTILE_SECRET_KEY,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_CAPTCHA, SettingKeyConstants.DESC_CAPTCHA_TURNSTILE_SECRET_KEY));
        defaults.put(SettingKeyConstants.CAPTCHA_HMAC_SECRET,
                new SettingDefault(randomCaptchaSecret, SettingKeyConstants.CATEGORY_CAPTCHA, SettingKeyConstants.DESC_CAPTCHA_HMAC_SECRET));
        defaults.put(SettingKeyConstants.CAPTCHA_MIN_ELAPSED_MS,
                new SettingDefault(SettingKeyConstants.DEFAULT_CAPTCHA_MIN_ELAPSED_MS_STR, SettingKeyConstants.CATEGORY_CAPTCHA, SettingKeyConstants.DESC_CAPTCHA_MIN_ELAPSED_MS));

        // 售后与客服多渠道默认配置：默认开启渠道开关，管理员填入对应账号或上传二维码后即刻生效
        defaults.put(SettingKeyConstants.SUPPORT_QQ_ENABLED,
                new SettingDefault(SettingKeyConstants.VALUE_TRUE, SettingKeyConstants.CATEGORY_SUPPORT, SettingKeyConstants.DESC_SUPPORT_QQ_ENABLED));
        defaults.put(SettingKeyConstants.SUPPORT_QQ_ACCOUNT,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_SUPPORT, SettingKeyConstants.DESC_SUPPORT_QQ_ACCOUNT));
        defaults.put(SettingKeyConstants.SUPPORT_QQ_QRCODE,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_SUPPORT, SettingKeyConstants.DESC_SUPPORT_QQ_QRCODE));
        defaults.put(SettingKeyConstants.SUPPORT_WECHAT_ENABLED,
                new SettingDefault(SettingKeyConstants.VALUE_TRUE, SettingKeyConstants.CATEGORY_SUPPORT, SettingKeyConstants.DESC_SUPPORT_WECHAT_ENABLED));
        defaults.put(SettingKeyConstants.SUPPORT_WECHAT_ACCOUNT,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_SUPPORT, SettingKeyConstants.DESC_SUPPORT_WECHAT_ACCOUNT));
        defaults.put(SettingKeyConstants.SUPPORT_WECHAT_QRCODE,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_SUPPORT, SettingKeyConstants.DESC_SUPPORT_WECHAT_QRCODE));
        defaults.put(SettingKeyConstants.SUPPORT_TELEGRAM_ENABLED,
                new SettingDefault(SettingKeyConstants.VALUE_TRUE, SettingKeyConstants.CATEGORY_SUPPORT, SettingKeyConstants.DESC_SUPPORT_TELEGRAM_ENABLED));
        defaults.put(SettingKeyConstants.SUPPORT_TELEGRAM_ACCOUNT,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_SUPPORT, SettingKeyConstants.DESC_SUPPORT_TELEGRAM_ACCOUNT));
        defaults.put(SettingKeyConstants.SUPPORT_TELEGRAM_QRCODE,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_SUPPORT, SettingKeyConstants.DESC_SUPPORT_TELEGRAM_QRCODE));
        defaults.put(SettingKeyConstants.SUPPORT_WEB_NOTE,
                new SettingDefault(SettingKeyConstants.EMPTY, SettingKeyConstants.CATEGORY_SUPPORT, SettingKeyConstants.DESC_SUPPORT_WEB_NOTE));

        LocalDateTime now = LocalDateTime.now();
        for (Map.Entry<String, SettingDefault> entry : defaults.entrySet()) {
            if (!settingRepository.existsById(entry.getKey())) {
                SettingDefault def = entry.getValue();
                settingRepository.save(new SystemSetting(entry.getKey(), def.value(), def.category(), def.description(), now));
            }
        }
        migratePlaintextSecrets();
        reloadCache();
        // 启动自检（只记配置键名，绝不记密钥值）：Bot 未配齐时 Telegram 侧静默失败，
        // 必须在日志里可见，否则排障时只能看到“机器人不回复”。
        // 解密失败不阻断启动（Webhook 入口会以 503 明确拒绝并记错），只记一条错误日志。
        try {
            if (getSecret(SettingKeyConstants.BOT_TOKEN).isBlank()) {
                log.warn("启动自检：{} 未配置，Telegram Bot 无法对外发送消息", SettingKeyConstants.BOT_TOKEN);
            }
        } catch (IllegalStateException e) {
            log.error("启动自检：{} 解密失败（可能密钥已更换或数据损坏），请在后台重新填写该密钥",
                    SettingKeyConstants.BOT_TOKEN);
        }
        if (getRaw(SettingKeyConstants.BOT_WEBHOOK_URL).isBlank()) {
            log.warn("启动自检：{} 未配置，Telegram 推送无处可达", SettingKeyConstants.BOT_WEBHOOK_URL);
        }
    }

    /**
     * 启动迁移：将密钥配置键中仍为明文的存储值就地加密（幂等：已是 {@code v1:} 信封或空值时跳过）。
     * <p>升级前请先备份数据目录下的 {@code store.db}（含 WAL 文件）：若 {@code SECRET_ENCRYPTION_KEY}
     * 丢失，已加密的密钥将无法读取，只能在后台重新填写（密钥值本身不变，Telegram 注册与支付回调不受影响）；
     * 回滚到旧版代码后加密值同样不可读，需用升级前的备份恢复。</p>
     */
    @Transactional
    public void migratePlaintextSecrets() {
        LocalDateTime now = LocalDateTime.now();
        for (String key : SECRET_KEYS) {
            SystemSetting setting = settingRepository.findById(key).orElse(null);
            if (setting == null) {
                continue;
            }
            String stored = setting.getSettingValue();
            if (stored == null || stored.isEmpty() || SecretCrypto.isEncrypted(stored)) {
                continue;
            }
            setting.setSettingValue(secretCrypto.encrypt(stored));
            setting.setUpdatedAt(now);
            settingRepository.save(setting);
            // 仅记录配置键名，绝不记录密钥值
            log.info("已将配置项 {} 的明文密钥迁移为加密存储", key);
        }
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
     * <p>注意：对密钥配置键（见 {@link #SECRET_KEYS}），此处返回的是加密信封而非明文；
     * 需要明文的业务代码必须改用 {@link #getSecret(String)}。</p>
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
     * 解密读取密钥配置项的明文值。非密钥键与 {@link #getRaw(String)} 等价。
     * 仅供确需明文的服务端逻辑调用（Telegram API、Webhook 验签、支付回调验签），
     * 返回值禁止写入日志、禁止放入页面 Model、禁止返回给前端。
     *
     * @param key 配置键
     * @return 明文密钥（未配置时返回空串）
     */
    public String getSecret(String key) {
        String stored = getRaw(key);
        if (!isSecretKey(key)) {
            return stored;
        }
        return secretCrypto.decrypt(stored);
    }

    /**
     * 返回某密钥配置键的展示用掩码（{@code •••• + 末 4 位}），未配置时返回空串。
     *
     * @param key 密钥配置键
     * @return 掩码提示
     */
    public String maskedHint(String key) {
        return maskSecretValue(getSecret(key));
    }

    /**
     * 判断一次表单提交值是否为当前掩码提示（即管理员未改动该密钥，应保持原值）。
     *
     * @param key       密钥配置键
     * @param submitted 表单提交值
     * @return 提交值与当前掩码一致时为 true
     */
    public boolean isMaskedHint(String key, String submitted) {
        if (submitted == null || submitted.isEmpty()) {
            return false;
        }
        String hint = maskedHint(key);
        return !hint.isEmpty() && hint.equals(submitted);
    }

    /**
     * 重新生成一个密钥配置项的值（仅限 Webhook Secret 与 USDT 回调密钥），
     * 新值随机生成并加密入库。调用方需注意：更换 Webhook Secret 后须重新同步注册 Webhook，
     * 更换 USDT 回调密钥后须同步更新监听方配置。
     *
     * @param key 密钥配置键
     */
    @Transactional
    public void regenerateSecret(String key) {
        final String category;
        if (SettingKeyConstants.BOT_WEBHOOK_SECRET.equals(key)) {
            category = SettingKeyConstants.CATEGORY_BOT;
        } else if (SettingKeyConstants.PAY_USDT_CALLBACK_SECRET.equals(key)) {
            category = SettingKeyConstants.CATEGORY_PAYMENT;
        } else {
            throw new IllegalArgumentException("仅支持重新生成 Webhook Secret 与 USDT 回调密钥");
        }
        updateSettings(Map.of(key, generateSecret()), category);
        log.info("已重新生成配置项 {} 的密钥", key);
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
     * <p>密钥配置键只返回掩码提示（{@code •••• + 末 4 位}），永不返回明文或密文信封。</p>
     *
     * @return 配置键值映射
     */
    public Map<String, String> getAllAsMap() {
        if (cache.isEmpty()) {
            reloadCache();
        }
        Map<String, String> view = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : cache.entrySet()) {
            String key = entry.getKey();
            view.put(key, isSecretKey(key)
                    ? maskSecretValue(secretCrypto.decrypt(entry.getValue()))
                    : entry.getValue());
        }
        return view;
    }

    /**
     * 批量保存配置并同步刷新内存缓存。
     * <p>密钥配置键写入时加密存储；空值保持为空（表示未配置），已是 {@code v1:} 信封的值原样保存。</p>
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
            // Effectively final: computed in one expression so the orElseGet lambda below compiles.
            String storedVal = isSecretKey(key) && !val.isEmpty() && !SecretCrypto.isEncrypted(val)
                    ? secretCrypto.encrypt(val)
                    : val;
            SystemSetting setting = settingRepository.findById(key)
                    .orElseGet(() -> new SystemSetting(key, storedVal, category, SettingKeyConstants.EMPTY, now));
            setting.setSettingValue(storedVal);
            setting.setUpdatedAt(now);
            settingRepository.save(setting);
            cache.put(key, storedVal);
        }
    }

    /**
     * 判断测试模式（挡板支付）是否开启。
     * <p>环境变量 {@code TEST_MODE} 为最高优先级覆盖：设为 true / 1 / on 时强制开启，
     * 设为 false / 0 / off 时强制关闭；未设置时以后台开关 {@code test.mode.enabled} 为准，
     * 默认关闭。挡板支付的所有入口（机器人按钮、管理后台模拟）都必须先过本方法。</p>
     *
     * @return 测试模式是否开启
     */
    public boolean isTestModeEnabled() {
        String envOverride = System.getenv(SettingKeyConstants.ENV_TEST_MODE);
        if (envOverride != null && !envOverride.isBlank()) {
            String normalized = envOverride.trim();
            if (SettingKeyConstants.VALUE_TRUE.equalsIgnoreCase(normalized)
                    || SettingKeyConstants.VALUE_ONE.equals(normalized)
                    || SettingKeyConstants.VALUE_ON.equalsIgnoreCase(normalized)) {
                return true;
            }
            if (SettingKeyConstants.VALUE_FALSE.equalsIgnoreCase(normalized)
                    || "0".equals(normalized)
                    || "off".equalsIgnoreCase(normalized)) {
                return false;
            }
        }
        return getBoolean(SettingKeyConstants.TEST_MODE_ENABLED, false);
    }

    /**
     * 返回测试模式环境变量覆盖的原始值（管理后台展示用，未设置时返回空串）。
     *
     * @return TEST_MODE 环境变量原始值
     */
    public String getTestModeEnvOverride() {
        String envOverride = System.getenv(SettingKeyConstants.ENV_TEST_MODE);
        return envOverride == null ? SettingKeyConstants.EMPTY : envOverride.trim();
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
