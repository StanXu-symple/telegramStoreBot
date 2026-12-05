package com.tgstore.controller.admin;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.constant.TelegramApiConstants;
import com.tgstore.model.enums.SupportChannel;
import com.tgstore.service.AdminAccountService;
import com.tgstore.service.SupportContactService;
import com.tgstore.service.SystemSettingService;
import com.tgstore.service.WebMailService;
import com.tgstore.telegram.TelegramApiClient;
import com.tgstore.telegram.TelegramDtos.TelegramApiResponse;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 管理端商城展示、Bot Webhook、支付渠道、会员分销及管理员密码分 Tab 配置控制器。
 */
@Controller
@RequestMapping(ApiPathConstants.ADMIN_SETTINGS)
public class AdminSettingsController {

    /** 合法主 Tab 标识白名单 */
    private static final Set<String> VALID_TABS = Set.of(
            AdminViewConstants.SETTINGS_TAB_STORE,
            AdminViewConstants.SETTINGS_TAB_SUPPORT,
            AdminViewConstants.SETTINGS_TAB_BOT,
            AdminViewConstants.SETTINGS_TAB_PAYMENTS,
            AdminViewConstants.SETTINGS_TAB_MEMBERSHIP,
            AdminViewConstants.SETTINGS_TAB_SMTP,
            AdminViewConstants.SETTINGS_TAB_CAPTCHA,
            AdminViewConstants.SETTINGS_TAB_SECURITY
    );

    /** 合法支付子 Tab 标识白名单 */
    private static final Set<String> VALID_PAY_TABS = Set.of(
            AdminViewConstants.PAY_SUBTAB_GENERAL,
            AdminViewConstants.PAY_SUBTAB_USDT,
            AdminViewConstants.PAY_SUBTAB_GATEWAY,
            AdminViewConstants.PAY_SUBTAB_MANUAL
    );

    private final SystemSettingService settingService;
    private final SupportContactService supportContactService;
    private final TelegramApiClient telegramApiClient;
    private final AdminAccountService adminAccountService;
    private final WebMailService webMailService;

    public AdminSettingsController(SystemSettingService settingService,
                                   SupportContactService supportContactService,
                                   TelegramApiClient telegramApiClient,
                                   AdminAccountService adminAccountService,
                                   WebMailService webMailService) {
        this.settingService = settingService;
        this.supportContactService = supportContactService;
        this.telegramApiClient = telegramApiClient;
        this.adminAccountService = adminAccountService;
        this.webMailService = webMailService;
    }

