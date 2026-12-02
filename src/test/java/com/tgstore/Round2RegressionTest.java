package com.tgstore;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.BooleanNode;
import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.DataDirConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.SecurityConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.service.AdminAccountService;
import com.tgstore.service.SecretCrypto;
import com.tgstore.service.SystemSettingService;
import com.tgstore.telegram.TelegramApiClient;
import com.tgstore.telegram.TelegramDtos.TelegramApiResponse;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 第二轮回归测试（2026-12-02 机器人零回复事故的预防性修复）。
 * <p>覆盖：错密钥解密失败可见（503 而非静默丢弃）、强制改密拦截不再吞掉
 * 管理操作结果、改密后无需重新登录即可同步 Webhook、空白提交不清空已存
 * 配置、网关回调 GET 返回 405。</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class Round2RegressionTest {

    private static Path tempDataDir;

    /** 仅供测试使用的随机加密密钥（每次运行重新生成，不提交任何真实密钥）。 */
    private static final String TEST_SECRET_ENCRYPTION_KEY = Base64.getEncoder()
            .encodeToString(new SecureRandom().generateSeed(32));

    /** 测试过程中改密后的当前管理员密码（初始为随机生成的测试密码）。 */
    private static String currentAdminPassword = TestAdminCredentials.PASSWORD;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws Exception {
        tempDataDir = Files.createTempDirectory("tg-store-round2-test-");
        registry.add(DataDirConstants.PROP_DATA_DIR, () -> tempDataDir.toAbsolutePath().toString());
        registry.add(SecretCrypto.ENV_SECRET_ENCRYPTION_KEY, () -> TEST_SECRET_ENCRYPTION_KEY);
        registry.add("app.default-admin.username", () -> TestAdminCredentials.USERNAME);
        registry.add("app.default-admin.password", () -> TestAdminCredentials.PASSWORD);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SystemSettingService settingService;

    @Autowired
    private AdminAccountService adminAccountService;

    @MockBean
    private TelegramApiClient telegramApiClient;

    private MockHttpSession login() throws Exception {
        MvcResult result = mockMvc.perform(post(SecurityConstants.LOGIN_PATH)
                        .param("username", TestAdminCredentials.USERNAME)
                        .param("password", currentAdminPassword)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertThat(session).isNotNull();
        return session;
    }

    // ---------- 网关回调 GET 应返回 405（POST-only），而非重定向到登录页 ----------

    @Test
    @Order(1)
    void gatewayNotifyGetReturns405() throws Exception {
        mockMvc.perform(get(ApiPathConstants.PAYMENTS_BASE + ApiPathConstants.GATEWAY_NOTIFY_SUB))
                .andExpect(status().isMethodNotAllowed());
    }

    // ---------- 错密钥解密必须抛错，绝不返回空串或乱码 ----------

    @Test
    @Order(2)
    void decryptWithWrongKeyThrowsInsteadOfReturningGarbage() {
        byte[] keyA = new byte[32];
        byte[] keyB = new byte[32];
        new SecureRandom().nextBytes(keyA);
        new SecureRandom().nextBytes(keyB);
        keyB[0] ^= 0x01;
        SecretCrypto cryptoA = new SecretCrypto(Base64.getEncoder().encodeToString(keyA));
        SecretCrypto cryptoB = new SecretCrypto(Base64.getEncoder().encodeToString(keyB));
        String envelope = cryptoA.encrypt("test-secret-value");
        assertThat(cryptoA.decrypt(envelope)).isEqualTo("test-secret-value");
        assertThatThrownBy(() -> cryptoB.decrypt(envelope))
                .isInstanceOf(IllegalStateException.class);
    }

    // ---------- 存储的密钥信封损坏时，Webhook 入口返回 503 而非静默丢弃 ----------

    @Test
    @Order(3)
    void webhookReturns503WhenStoredSecretIsCorrupt() throws Exception {
        settingService.updateSettings(
                Map.of(SettingKeyConstants.BOT_WEBHOOK_SECRET, "v1:bad:bad"),
                SettingKeyConstants.CATEGORY_BOT);
        try {
            mockMvc.perform(post(ApiPathConstants.TELEGRAM_WEBHOOK)
                            .header("X-Telegram-Bot-Api-Secret-Token", "whatever")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isServiceUnavailable());
        } finally {
            // 恢复一个合法的随机密钥，避免污染后续测试
            settingService.regenerateSecret(SettingKeyConstants.BOT_WEBHOOK_SECRET);
        }
    }

    // ---------- 拦截器：改密前同步被拦且有可见原因；改密后无需重新登录即可同步 ----------

    @Test
    @Order(4)
    void changePasswordThenSyncWebhookWithoutRelogin() throws Exception {
        MockHttpSession session = login();

        // 改密前：同步 POST 被拦截，重定向带 ?changePasswordRequired，且设置页显示原因
        mockMvc.perform(post(ApiPathConstants.ADMIN_SETTINGS + ApiPathConstants.SETTINGS_WEBHOOK_SYNC_SUB)
                        .session(session)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/settings?changePasswordRequired"));
        mockMvc.perform(get("/admin/settings?changePasswordRequired").session(session))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(containsString("请先修改管理员密码")));

        // 改密：成功后跳到仪表盘（能打开即证明标记已清），无需重新登录
        String newPassword = TestAdminCredentials.generateStrongPassword();
        mockMvc.perform(post("/admin/settings/password").session(session)
                        .param("oldPassword", currentAdminPassword)
                        .param("newPassword", newPassword)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"));
        currentAdminPassword = newPassword;
        assertThat(adminAccountService.isPasswordChangeRequired(TestAdminCredentials.USERNAME)).isFalse();
        mockMvc.perform(get("/admin").session(session)).andExpect(status().isOk());

        // 同步与查询：同一会话直接成功，结果可见
        settingService.updateSettings(
                Map.of(SettingKeyConstants.BOT_WEBHOOK_URL, "https://example.com/api/telegram/webhook"),
                SettingKeyConstants.CATEGORY_BOT);
        JsonNode meResult = MAPPER.readTree("{\"username\":\"StanXStorebot\"}");
        when(telegramApiClient.getMe()).thenReturn(new TelegramApiResponse(true, null, null, meResult));
        when(telegramApiClient.setWebhook(any(), any()))
                .thenReturn(new TelegramApiResponse(true, null, null, BooleanNode.getTrue()));
        when(telegramApiClient.getWebhookInfo()).thenReturn(new TelegramApiResponse(true, null, null,
                MAPPER.readTree("{\"url\":\"https://example.com/api/telegram/webhook\",\"pending_update_count\":0}")));
        mockMvc.perform(post(ApiPathConstants.ADMIN_SETTINGS + ApiPathConstants.SETTINGS_WEBHOOK_SYNC_SUB)
                        .session(session)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/settings"))
                .andExpect(flash().attribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                        containsString("https://example.com/api/telegram/webhook")));
        mockMvc.perform(post(ApiPathConstants.ADMIN_SETTINGS + ApiPathConstants.SETTINGS_WEBHOOK_INFO_SUB)
                        .session(session)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/settings"))
                .andExpect(flash().attributeExists(AdminViewConstants.ATTR_WEBHOOK_INFO));
    }

    // ---------- 空白提交不清空已存配置（密钥与必填字段） ----------

    @Test
    @Order(5)
    void blankSubmitKeepsStoredBotSettings() throws Exception {
        settingService.updateSettings(Map.of(
                        SettingKeyConstants.BOT_TOKEN, "test-bot-token-123456",
                        SettingKeyConstants.BOT_WEBHOOK_URL, "https://example.com/api/telegram/webhook",
                        SettingKeyConstants.BOT_USERNAME, "TestStoreBot",
                        SettingKeyConstants.STORE_NAME, "Test Store",
                        SettingKeyConstants.STORE_CURRENCY, "USD",
                        SettingKeyConstants.STORE_ORDER_EXPIRE_MINUTES, "30",
                        SettingKeyConstants.BOT_RATE_LIMIT_PER_SECOND, "3"),
                SettingKeyConstants.CATEGORY_BOT);

        MockHttpSession session = login();
        mockMvc.perform(post(ApiPathConstants.ADMIN_SETTINGS + ApiPathConstants.SETTINGS_BOT_SUB)
                        .session(session)
                        .param("storeName", "")
                        .param("storeCurrency", "")
                        .param("orderExpireMinutes", "")
                        .param("botToken", "")
                        .param("botUsername", "")
                        .param("webhookUrl", "")
                        .param("webhookSecret", "")
                        .param("welcomeMessage", "hi")
                        .param("helpMessage", "help")
                        .param("supportContact", "@test_support")
                        .param("rateLimitPerSecond", "")
                        .param("announceChannel", "")
                        .param("proxyEnabled", "false")
                        .param("proxyHost", "127.0.0.1")
                        .param("proxyPort", "8080")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/settings"))
                .andExpect(flash().attributeExists(AdminViewConstants.ATTR_SUCCESS_MESSAGE));

        assertThat(settingService.getSecret(SettingKeyConstants.BOT_TOKEN)).isEqualTo("test-bot-token-123456");
        assertThat(settingService.getRaw(SettingKeyConstants.BOT_WEBHOOK_URL))
                .isEqualTo("https://example.com/api/telegram/webhook");
        assertThat(settingService.getRaw(SettingKeyConstants.BOT_USERNAME)).isEqualTo("TestStoreBot");
        assertThat(settingService.get(SettingKeyConstants.STORE_NAME, "")).isEqualTo("Test Store");
        assertThat(settingService.get(SettingKeyConstants.STORE_CURRENCY, "")).isEqualTo("USD");
    }
}
