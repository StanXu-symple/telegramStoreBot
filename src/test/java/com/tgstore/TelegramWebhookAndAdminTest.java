package com.tgstore;

import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.DataDirConstants;
import com.tgstore.constant.SecurityConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.constant.TelegramApiConstants;
import com.tgstore.repository.TgUserRepository;
import com.tgstore.service.SecretCrypto;
import com.tgstore.service.SystemSettingService;
import com.tgstore.telegram.TelegramApiClient;
import com.tgstore.telegram.TelegramDtos;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TelegramWebhookAndAdminTest {

    private static Path tempDataDir;

    /** 仅供测试使用的随机加密密钥（每次运行重新生成，不提交任何真实密钥）。 */
    private static final String TEST_SECRET_ENCRYPTION_KEY = Base64.getEncoder()
            .encodeToString(new SecureRandom().generateSeed(32));

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws Exception {
        tempDataDir = Files.createTempDirectory("tg-store-web-test-");
        registry.add(DataDirConstants.PROP_DATA_DIR, () -> tempDataDir.toAbsolutePath().toString());
        registry.add(SecretCrypto.ENV_SECRET_ENCRYPTION_KEY, () -> TEST_SECRET_ENCRYPTION_KEY);
        // Startup validation requires the initial admin password to be >= 12 chars and not a default (audit C2); test uses a randomly generated strong password
        registry.add("app.default-admin.username", () -> TestAdminCredentials.USERNAME);
        registry.add("app.default-admin.password", () -> TestAdminCredentials.PASSWORD);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SystemSettingService settingService;

    @Autowired
    private TgUserRepository tgUserRepository;

    @MockBean
    private TelegramApiClient telegramApiClient;

    @Test
    void webhookRejectsInvalidSecretAndAcceptsValidStartUpdate() throws Exception {
        String secret = settingService.getSecret(SettingKeyConstants.BOT_WEBHOOK_SECRET);
        assertThat(secret).isNotBlank();

        when(telegramApiClient.sendMessage(eq(777888L), any(), any()))
                .thenReturn(new TelegramDtos.TelegramApiResponse(true, null, null, null));

        String payload = """
                {
                  "update_id": 1001,
                  "message": {
                    "message_id": 1,
                    "from": {
                      "id": 777888,
                      "username": "bob_shop",
                      "first_name": "Bob"
                    },
                    "chat": {
                      "id": 777888,
                      "type": "private"
                    },
                    "text": "/start"
                  }
                }
                """;

        mockMvc.perform(post(ApiPathConstants.TELEGRAM_WEBHOOK)
                        .header(TelegramApiConstants.HEADER_SECRET_TOKEN, "wrong-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isForbidden());

        mockMvc.perform(post(ApiPathConstants.TELEGRAM_WEBHOOK)
                        .header(TelegramApiConstants.HEADER_SECRET_TOKEN, secret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk());

        assertThat(tgUserRepository.findByTelegramId(777888L)).isPresent();
    }

    @Test
    void adminRequiresLoginWhenAnonymous() throws Exception {
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**" + SecurityConstants.LOGIN_PATH));
    }

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void allAdminPagesRenderSuccessfullyForAuthenticatedAdmin() throws Exception {
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE)).andExpect(status().isOk());
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_CATEGORIES_SUB)).andExpect(status().isOk());
        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB)).andExpect(status().isOk());
        mockMvc.perform(get(ApiPathConstants.ADMIN_CARDS)).andExpect(status().isOk());
        mockMvc.perform(get(ApiPathConstants.ADMIN_ORDERS)).andExpect(status().isOk());
        mockMvc.perform(get(ApiPathConstants.ADMIN_USERS)).andExpect(status().isOk());
        mockMvc.perform(get(ApiPathConstants.ADMIN_SETTINGS)).andExpect(status().isOk());
    }
}