    /**
     * 展示分 Tab 系统配置页面。若当前管理员首次登录尚未改密，页面会显示常驻警告横幅并自动聚焦至安全改密 Tab。
     * <p>拦截器重定向带上的 {@code ?changePasswordRequired} 参数会兜底显示一条错误提示，
     * 即使 FlashMap 因故丢失，管理员也能看到本次操作是被拦截而非成功。</p>
     */
    @GetMapping
    public String settingsPage(Authentication authentication, Model model,
                               @RequestParam(required = false) String tab,
                               @RequestParam(required = false) String payTab,
                               @RequestParam(required = false) String changePasswordRequired) {
        model.addAttribute(AdminViewConstants.ATTR_SETTINGS, settingService.getAllAsMap());
        boolean mustChangePassword = authentication != null
                && adminAccountService.isPasswordChangeRequired(authentication.getName());
        model.addAttribute(AdminViewConstants.ATTR_MUST_CHANGE_PASSWORD, mustChangePassword);
        if (changePasswordRequired != null) {
            model.addAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE,
                    MessageConstants.FLASH_PASSWORD_CHANGE_REQUIRED);
        }
        String activeTab = resolveActiveTab(tab, model, mustChangePassword, changePasswordRequired != null);
        String activePayTab = resolveActivePayTab(payTab, model);
        model.addAttribute(AdminViewConstants.ATTR_ACTIVE_TAB, activeTab);
        model.addAttribute(AdminViewConstants.ATTR_ACTIVE_PAY_TAB, activePayTab);
        return AdminViewConstants.VIEW_SETTINGS;
    }

    /**
     * 保存商城基础信息、Telegram 分类展示列数、欢迎语与客服文案配置（Tab 1：商城与展示）。
     */
    @PostMapping(ApiPathConstants.SETTINGS_STORE_SUB)
    public String saveStoreSettings(@RequestParam(required = false) String storeName,
                                    @RequestParam(required = false) String webStoreName,
                                    @RequestParam(required = false) String storeCurrency,
                                    @RequestParam(required = false) String orderExpireMinutes,
                                    @RequestParam(required = false) String categoryColumns,
                                    @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String announceChannel,
                                    @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String welcomeMessage,
                                    @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String helpMessage,
                                    @RequestParam(required = false) String supportContact,
                                    RedirectAttributes redirectAttributes) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put(SettingKeyConstants.STORE_NAME, keepIfBlank(SettingKeyConstants.STORE_NAME, storeName));
        if (webStoreName != null) {
            values.put(SettingKeyConstants.WEB_STORE_NAME, keepIfBlank(SettingKeyConstants.WEB_STORE_NAME, webStoreName));
        }
        values.put(SettingKeyConstants.STORE_CURRENCY, keepIfBlank(SettingKeyConstants.STORE_CURRENCY, storeCurrency));
        values.put(SettingKeyConstants.STORE_ORDER_EXPIRE_MINUTES,
                keepIfBlank(SettingKeyConstants.STORE_ORDER_EXPIRE_MINUTES, orderExpireMinutes));
        values.put(SettingKeyConstants.BOT_CATEGORY_COLUMNS, resolveCategoryColumnsSubmission(categoryColumns));
        values.put(SettingKeyConstants.BOT_ANNOUNCE_CHANNEL, announceChannel);
        values.put(SettingKeyConstants.BOT_WELCOME_MESSAGE, welcomeMessage);
        values.put(SettingKeyConstants.BOT_HELP_MESSAGE, helpMessage);
        if (supportContact != null) {
            values.put(SettingKeyConstants.BOT_SUPPORT_CONTACT, supportContact);
        }

        settingService.updateSettings(values, SettingKeyConstants.CATEGORY_STORE);
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                MessageConstants.FLASH_STORE_SETTINGS_SAVED);
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_TAB,
                AdminViewConstants.SETTINGS_TAB_STORE);
        return ApiPathConstants.REDIRECT_SETTINGS;
    }

    /**
     * 保存多渠道售后与客服联系方式配置（QQ / 微信 / Telegram 各自支持账号与二维码同时生效；机器人端仅暴露 Telegram）。
     */
    @PostMapping(ApiPathConstants.SETTINGS_SUPPORT_SUB)
    public String saveSupportSettings(
            @RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean qqEnabled,
            @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String qqAccount,
            @RequestParam(required = false) MultipartFile qqQrFile,
            @RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean clearQqQr,
            @RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean wechatEnabled,
            @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String wechatAccount,
            @RequestParam(required = false) MultipartFile wechatQrFile,
            @RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean clearWechatQr,
            @RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean telegramEnabled,
            @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String telegramAccount,
            @RequestParam(required = false) MultipartFile telegramQrFile,
            @RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean clearTelegramQr,
            @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String supportWebNote,
            RedirectAttributes redirectAttributes) {
        Map<SupportChannel, SupportContactService.ChannelSubmission> submissions = new EnumMap<>(SupportChannel.class);
        submissions.put(SupportChannel.QQ,
                new SupportContactService.ChannelSubmission(qqEnabled, qqAccount, qqQrFile, clearQqQr));
        submissions.put(SupportChannel.WECHAT,
                new SupportContactService.ChannelSubmission(wechatEnabled, wechatAccount, wechatQrFile, clearWechatQr));
        submissions.put(SupportChannel.TELEGRAM,
                new SupportContactService.ChannelSubmission(telegramEnabled, telegramAccount, telegramQrFile, clearTelegramQr));

        try {
            supportContactService.saveSupportSettings(submissions, supportWebNote);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                    MessageConstants.FLASH_SUPPORT_SETTINGS_SAVED);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, ex.getMessage());
        }
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_TAB,
                AdminViewConstants.SETTINGS_TAB_SUPPORT);
        return ApiPathConstants.REDIRECT_SETTINGS;
    }

    /**
     * 预览管理后台当前已上传的客服二维码图片。
     *
     * @param channel 渠道编码（qq / wechat / telegram）
     * @return 二维码图片二进制流或 404
     */
    @GetMapping(ApiPathConstants.SETTINGS_SUPPORT_QRCODE_SUB)
    public ResponseEntity<byte[]> previewSupportQrCode(@PathVariable String channel) {
        return supportContactService.loadQrCodeForAdmin(channel)
                .map(qr -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(qr.contentType()))
                        .body(qr.bytes()))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * 保存 Bot Token、Webhook、限流与代理配置（Tab 2：Bot 与 Webhook）。
     * <p>同时向后兼容旧版合并表单提交：仅当请求中携带了商城/文案参数时才一并更新，未传则保留数据库原值。</p>
     */
    @PostMapping(ApiPathConstants.SETTINGS_BOT_SUB)
    public String saveBotSettings(@RequestParam(required = false) String storeName,
                                  @RequestParam(required = false) String storeCurrency,
                                  @RequestParam(required = false) String orderExpireMinutes,
                                  @RequestParam(required = false) String categoryColumns,
                                  @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String botToken,
                                  @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String botUsername,
                                  @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String webhookUrl,
                                  @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String webhookSecret,
                                  @RequestParam(required = false) String welcomeMessage,
                                  @RequestParam(required = false) String helpMessage,
                                  @RequestParam(required = false) String supportContact,
                                  @RequestParam(defaultValue = SettingKeyConstants.DEFAULT_RATE_LIMIT_PER_SECOND_STR) String rateLimitPerSecond,
                                  @RequestParam(required = false) String announceChannel,
                                  @RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean proxyEnabled,
                                  @RequestParam(defaultValue = SettingKeyConstants.DEFAULT_PROXY_HOST) String proxyHost,
                                  @RequestParam(defaultValue = SettingKeyConstants.DEFAULT_PROXY_PORT_STR) String proxyPort,
                                  RedirectAttributes redirectAttributes) {
        // 密钥字段：提交为空或与当前掩码一致表示保持原值；仅真正的新值才覆盖。
        // Fail-closed：生效后的 Webhook Secret 不得为空（未配置时 Telegram 推送将被全部拒绝）。
        String effectiveWebhookSecret = resolveSecretSubmission(SettingKeyConstants.BOT_WEBHOOK_SECRET, webhookSecret);
        if (effectiveWebhookSecret.isBlank()) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE,
                    MessageConstants.FLASH_WEBHOOK_SECRET_REQUIRED);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_TAB,
                    AdminViewConstants.SETTINGS_TAB_BOT);
            return ApiPathConstants.REDIRECT_SETTINGS;
        }
        Map<String, String> values = new LinkedHashMap<>();
        // 兼容旧版全量表单提交：未携带的参数（null）不覆盖，携带空白的必填项保持数据库原值
        if (storeName != null) {
            values.put(SettingKeyConstants.STORE_NAME, keepIfBlank(SettingKeyConstants.STORE_NAME, storeName));
        }
        if (storeCurrency != null) {
            values.put(SettingKeyConstants.STORE_CURRENCY, keepIfBlank(SettingKeyConstants.STORE_CURRENCY, storeCurrency));
        }
        if (orderExpireMinutes != null) {
            values.put(SettingKeyConstants.STORE_ORDER_EXPIRE_MINUTES,
                    keepIfBlank(SettingKeyConstants.STORE_ORDER_EXPIRE_MINUTES, orderExpireMinutes));
        }
        if (categoryColumns != null) {
            values.put(SettingKeyConstants.BOT_CATEGORY_COLUMNS, resolveCategoryColumnsSubmission(categoryColumns));
        }
        if (welcomeMessage != null) {
            values.put(SettingKeyConstants.BOT_WELCOME_MESSAGE, welcomeMessage);
        }
        if (helpMessage != null) {
            values.put(SettingKeyConstants.BOT_HELP_MESSAGE, helpMessage);
        }
        if (supportContact != null) {
            values.put(SettingKeyConstants.BOT_SUPPORT_CONTACT, supportContact);
        }
        if (announceChannel != null) {
            values.put(SettingKeyConstants.BOT_ANNOUNCE_CHANNEL, announceChannel);
        }
        values.put(SettingKeyConstants.BOT_TOKEN, resolveSecretSubmission(SettingKeyConstants.BOT_TOKEN, botToken));
        values.put(SettingKeyConstants.BOT_USERNAME, keepIfBlank(SettingKeyConstants.BOT_USERNAME, botUsername));
        values.put(SettingKeyConstants.BOT_WEBHOOK_URL, keepIfBlank(SettingKeyConstants.BOT_WEBHOOK_URL, webhookUrl));
        values.put(SettingKeyConstants.BOT_WEBHOOK_SECRET, effectiveWebhookSecret);
        values.put(SettingKeyConstants.BOT_RATE_LIMIT_PER_SECOND,
                keepIfBlank(SettingKeyConstants.BOT_RATE_LIMIT_PER_SECOND, rateLimitPerSecond));
        values.put(SettingKeyConstants.BOT_PROXY_ENABLED, String.valueOf(proxyEnabled));
        values.put(SettingKeyConstants.BOT_PROXY_HOST, proxyHost);
        values.put(SettingKeyConstants.BOT_PROXY_PORT, proxyPort);

        settingService.updateSettings(values, SettingKeyConstants.CATEGORY_BOT);
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_BOT_SETTINGS_SAVED);
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_TAB,
                AdminViewConstants.SETTINGS_TAB_BOT);
        return ApiPathConstants.REDIRECT_SETTINGS;
    }

    /**
     * 调用 Telegram API 同步注册 Webhook 并自动回填机器人用户名。
     */
    @PostMapping(ApiPathConstants.SETTINGS_WEBHOOK_SYNC_SUB)
    public String syncWebhook(RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_TAB,
                AdminViewConstants.SETTINGS_TAB_BOT);
        String webhookUrl = settingService.getRaw(SettingKeyConstants.BOT_WEBHOOK_URL);
        String secret = settingService.getSecret(SettingKeyConstants.BOT_WEBHOOK_SECRET);
        if (webhookUrl.isBlank()) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, MessageConstants.FLASH_WEBHOOK_URL_REQUIRED);
            return ApiPathConstants.REDIRECT_SETTINGS;
        }
        if (secret.isBlank()) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE,
                    MessageConstants.FLASH_WEBHOOK_SYNC_SECRET_REQUIRED);
            return ApiPathConstants.REDIRECT_SETTINGS;
        }
        TelegramApiResponse me = telegramApiClient.getMe();
        if (me.ok() && me.result() != null && me.result().get(TelegramApiConstants.FIELD_USERNAME) != null
                && !me.result().get(TelegramApiConstants.FIELD_USERNAME).isNull()) {
            settingService.updateSettings(
                    Map.of(SettingKeyConstants.BOT_USERNAME,
                            me.result().get(TelegramApiConstants.FIELD_USERNAME).asText()),
                    SettingKeyConstants.CATEGORY_BOT);
        }
        TelegramApiResponse res = telegramApiClient.setWebhook(webhookUrl, secret);
        if (res.ok()) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                    MessageConstants.FLASH_WEBHOOK_SYNC_SUCCESS + webhookUrl);
        } else {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE,
                    MessageConstants.FLASH_WEBHOOK_SYNC_FAILED + res.description());
        }
        return ApiPathConstants.REDIRECT_SETTINGS;
    }

    /**
     * 解绑当前 Telegram Webhook。
     */
    @PostMapping(ApiPathConstants.SETTINGS_WEBHOOK_DELETE_SUB)
    public String deleteWebhook(RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_TAB,
                AdminViewConstants.SETTINGS_TAB_BOT);
        TelegramApiResponse res = telegramApiClient.deleteWebhook(false);
        if (res.ok()) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_WEBHOOK_DELETE_SUCCESS);
        } else {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE,
                    MessageConstants.FLASH_WEBHOOK_DELETE_FAILED + res.description());
        }
        return ApiPathConstants.REDIRECT_SETTINGS;
    }

    /**
     * 实时查询 Telegram 侧 Webhook 绑定与待处理消息信息。
     */
    @PostMapping(ApiPathConstants.SETTINGS_WEBHOOK_INFO_SUB)
    public String inspectWebhook(RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_TAB,
                AdminViewConstants.SETTINGS_TAB_BOT);
        TelegramApiResponse res = telegramApiClient.getWebhookInfo();
        if (res.ok()) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_WEBHOOK_INFO, res.result());
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_WEBHOOK_INFO_SUCCESS);
        } else {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE,
                    MessageConstants.FLASH_WEBHOOK_INFO_FAILED + res.description());
        }
        return ApiPathConstants.REDIRECT_SETTINGS;
    }

    /**
     * 保存余额、USDT、第三方网关与人工转账等支付通道配置（Tab 3：支付渠道）。
     */
    @PostMapping(ApiPathConstants.SETTINGS_PAYMENTS_SUB)
    public String savePaymentSettings(@RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean balanceEnabled,
                                      @RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean usdtEnabled,
                                      @RequestParam(defaultValue = SettingKeyConstants.DEFAULT_USDT_NETWORK) String usdtNetwork,
                                      @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String usdtAddress,
                                      @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String usdtAddressBep20,
                                      @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String usdtAddressTon,
                                      @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String usdtAddressPolygon,
                                      @RequestParam(defaultValue = SettingKeyConstants.DEFAULT_USDT_EXPIRE_MINUTES_STR) String usdtExpireMinutes,
                                      @RequestParam(defaultValue = SettingKeyConstants.DEFAULT_USDT_EXACT_SUFFIX_STR) String usdtExactSuffix,
                                      @RequestParam(defaultValue = SettingKeyConstants.DEFAULT_RECHARGE_MIN_AMOUNT_STR) String rechargeMinAmount,
                                      @RequestParam(defaultValue = SettingKeyConstants.DEFAULT_RECHARGE_MAX_AMOUNT_STR) String rechargeMaxAmount,
                                      @RequestParam(defaultValue = SettingKeyConstants.DEFAULT_USDT_RATE_STR) String usdtRate,
                                      @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String usdtCallbackSecret,
                                      @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String usdtNote,
                                      @RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean gatewayEnabled,
                                      @RequestParam(defaultValue = SettingKeyConstants.DEFAULT_GATEWAY_NAME) String gatewayName,
                                      @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String gatewayApiUrl,
                                      @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String gatewayMerchantId,
                                      @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String gatewaySecretKey,
                                      @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String gatewayNotifyUrl,
                                      @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String gatewayReturnUrl,
                                      @RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean manualEnabled,
                                      @RequestParam(defaultValue = SettingKeyConstants.DEFAULT_MANUAL_TITLE) String manualTitle,
                                      @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String manualInstructions,
                                      @RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean testModeEnabled,
                                      @RequestParam(required = false) String activePayTab,
                                      RedirectAttributes redirectAttributes) {
        // 密钥字段：提交为空或与当前掩码一致表示保持原值；仅真正的新值才覆盖。
        Map<String, String> values = new LinkedHashMap<>();
        values.put(SettingKeyConstants.PAY_BALANCE_ENABLED, String.valueOf(balanceEnabled));
        values.put(SettingKeyConstants.PAY_USDT_ENABLED, String.valueOf(usdtEnabled));
        values.put(SettingKeyConstants.PAY_USDT_NETWORK, usdtNetwork);
        values.put(SettingKeyConstants.PAY_USDT_ADDRESS, usdtAddress);
        values.put(SettingKeyConstants.PAY_USDT_ADDRESS_BEP20, usdtAddressBep20);
        values.put(SettingKeyConstants.PAY_USDT_ADDRESS_TON, usdtAddressTon);
        values.put(SettingKeyConstants.PAY_USDT_ADDRESS_POLYGON, usdtAddressPolygon);
        values.put(SettingKeyConstants.PAY_USDT_EXPIRE_MINUTES,
                keepIfBlank(SettingKeyConstants.PAY_USDT_EXPIRE_MINUTES, usdtExpireMinutes));
        values.put(SettingKeyConstants.PAY_USDT_EXACT_SUFFIX,
                keepIfBlank(SettingKeyConstants.PAY_USDT_EXACT_SUFFIX, usdtExactSuffix));
        values.put(SettingKeyConstants.RECHARGE_MIN_AMOUNT,
                keepIfBlank(SettingKeyConstants.RECHARGE_MIN_AMOUNT, rechargeMinAmount));
        values.put(SettingKeyConstants.RECHARGE_MAX_AMOUNT,
                keepIfBlank(SettingKeyConstants.RECHARGE_MAX_AMOUNT, rechargeMaxAmount));
        values.put(SettingKeyConstants.PAY_USDT_RATE, keepIfBlank(SettingKeyConstants.PAY_USDT_RATE, usdtRate));
        values.put(SettingKeyConstants.PAY_USDT_CALLBACK_SECRET,
                resolveSecretSubmission(SettingKeyConstants.PAY_USDT_CALLBACK_SECRET, usdtCallbackSecret));
        values.put(SettingKeyConstants.PAY_USDT_NOTE, usdtNote);
        values.put(SettingKeyConstants.PAY_GATEWAY_ENABLED, String.valueOf(gatewayEnabled));
        values.put(SettingKeyConstants.PAY_GATEWAY_NAME, gatewayName);
        values.put(SettingKeyConstants.PAY_GATEWAY_API_URL, gatewayApiUrl);
        values.put(SettingKeyConstants.PAY_GATEWAY_MERCHANT_ID, gatewayMerchantId);
        values.put(SettingKeyConstants.PAY_GATEWAY_SECRET_KEY,
                resolveSecretSubmission(SettingKeyConstants.PAY_GATEWAY_SECRET_KEY, gatewaySecretKey));
        values.put(SettingKeyConstants.PAY_GATEWAY_NOTIFY_URL, gatewayNotifyUrl);
        values.put(SettingKeyConstants.PAY_GATEWAY_RETURN_URL, gatewayReturnUrl);
        values.put(SettingKeyConstants.PAY_MANUAL_ENABLED, String.valueOf(manualEnabled));
        values.put(SettingKeyConstants.PAY_MANUAL_TITLE, manualTitle);
        values.put(SettingKeyConstants.PAY_MANUAL_INSTRUCTIONS, manualInstructions);
        values.put(SettingKeyConstants.TEST_MODE_ENABLED, String.valueOf(testModeEnabled));

        settingService.updateSettings(values, SettingKeyConstants.CATEGORY_PAYMENT);
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_PAYMENT_SETTINGS_SAVED);
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_TAB,
                AdminViewConstants.SETTINGS_TAB_PAYMENTS);
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_PAY_TAB, normalizePayTab(activePayTab));
        return ApiPathConstants.REDIRECT_SETTINGS;
    }

    /**
     * 保存会员等级门槛、邀请返利与分销商 API 配置（Tab 4：会员与分销）。
     * 等级门槛与返利比例的默认值为保守估计，Jk 侧真实数值未验证，待手机核对后在此调整。
     */
    @PostMapping(ApiPathConstants.SETTINGS_MEMBERSHIP_SUB)
    public String saveMembershipSettings(
            @RequestParam(defaultValue = SettingKeyConstants.DEFAULT_LEVEL_SILVER_MIN_SPEND_STR) String silverMinSpend,
            @RequestParam(defaultValue = SettingKeyConstants.DEFAULT_LEVEL_GOLD_MIN_SPEND_STR) String goldMinSpend,
            @RequestParam(defaultValue = SettingKeyConstants.DEFAULT_LEVEL_VIP_MIN_SPEND_STR) String vipMinSpend,
            @RequestParam(defaultValue = SettingKeyConstants.DEFAULT_INVITE_COMMISSION_RATE_STR) String inviteCommissionRate,
            @RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean inviteCommissionAutoCredit,
            @RequestParam(defaultValue = SettingKeyConstants.DEFAULT_INVITE_WITHDRAW_NOTE) String inviteWithdrawNote,
            @RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean resellerEnabled,
            @RequestParam(defaultValue = SettingKeyConstants.DEFAULT_RESELLER_DOCS_URL) String resellerDocsUrl,
            RedirectAttributes redirectAttributes) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put(SettingKeyConstants.LEVEL_SILVER_MIN_SPEND,
                keepIfBlank(SettingKeyConstants.LEVEL_SILVER_MIN_SPEND, silverMinSpend));
        values.put(SettingKeyConstants.LEVEL_GOLD_MIN_SPEND,
                keepIfBlank(SettingKeyConstants.LEVEL_GOLD_MIN_SPEND, goldMinSpend));
        values.put(SettingKeyConstants.LEVEL_VIP_MIN_SPEND,
                keepIfBlank(SettingKeyConstants.LEVEL_VIP_MIN_SPEND, vipMinSpend));
        values.put(SettingKeyConstants.INVITE_COMMISSION_RATE,
                keepIfBlank(SettingKeyConstants.INVITE_COMMISSION_RATE, inviteCommissionRate));
        values.put(SettingKeyConstants.INVITE_COMMISSION_AUTO_CREDIT, String.valueOf(inviteCommissionAutoCredit));
        values.put(SettingKeyConstants.INVITE_WITHDRAW_NOTE, inviteWithdrawNote);
        values.put(SettingKeyConstants.RESELLER_ENABLED, String.valueOf(resellerEnabled));
        values.put(SettingKeyConstants.RESELLER_DOCS_URL, resellerDocsUrl);

        settingService.updateSettings(values, SettingKeyConstants.CATEGORY_MEMBERSHIP);
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                MessageConstants.FLASH_MEMBERSHIP_SETTINGS_SAVED);
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_TAB,
                AdminViewConstants.SETTINGS_TAB_MEMBERSHIP);
        return ApiPathConstants.REDIRECT_SETTINGS;
    }

    /**
     * 重新生成 Webhook Secret 或 USDT 回调密钥（随机新值，加密入库）。
     * 仅接受白名单内的两个密钥配置键。
     */
    @PostMapping(ApiPathConstants.SETTINGS_SECRET_REGENERATE_SUB)
    public String regenerateSecret(@RequestParam String key, RedirectAttributes redirectAttributes) {
        try {
            settingService.regenerateSecret(key);
            if (SettingKeyConstants.BOT_WEBHOOK_SECRET.equals(key)) {
                redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                        MessageConstants.FLASH_WEBHOOK_SECRET_REGENERATED);
                redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_TAB,
                        AdminViewConstants.SETTINGS_TAB_BOT);
            } else {
                redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                        MessageConstants.FLASH_USDT_SECRET_REGENERATED);
                redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_TAB,
                        AdminViewConstants.SETTINGS_TAB_PAYMENTS);
                redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_PAY_TAB,
                        AdminViewConstants.PAY_SUBTAB_USDT);
            }
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_SETTINGS;
    }

    /**
     * 修改当前登录管理员密码（Tab 5：账号安全）。
     * <p>成功后跳到仪表盘（而非留在设置页）：仪表盘同样受拦截器保护，能打开即证明
     * 强制改密标记已清除；同时改密后立即以新事务重读一次标记，持久化失败时当场
     * 报错，绝不让“以为改好了、其实标记还在”的静默状态出现。</p>
     */
    @PostMapping(ApiPathConstants.SETTINGS_PASSWORD_SUB)
    public String changePassword(Authentication authentication,
                                 @RequestParam String oldPassword,
                                 @RequestParam String newPassword,
                                 RedirectAttributes redirectAttributes) {
        try {
            adminAccountService.changePassword(authentication.getName(), oldPassword, newPassword);
            if (adminAccountService.isPasswordChangeRequired(authentication.getName())) {
                throw new IllegalStateException("密码已更新但强制改密标记未能清除，请重新登录后重试");
            }
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_PASSWORD_UPDATED);
            return ApiPathConstants.REDIRECT_ADMIN;
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_TAB,
                    AdminViewConstants.SETTINGS_TAB_SECURITY);
        }
        return ApiPathConstants.REDIRECT_SETTINGS;
    }

    /**
     * 保存 Web 前台商城可选 SMTP 邮件验证码配置（授权码经 AES-256-GCM 加密存储）。
     */
    @PostMapping(ApiPathConstants.SETTINGS_SMTP_SUB)
    public String saveSmtpSettings(@RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean smtpEnabled,
                                   @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String smtpHost,
                                   @RequestParam(required = false) String smtpPort,
                                   @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String smtpUsername,
                                   @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String smtpPassword,
                                   @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String smtpFrom,
                                   @RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean smtpSslEnabled,
                                   RedirectAttributes redirectAttributes) {
        String effectivePass = resolveSecretSubmission(SettingKeyConstants.SMTP_PASSWORD, smtpPassword);
        if (smtpEnabled && (smtpHost.trim().isEmpty() || smtpUsername.trim().isEmpty() || effectivePass.isBlank())) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE,
                    MessageConstants.ERR_SMTP_CONFIG_INCOMPLETE);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_TAB,
                    AdminViewConstants.SETTINGS_TAB_SMTP);
            return ApiPathConstants.REDIRECT_SETTINGS;
        }
        Map<String, String> values = new LinkedHashMap<>();
        values.put(SettingKeyConstants.SMTP_ENABLED, String.valueOf(smtpEnabled));
        values.put(SettingKeyConstants.SMTP_HOST, smtpHost.trim());
        values.put(SettingKeyConstants.SMTP_PORT, keepIfBlank(SettingKeyConstants.SMTP_PORT, smtpPort));
        values.put(SettingKeyConstants.SMTP_USERNAME, smtpUsername.trim());
        values.put(SettingKeyConstants.SMTP_PASSWORD, effectivePass);
        values.put(SettingKeyConstants.SMTP_FROM, smtpFrom.trim());
        values.put(SettingKeyConstants.SMTP_SSL_ENABLED, String.valueOf(smtpSslEnabled));

        settingService.updateSettings(values, SettingKeyConstants.CATEGORY_SMTP);
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                MessageConstants.FLASH_SMTP_SETTINGS_SAVED);
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_TAB,
                AdminViewConstants.SETTINGS_TAB_SMTP);
        return ApiPathConstants.REDIRECT_SETTINGS;
    }

    /**
     * 发送一封 SMTP 连通性测试邮件。
     */
    @PostMapping(ApiPathConstants.SETTINGS_SMTP_TEST_SUB)
    public String testSmtpMail(@RequestParam String testEmail, RedirectAttributes redirectAttributes) {
        try {
            webMailService.sendTestMail(testEmail);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                    String.format(MessageConstants.FLASH_SMTP_TEST_SENT_FMT, testEmail.trim()));
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, ex.getMessage());
        }
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_TAB,
                AdminViewConstants.SETTINGS_TAB_SMTP);
        return ApiPathConstants.REDIRECT_SETTINGS;
    }

    /**
     * 保存 Web 前台商城双模人机验证防刷配置（Turnstile 云端无感验证 / 内置自托管流金 PoW 兜底）。
     */
    @PostMapping(ApiPathConstants.SETTINGS_CAPTCHA_SUB)
    public String saveCaptchaSettings(@RequestParam(defaultValue = SettingKeyConstants.CAPTCHA_MODE_POW) String captchaMode,
                                      @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String turnstileSiteKey,
                                      @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String turnstileSecretKey,
                                      RedirectAttributes redirectAttributes) {
        String normalizedMode = SettingKeyConstants.CAPTCHA_MODE_TURNSTILE.equalsIgnoreCase(captchaMode.trim())
                ? SettingKeyConstants.CAPTCHA_MODE_TURNSTILE
                : SettingKeyConstants.CAPTCHA_MODE_POW;
        String cleanSiteKey = turnstileSiteKey.trim();
        String effectiveSecretKey = resolveSecretSubmission(
                SettingKeyConstants.CAPTCHA_TURNSTILE_SECRET_KEY, turnstileSecretKey);

        if (SettingKeyConstants.CAPTCHA_MODE_TURNSTILE.equals(normalizedMode)
                && (cleanSiteKey.isEmpty() || effectiveSecretKey.isBlank())) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE,
                    MessageConstants.ERR_TURNSTILE_CONFIG_INCOMPLETE);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_TAB,
                    AdminViewConstants.SETTINGS_TAB_CAPTCHA);
            return ApiPathConstants.REDIRECT_SETTINGS;
        }

        Map<String, String> values = new LinkedHashMap<>();
        values.put(SettingKeyConstants.CAPTCHA_MODE, normalizedMode);
        values.put(SettingKeyConstants.CAPTCHA_TURNSTILE_SITE_KEY, cleanSiteKey);
        values.put(SettingKeyConstants.CAPTCHA_TURNSTILE_SECRET_KEY, effectiveSecretKey);

        settingService.updateSettings(values, SettingKeyConstants.CATEGORY_CAPTCHA);
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                MessageConstants.FLASH_CAPTCHA_SETTINGS_SAVED);
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_TAB,
                AdminViewConstants.SETTINGS_TAB_CAPTCHA);
        return ApiPathConstants.REDIRECT_SETTINGS;
    }

    /**
     * 解析并校验分类每行展示列数提交值：空白保留原值，非法/越界数值安全收敛至 1~3 列。
     */
    private String resolveCategoryColumnsSubmission(String submitted) {
        if (submitted == null || submitted.isBlank()) {
            return settingService.get(
                    SettingKeyConstants.BOT_CATEGORY_COLUMNS,
                    SettingKeyConstants.DEFAULT_CATEGORY_COLUMNS_STR);
        }
        try {
            int parsed = Integer.parseInt(submitted.trim());
            int clamped = Math.max(SettingKeyConstants.MIN_CATEGORY_COLUMNS,
                    Math.min(SettingKeyConstants.MAX_CATEGORY_COLUMNS, parsed));
            return String.valueOf(clamped);
        } catch (NumberFormatException e) {
            return settingService.get(
                    SettingKeyConstants.BOT_CATEGORY_COLUMNS,
                    SettingKeyConstants.DEFAULT_CATEGORY_COLUMNS_STR);
        }
    }

    /**
     * 决定设置页首次渲染时应激活的主 Tab（强制改密拦截 > URL 参数 > Flash 回显 > Webhook 查询 > 强制改密状态 > 默认商城 Tab）。
     */
    private String resolveActiveTab(String queryTab,
                                    Model model,
                                    boolean mustChangePassword,
                                    boolean redirectedForPassword) {
        if (redirectedForPassword) {
            return AdminViewConstants.SETTINGS_TAB_SECURITY;
        }
        String normalizedQuery = normalizeMainTab(queryTab);
        if (normalizedQuery != null) {
            return normalizedQuery;
        }
        Object flashTab = model.getAttribute(AdminViewConstants.ATTR_ACTIVE_TAB);
        if (flashTab instanceof String s) {
            String normalizedFlash = normalizeMainTab(s);
            if (normalizedFlash != null) {
                return normalizedFlash;
            }
        }
        if (model.containsAttribute(AdminViewConstants.ATTR_WEBHOOK_INFO)) {
            return AdminViewConstants.SETTINGS_TAB_BOT;
        }
        if (mustChangePassword) {
            return AdminViewConstants.SETTINGS_TAB_SECURITY;
        }
        return AdminViewConstants.SETTINGS_TAB_STORE;
    }

    /**
     * 决定支付渠道 Tab 内当前激活的子 Tab。
     */
    private String resolveActivePayTab(String queryPayTab, Model model) {
        if (queryPayTab != null && !queryPayTab.isBlank()) {
            return normalizePayTab(queryPayTab);
        }
        Object flashPayTab = model.getAttribute(AdminViewConstants.ATTR_ACTIVE_PAY_TAB);
        if (flashPayTab instanceof String s && !s.isBlank()) {
            return normalizePayTab(s);
        }
        return AdminViewConstants.PAY_SUBTAB_GENERAL;
    }

    /**
     * 校验主 Tab 名称合法性，非法时返回 null。
     */
    private String normalizeMainTab(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String candidate = raw.trim().toLowerCase(Locale.ROOT);
        return VALID_TABS.contains(candidate) ? candidate : null;
    }

    /**
     * 校验支付子 Tab 名称合法性，非法或为空时回退至默认子 Tab。
     */
    private String normalizePayTab(String raw) {
        if (raw == null || raw.isBlank()) {
            return AdminViewConstants.PAY_SUBTAB_GENERAL;
        }
        String candidate = raw.trim().toLowerCase(Locale.ROOT);
        return VALID_PAY_TABS.contains(candidate) ? candidate : AdminViewConstants.PAY_SUBTAB_GENERAL;
    }

    /**
     * 解析密钥字段的表单提交值：提交为空或与当前掩码提示一致时保持数据库原值，
     * 仅当管理员填写了真正的新值时才返回该新值（由调用方加密入库）。
     *
     * @param key       密钥配置键
     * @param submitted 表单提交值
     * @return 生效的明文密钥（未配置时返回空串）
     */
    private String resolveSecretSubmission(String key, String submitted) {
        if (submitted == null || submitted.isBlank() || settingService.isMaskedHint(key, submitted.trim())) {
            return settingService.getSecret(key);
        }
        return submitted.trim();
    }

    /**
     * 解析必填/数值类非密钥字段的表单提交值：提交为空时保持数据库原值。
     * <p>表单始终全量提交；陈旧渲染、浏览器自动填充失败或局部提交都可能带空字段，
     * 空值原样入库会悄悄清空已存配置（例如 Webhook 地址），且页面上无任何提示。
     * 只有空串不是合法值的字段才用本方法；地址、文案类“留空即未配置”的字段不在此列。</p>
     *
     * @param key       配置键
     * @param submitted 表单提交值
     * @return 提交值（非空）或数据库原值（提交为空时）
     */
    private String keepIfBlank(String key, String submitted) {
        if (submitted == null || submitted.isBlank()) {
            return settingService.getRaw(key);
        }
        return submitted.trim();
    }
}
