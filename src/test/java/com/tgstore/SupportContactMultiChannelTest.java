package com.tgstore;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.DataDirConstants;
import com.tgstore.constant.SecurityConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.constant.TelegramApiConstants;
import com.tgstore.constant.TelegramCallbackConstants;
import com.tgstore.service.SecretCrypto;
import com.tgstore.service.SystemSettingService;
import com.tgstore.telegram.TelegramApiClient;
import com.tgstore.telegram.TelegramDtos;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 多渠道售后客服配置（QQ / 微信 / Telegram 账号与二维码并存生效）及 Telegram 机器人侧渠道隔离集成测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
class SupportContactMultiChannelTest {

    private static Path tempDataDir;

    /** 测试专用随机主加密密钥 */
    private static final String TEST_SECRET_ENCRYPTION_KEY = Base64.getEncoder()
            .encodeToString(new SecureRandom().generateSeed(32));

    /** 最小合法 PNG 二进制载荷（含标准 PNG 8 字节魔数） */
    private static final byte[] SAMPLE_PNG_BYTES = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52
    };

    /** 最小合法 WEBP 二进制载荷（RIFF....WEBP 头） */
    private static final byte[] SAMPLE_WEBP_BYTES = new byte[]{
            0x52, 0x49, 0x46, 0x46, 0x24, 0x00, 0x00, 0x00,
            0x57, 0x45, 0x42, 0x50, 0x56, 0x50, 0x38, 0x20
    };

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws Exception {
        tempDataDir = Files.createTempDirectory("tg-support-multichannel-test-");
        registry.add(DataDirConstants.PROP_DATA_DIR, () -> tempDataDir.toAbsolutePath().toString());
        registry.add(SecretCrypto.ENV_SECRET_ENCRYPTION_KEY, () -> TEST_SECRET_ENCRYPTION_KEY);
        registry.add("app.default-admin.username", () -> TestAdminCredentials.USERNAME);
        registry.add("app.default-admin.password", () -> TestAdminCredentials.PASSWORD);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SystemSettingService settingService;

    @MockBean
    private TelegramApiClient telegramApiClient;

    @Test
    @WithMockUser(username = "admin", roles = {SecurityConstants.ROLE_ADMIN})
    void adminConfiguresThreeChannelsWithAccountsAndQrCodesWhileBotExposesOnlyTelegram() throws Exception {
        when(telegramApiClient.sendMessage(any(), any(), any()))
                .thenReturn(new TelegramDtos.TelegramApiResponse(true, null, null, null));
        when(telegramApiClient.editMessageText(any(), any(), any(), any()))
                .thenReturn(new TelegramDtos.TelegramApiResponse(true, null, null, null));
        when(telegramApiClient.answerCallbackQuery(any(), any(), any(Boolean.class)))
                .thenReturn(new TelegramDtos.TelegramApiResponse(true, null, null, null));
        when(telegramApiClient.sendPhoto(any(), any(), any(), any(), any()))
                .thenReturn(new TelegramDtos.TelegramApiResponse(true, null, null, null));

        // 1. 后台设置页应包含「售后与客服」Tab 与三渠道表单控件
        mockMvc.perform(get(ApiPathConstants.ADMIN_SETTINGS)
                        .param("tab", AdminViewConstants.SETTINGS_TAB_SUPPORT))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-tab-target=\"support\"")))
                .andExpect(content().string(containsString("name=\"qqAccount\"")))
                .andExpect(content().string(containsString("name=\"wechatAccount\"")))
                .andExpect(content().string(containsString("name=\"telegramAccount\"")));

        // 2. 同时提交 QQ（账号+PNG二维码）、微信（账号+WEBP二维码）、Telegram（账号+PNG二维码）及 Web 补充说明
        MockMultipartFile qqQr = new MockMultipartFile(
                "qqQrFile", "qq.png", MediaType.IMAGE_PNG_VALUE, SAMPLE_PNG_BYTES);
        MockMultipartFile wechatQr = new MockMultipartFile(
                "wechatQrFile", "wx.webp", DataDirConstants.MIME_IMAGE_WEBP, SAMPLE_WEBP_BYTES);
        MockMultipartFile tgQr = new MockMultipartFile(
                "telegramQrFile", "tg.png", MediaType.IMAGE_PNG_VALUE, SAMPLE_PNG_BYTES);

        mockMvc.perform(multipart(ApiPathConstants.ADMIN_SETTINGS + ApiPathConstants.SETTINGS_SUPPORT_SUB)
                        .file(qqQr)
                        .file(wechatQr)
                        .file(tgQr)
                        .param("qqEnabled", "true")
                        .param("qqAccount", "88990011")
                        .param("wechatEnabled", "true")
                        .param("wechatAccount", "wx_gilt_vip")
                        .param("telegramEnabled", "true")
                        .param("telegramAccount", "@gilt_tg_support")
                        .param("supportWebNote", "每日 09:00-23:00 值班，咨询请附订单号")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ApiPathConstants.ADMIN_SETTINGS))
                .andExpect(flash().attribute(AdminViewConstants.ATTR_ACTIVE_TAB, AdminViewConstants.SETTINGS_TAB_SUPPORT))
                .andExpect(flash().attributeExists(AdminViewConstants.ATTR_SUCCESS_MESSAGE));

        // 3. 验证 Web 商城 bootstrap 同时返回全部 3 个渠道，且每个渠道同时具备账号与二维码地址
        MvcResult bootRes = mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_BOOTSTRAP_SUB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.supportNote").value("每日 09:00-23:00 值班，咨询请附订单号"))
                .andExpect(jsonPath("$.supportChannels", hasSize(3)))
                .andExpect(jsonPath("$.supportChannels[0].channel").value("QQ"))
                .andExpect(jsonPath("$.supportChannels[0].account").value("88990011"))
                .andExpect(jsonPath("$.supportChannels[0].qrCodeUrl", containsString("/api/shop/support/qrcode/qq?v=")))
                .andExpect(jsonPath("$.supportChannels[1].channel").value("WECHAT"))
                .andExpect(jsonPath("$.supportChannels[1].account").value("wx_gilt_vip"))
                .andExpect(jsonPath("$.supportChannels[1].qrCodeUrl", containsString("/api/shop/support/qrcode/wechat?v=")))
                .andExpect(jsonPath("$.supportChannels[2].channel").value("TELEGRAM"))
                .andExpect(jsonPath("$.supportChannels[2].account").value("@gilt_tg_support"))
                .andExpect(jsonPath("$.supportChannels[2].actionUrl").value("https://t.me/gilt_tg_support"))
                .andExpect(jsonPath("$.supportChannels[2].qrCodeUrl", containsString("/api/shop/support/qrcode/telegram?v=")))
                .andReturn();
        assertThat(bootRes.getResponse().getContentAsString()).contains("88990011", "wx_gilt_vip", "@gilt_tg_support");

        // 验证前台与后台均可正常读取二维码二进制流，且非法伪装的 SVG 文件会被安全拦截且不破坏原配置
        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + "/support/qrcode/qq"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(content().bytes(SAMPLE_PNG_BYTES));
        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + "/support/qrcode/wechat"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(DataDirConstants.MIME_IMAGE_WEBP))
                .andExpect(content().bytes(SAMPLE_WEBP_BYTES));
        mockMvc.perform(get(ApiPathConstants.ADMIN_SETTINGS + "/support/qrcode/telegram"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));

        MockMultipartFile maliciousSvg = new MockMultipartFile(
                "qqQrFile", "xss.png", MediaType.IMAGE_PNG_VALUE,
                "<svg onload=alert(1)></svg>".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart(ApiPathConstants.ADMIN_SETTINGS + ApiPathConstants.SETTINGS_SUPPORT_SUB)
                        .file(maliciousSvg)
                        .param("qqEnabled", "true")
                        .param("qqAccount", "88990011")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists(AdminViewConstants.ATTR_ERROR_MESSAGE));

        // 4. 验证 Telegram 机器人侧严格渠道隔离：仅暴露 Telegram 联系方式，绝不泄露 QQ、微信与 Web 补充说明
        String webhookSecret = settingService.getSecret(SettingKeyConstants.BOT_WEBHOOK_SECRET);
        clearInvocations(telegramApiClient);

        // 4a. /start 欢迎语仅注入 Telegram 账号
        postMessageWebhook(webhookSecret, 500101L, "/start");
        ArgumentCaptor<String> startMsgCaptor = ArgumentCaptor.forClass(String.class);
        verify(telegramApiClient, org.mockito.Mockito.atLeastOnce())
                .sendMessage(eq(500101L), startMsgCaptor.capture(), any());
        String allStartTexts = String.join("\n", startMsgCaptor.getAllValues());
        assertThat(allStartTexts).contains("@gilt_tg_support");
        assertThat(allStartTexts).doesNotContain("88990011", "wx_gilt_vip", "QQ", "微信", "09:00-23:00");

        // 4b. 点击「帮助与客服」菜单：仅展示 Telegram 账号、直链按钮与二维码按钮
        clearInvocations(telegramApiClient);
        postCallbackWebhook(webhookSecret, 500101L, 11L, TelegramCallbackConstants.MENU_HELP);
        ArgumentCaptor<String> helpTextCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<TelegramDtos.InlineKeyboardMarkup> helpKbCaptor =
                ArgumentCaptor.forClass(TelegramDtos.InlineKeyboardMarkup.class);
        verify(telegramApiClient).editMessageText(eq(500101L), eq(11L), helpTextCaptor.capture(), helpKbCaptor.capture());

        String helpHtml = helpTextCaptor.getValue();
        assertThat(helpHtml).contains("@gilt_tg_support");
        assertThat(helpHtml).doesNotContain("88990011", "wx_gilt_vip", "QQ", "微信", "09:00-23:00");
        List<TelegramDtos.InlineKeyboardButton> flatButtons = helpKbCaptor.getValue().inlineKeyboard()
                .stream()
                .flatMap(List::stream)
                .toList();
        assertThat(flatButtons).anyMatch(b -> "https://t.me/gilt_tg_support".equals(b.url()));
        assertThat(flatButtons).anyMatch(b -> TelegramCallbackConstants.MENU_SUPPORT_TG_QR.equals(b.callbackData()));

        // 4c. 点击「查看 Telegram 客服二维码」按钮：通过 sendPhoto 发送 Telegram 二维码图片
        clearInvocations(telegramApiClient);
        postCallbackWebhook(webhookSecret, 500101L, 11L, TelegramCallbackConstants.MENU_SUPPORT_TG_QR);
        ArgumentCaptor<byte[]> photoBytesCaptor = ArgumentCaptor.forClass(byte[].class);
        ArgumentCaptor<String> captionCaptor = ArgumentCaptor.forClass(String.class);
        verify(telegramApiClient).sendPhoto(eq(500101L), photoBytesCaptor.capture(), any(),
                eq(MediaType.IMAGE_PNG_VALUE), captionCaptor.capture());
        assertThat(photoBytesCaptor.getValue()).isEqualTo(SAMPLE_PNG_BYTES);
        assertThat(captionCaptor.getValue()).contains("@gilt_tg_support");
        assertThat(captionCaptor.getValue()).doesNotContain("88990011", "wx_gilt_vip");

        // 4d. /paysupport 指令同样仅携带 Telegram 客服信息
        clearInvocations(telegramApiClient);
        postMessageWebhook(webhookSecret, 500101L, "/paysupport");
        ArgumentCaptor<String> paySupCaptor = ArgumentCaptor.forClass(String.class);
        verify(telegramApiClient).sendMessage(eq(500101L), paySupCaptor.capture(), any());
        assertThat(paySupCaptor.getValue()).contains("支付或退款问题", "@gilt_tg_support");
        assertThat(paySupCaptor.getValue()).doesNotContain("88990011", "wx_gilt_vip");

        // 5. 关闭 Telegram 渠道、仅保留 QQ（仅二维码）与微信（仅账号）时：
        //    Web 商城精确生效这两个单形态渠道，而 Telegram 机器人不再暴露任何联系方式
        mockMvc.perform(multipart(ApiPathConstants.ADMIN_SETTINGS + ApiPathConstants.SETTINGS_SUPPORT_SUB)
                        .param("qqEnabled", "true")
                        .param("qqAccount", "")
                        .param("wechatEnabled", "true")
                        .param("wechatAccount", "wx_only_account")
                        .param("clearWechatQr", "true")
                        .param("telegramEnabled", "false")
                        .param("telegramAccount", "@gilt_tg_support")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_BOOTSTRAP_SUB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.supportChannels", hasSize(2)))
                .andExpect(jsonPath("$.supportChannels[0].channel").value("QQ"))
                .andExpect(jsonPath("$.supportChannels[0].account").value(""))
                .andExpect(jsonPath("$.supportChannels[0].qrCodeUrl", containsString("/api/shop/support/qrcode/qq")))
                .andExpect(jsonPath("$.supportChannels[1].channel").value("WECHAT"))
                .andExpect(jsonPath("$.supportChannels[1].account").value("wx_only_account"))
                .andExpect(jsonPath("$.supportChannels[1].qrCodeUrl").value(""));

        // 已停用的 Telegram 二维码与已清除的微信二维码在前台接口均返回 404
        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + "/support/qrcode/telegram"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + "/support/qrcode/wechat"))
                .andExpect(status().isNotFound());

        // 机器人帮助页此时不暴露任何客服账号或二维码按钮
        clearInvocations(telegramApiClient);
        postCallbackWebhook(webhookSecret, 500101L, 12L, TelegramCallbackConstants.MENU_HELP);
        ArgumentCaptor<String> disabledTgHelpCaptor = ArgumentCaptor.forClass(String.class);
        verify(telegramApiClient).editMessageText(eq(500101L), eq(12L), disabledTgHelpCaptor.capture(), any());
        assertThat(disabledTgHelpCaptor.getValue())
                .doesNotContain("@gilt_tg_support", "wx_only_account", "88990011");
    }

    private void postMessageWebhook(String secret, long chatId, String text) throws Exception {
        String json = """
                {
                  "update_id": 8801,
                  "message": {
                    "message_id": 10,
                    "from": {"id": %d, "username": "buyer_u", "first_name": "Buyer"},
                    "chat": {"id": %d, "type": "private"},
                    "text": "%s"
                  }
                }
                """.formatted(chatId, chatId, text);
        mockMvc.perform(post(ApiPathConstants.TELEGRAM_WEBHOOK)
                        .header(TelegramApiConstants.HEADER_SECRET_TOKEN, secret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk());
    }

    private void postCallbackWebhook(String secret, long chatId, long msgId, String callbackData) throws Exception {
        String json = """
                {
                  "update_id": 8802,
                  "callback_query": {
                    "id": "cb-test-1",
                    "from": {"id": %d, "username": "buyer_u", "first_name": "Buyer"},
                    "message": {
                      "message_id": %d,
                      "chat": {"id": %d, "type": "private"}
                    },
                    "data": "%s"
                  }
                }
                """.formatted(chatId, msgId, chatId, callbackData);
        mockMvc.perform(post(ApiPathConstants.TELEGRAM_WEBHOOK)
                        .header(TelegramApiConstants.HEADER_SECRET_TOKEN, secret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk());
    }
}
