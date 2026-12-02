package com.tgstore;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.DataDirConstants;
import com.tgstore.constant.SecurityConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.constant.TelegramApiConstants;
import com.tgstore.model.entity.SystemSetting;
import com.tgstore.repository.SystemSettingRepository;
import com.tgstore.service.SecretCrypto;
import com.tgstore.service.SystemSettingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 密钥加密存储集成测试：旧版明文迁移、后台页面掩码、空 Webhook Secret 保存拒绝、
 * 未配置 Secret 时 Webhook 全部拒绝（fail-closed）、密钥重新生成。
 * 每个测试用例自行准备所需密钥状态，互不依赖执行顺序。
 */
@SpringBootTest
@AutoConfigureMockMvc
class SecretStorageIntegrationTest {

    private static Path tempDataDir;

    /** 仅供测试使用的随机加密密钥（每次运行重新生成，不提交任何真实密钥）。 */
    private static final String TEST_SECRET_ENCRYPTION_KEY = Base64.getEncoder()
            .encodeToString(new SecureRandom().generateSeed(32));

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws Exception {
        tempDataDir = Files.createTempDirectory("tg-store-secret-test-");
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
    private SystemSettingRepository settingRepository;

    @Test
    void legacyPlaintextSecretIsMigratedOnStartup() {
        // 模拟升级前的数据库行：直接写入明文（绕过加密写入路径）
        SystemSetting legacy = settingRepository.findById(SettingKeyConstants.PAY_GATEWAY_SECRET_KEY).orElseThrow();
        legacy.setSettingValue("legacy-gateway-key-plain");
        legacy.setUpdatedAt(LocalDateTime.now());
        settingRepository.save(legacy);
        settingService.reloadCache();

        // 再次执行启动初始化：应将明文就地加密
        settingService.initializeDefaults();

        String stored = settingService.getRaw(SettingKeyConstants.PAY_GATEWAY_SECRET_KEY);
        assertThat(stored).startsWith(SecretCrypto.ENVELOPE_PREFIX);
        assertThat(stored).doesNotContain("legacy-gateway-key-plain");
        assertThat(settingService.getSecret(SettingKeyConstants.PAY_GATEWAY_SECRET_KEY))
                .isEqualTo("legacy-gateway-key-plain");

        // 幂等：再次运行迁移不得改变已加密的值
        settingService.initializeDefaults();
        assertThat(settingService.getRaw(SettingKeyConstants.PAY_GATEWAY_SECRET_KEY)).isEqualTo(stored);
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void settingsPageNeverExposesFullSecret() throws Exception {
        String webhookSecret = "hook-secret-for-mask-test-1234";
        settingService.updateSettings(
                Map.of(SettingKeyConstants.BOT_WEBHOOK_SECRET, webhookSecret),
                SettingKeyConstants.CATEGORY_BOT);
        String usdtSecret = settingService.getSecret(SettingKeyConstants.PAY_USDT_CALLBACK_SECRET);
        assertThat(usdtSecret).isNotBlank();

        String body = mockMvc.perform(get(ApiPathConstants.ADMIN_SETTINGS))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(body).doesNotContain(webhookSecret);
        assertThat(body).doesNotContain(usdtSecret);
        assertThat(body).contains("••••" + webhookSecret.substring(webhookSecret.length() - 4));
        assertThat(body).contains("type=\"password\" name=\"botToken\"");
        assertThat(body).contains("type=\"password\" name=\"webhookSecret\"");
        assertThat(body).contains("type=\"password\" name=\"usdtCallbackSecret\"");
        assertThat(body).contains("type=\"password\" name=\"gatewaySecretKey\"");
        assertThat(body).doesNotContain("type=\"text\" name=\"botToken\"");
        assertThat(body).doesNotContain("type=\"text\" name=\"webhookSecret\"");
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void saveBotSettingsRejectsBlankWebhookSecret() throws Exception {
        clearSecret(SettingKeyConstants.BOT_WEBHOOK_SECRET);

        mockMvc.perform(post(ApiPathConstants.ADMIN_SETTINGS + ApiPathConstants.SETTINGS_BOT_SUB)
                        .with(csrf())
                        .param("storeName", "Test Store")
                        .param("storeCurrency", "CNY")
                        .param("orderExpireMinutes", "30")
                        .param("webhookSecret", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists(AdminViewConstants.ATTR_ERROR_MESSAGE));

        assertThat(settingService.getSecret(SettingKeyConstants.BOT_WEBHOOK_SECRET)).isEmpty();
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void saveBotSettingsKeepsExistingSecretWhenBlank() throws Exception {
        String existing = "keep-me-secret-123456";
        settingService.updateSettings(
                Map.of(SettingKeyConstants.BOT_WEBHOOK_SECRET, existing),
                SettingKeyConstants.CATEGORY_BOT);

        mockMvc.perform(post(ApiPathConstants.ADMIN_SETTINGS + ApiPathConstants.SETTINGS_BOT_SUB)
                        .with(csrf())
                        .param("storeName", "Test Store")
                        .param("storeCurrency", "CNY")
                        .param("orderExpireMinutes", "30")
                        .param("webhookSecret", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists(AdminViewConstants.ATTR_SUCCESS_MESSAGE));

        assertThat(settingService.getSecret(SettingKeyConstants.BOT_WEBHOOK_SECRET)).isEqualTo(existing);
        assertThat(settingService.getRaw(SettingKeyConstants.BOT_WEBHOOK_SECRET))
                .startsWith(SecretCrypto.ENVELOPE_PREFIX);
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void saveBotSettingsReplacesSecretWithNewValue() throws Exception {
        mockMvc.perform(post(ApiPathConstants.ADMIN_SETTINGS + ApiPathConstants.SETTINGS_BOT_SUB)
                        .with(csrf())
                        .param("storeName", "Test Store")
                        .param("storeCurrency", "CNY")
                        .param("orderExpireMinutes", "30")
                        .param("webhookSecret", "brand-new-hook-secret-777"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists(AdminViewConstants.ATTR_SUCCESS_MESSAGE));

        assertThat(settingService.getSecret(SettingKeyConstants.BOT_WEBHOOK_SECRET))
                .isEqualTo("brand-new-hook-secret-777");
        assertThat(settingService.getRaw(SettingKeyConstants.BOT_WEBHOOK_SECRET))
                .startsWith(SecretCrypto.ENVELOPE_PREFIX);
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void regenerateWebhookSecretRotatesValue() throws Exception {
        // 先写入一个已知密钥：本类其它用例会清空该密钥，执行顺序不同时此处可能已为空
        settingService.updateSettings(
                Map.of(SettingKeyConstants.BOT_WEBHOOK_SECRET, "regen-before-secret-123456"),
                SettingKeyConstants.CATEGORY_BOT);
        String before = settingService.getSecret(SettingKeyConstants.BOT_WEBHOOK_SECRET);
        assertThat(before).isEqualTo("regen-before-secret-123456");

        mockMvc.perform(post(ApiPathConstants.ADMIN_SETTINGS + ApiPathConstants.SETTINGS_SECRET_REGENERATE_SUB)
                        .with(csrf())
                        .param("key", SettingKeyConstants.BOT_WEBHOOK_SECRET))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists(AdminViewConstants.ATTR_SUCCESS_MESSAGE));

        String after = settingService.getSecret(SettingKeyConstants.BOT_WEBHOOK_SECRET);
        assertThat(after).isNotBlank().isNotEqualTo(before);
        assertThat(settingService.getRaw(SettingKeyConstants.BOT_WEBHOOK_SECRET))
                .startsWith(SecretCrypto.ENVELOPE_PREFIX);
    }

    @Test
    void webhookReturns403WhenNoSecretConfigured() throws Exception {
        clearSecret(SettingKeyConstants.BOT_WEBHOOK_SECRET);

        String payload = """
                {
                  "update_id": 9001,
                  "message": {
                    "message_id": 1,
                    "from": {
                      "id": 777001,
                      "username": "mallory",
                      "first_name": "Mallory"
                    },
                    "chat": {
                      "id": 777001,
                      "type": "private"
                    },
                    "text": "/start"
                  }
                }
                """;

        // 无 Header：拒绝
        mockMvc.perform(post(ApiPathConstants.TELEGRAM_WEBHOOK)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());

        // 任意 Header：仍拒绝（未配置密钥时不存在“正确”密钥）
        mockMvc.perform(post(ApiPathConstants.TELEGRAM_WEBHOOK)
                        .header(TelegramApiConstants.HEADER_SECRET_TOKEN, "anything")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());
    }

    /**
     * 直接在数据库中清空某密钥配置项（模拟从未配置的状态），并刷新缓存。
     */
    private void clearSecret(String key) {
        SystemSetting setting = settingRepository.findById(key).orElseThrow();
        setting.setSettingValue("");
        setting.setUpdatedAt(LocalDateTime.now());
        settingRepository.save(setting);
        settingService.reloadCache();
    }
}
