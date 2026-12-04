package com.tgstore;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.DataDirConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.SecurityConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.Category;
import com.tgstore.model.entity.Product;
import com.tgstore.model.entity.TgUser;
import com.tgstore.model.entity.WebAccount;
import com.tgstore.model.enums.AnnouncementType;
import com.tgstore.model.enums.DeliveryType;
import com.tgstore.model.enums.OrderStatus;
import com.tgstore.model.enums.ProductForm;
import com.tgstore.repository.WebAccountRepository;
import com.tgstore.service.AnnouncementService;
import com.tgstore.service.GiftCardService;
import com.tgstore.service.OrderService;
import com.tgstore.service.ProductService;
import com.tgstore.service.SecretCrypto;
import com.tgstore.service.SystemSettingService;
import com.tgstore.service.TgUserService;
import com.tgstore.service.WebAccountService;
import com.tgstore.service.WebCaptchaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web 前台商城（会员注册登录、游客仅预览拦截、钱包余额/礼品卡结算及个人中心全模块）端到端集成测试。
 */
@SpringBootTest
@AutoConfigureMockMvc
class WebStoreFlowIntegrationTest {

    private static Path tempDataDir;

    /** 仅测试使用的随机加密主密钥 */
    private static final String TEST_SECRET_ENCRYPTION_KEY = Base64.getEncoder()
            .encodeToString(new SecureRandom().generateSeed(32));

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws Exception {
        tempDataDir = Files.createTempDirectory("tg-web-store-flow-test-");
        registry.add(DataDirConstants.PROP_DATA_DIR, () -> tempDataDir.toAbsolutePath().toString());
        registry.add(SecretCrypto.ENV_SECRET_ENCRYPTION_KEY, () -> TEST_SECRET_ENCRYPTION_KEY);
        registry.add("app.default-admin.username", () -> TestAdminCredentials.USERNAME);
        registry.add("app.default-admin.password", () -> TestAdminCredentials.PASSWORD);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ProductService productService;

    @Autowired
    private OrderService orderService;

    @Autowired
    private AnnouncementService announcementService;

    @Autowired
    private SystemSettingService settingService;

    @Autowired
    private GiftCardService giftCardService;

    @Autowired
    private TgUserService tgUserService;

    @Autowired
    private WebAccountService webAccountService;

    @Autowired
    private WebAccountRepository webAccountRepository;

    @Test
    void webStorefrontGuestGuardMemberAuthWalletGiftCardAndPersonalCenterEndToEnd() throws Exception {
        // 1. 初始化商品、卡密、公告与支付通道
        settingService.updateSettings(Map.of(
                SettingKeyConstants.PAY_BALANCE_ENABLED, SettingKeyConstants.VALUE_TRUE,
                SettingKeyConstants.PAY_USDT_ENABLED, SettingKeyConstants.VALUE_TRUE,
                SettingKeyConstants.PAY_USDT_ADDRESS_POLYGON, "0xPolygonTestWalletAddress8888",
                SettingKeyConstants.PAY_MANUAL_ENABLED, SettingKeyConstants.VALUE_TRUE
        ), SettingKeyConstants.CATEGORY_PAYMENT);

        Category aiCat = productService.saveCategory(null, "Muse AI", "🤖", "AI Token 专区", 1, true);
        Product museProd = productService.saveProduct(
                null, aiCat.getId(), "Muse 10亿Token 成品号", "🤖",
                "邮箱+接码链接自动发货，质保3天", new BigDecimal("10.00"),
                DeliveryType.AUTO_CARD, 0, 1, 5, 1, true);
        productService.saveProductDetail(museProd.getId(), ProductForm.ACCOUNT, "3天质保", "按量计费");
        productService.importCards(museProd.getId(), "WEB-CARD-SECRET-001\nWEB-CARD-SECRET-002");
        announcementService.createAnnouncement(AnnouncementType.NEW, "购物提示：新品已上架", "全部自动发卡商品付款秒发。");

        // 2. 游客仅可浏览公开预览接口；访问购物车、结算、订单与个人中心一律返回 401 Unauthorized
        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_BOOTSTRAP_SUB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.storeName").value(SettingKeyConstants.DEFAULT_WEB_STORE_NAME))
                .andExpect(jsonPath("$.currentUser").doesNotExist())
                .andExpect(jsonPath("$.emailVerificationEnabled").value(false))
                .andExpect(jsonPath("$.captchaMode").value(SettingKeyConstants.CAPTCHA_MODE_POW))
                .andExpect(jsonPath("$.pinnedNotice.title").value("购物提示：新品已上架"));

        // 验证 Turnstile 未填齐密钥时安全回退 POW，填齐公私钥后热切换生效且绝不泄露私钥
        settingService.updateSettings(Map.of(
                SettingKeyConstants.CAPTCHA_MODE, SettingKeyConstants.CAPTCHA_MODE_TURNSTILE,
                SettingKeyConstants.CAPTCHA_TURNSTILE_SITE_KEY, "",
                SettingKeyConstants.CAPTCHA_TURNSTILE_SECRET_KEY, ""
        ), SettingKeyConstants.CATEGORY_CAPTCHA);
        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_BOOTSTRAP_SUB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.captchaMode").value(SettingKeyConstants.CAPTCHA_MODE_POW));

        settingService.updateSettings(Map.of(
                SettingKeyConstants.CAPTCHA_MODE, SettingKeyConstants.CAPTCHA_MODE_TURNSTILE,
                SettingKeyConstants.CAPTCHA_TURNSTILE_SITE_KEY, "0x4AAAAAATestSiteKey",
                SettingKeyConstants.CAPTCHA_TURNSTILE_SECRET_KEY, "0x4AAAAAATestSecretKey999"
        ), SettingKeyConstants.CATEGORY_CAPTCHA);
        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_BOOTSTRAP_SUB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.captchaMode").value(SettingKeyConstants.CAPTCHA_MODE_TURNSTILE))
                .andExpect(jsonPath("$.turnstileSiteKey").value("0x4AAAAAATestSiteKey"))
                .andExpect(content().string(not(containsString("0x4AAAAAATestSecretKey999"))));

        // 切回内置自托管 POW 模式，继续全链路攻防校验
        settingService.updateSettings(Map.of(
                SettingKeyConstants.CAPTCHA_MODE, SettingKeyConstants.CAPTCHA_MODE_POW,
                SettingKeyConstants.CAPTCHA_MIN_ELAPSED_MS, "250"
        ), SettingKeyConstants.CATEGORY_CAPTCHA);

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_HOME_SUB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.heroCards", hasSize(OrderConstants.WEB_HERO_FAN_CARD_COUNT)))
                .andExpect(jsonPath("$.productCards[0].name").value("Muse 10亿Token 成品号"));

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + "/products/" + museProd.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productCard.name").value("Muse 10亿Token 成品号"));

        mockMvc.perform(get(SecurityConstants.ROOT_PATH))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));

        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));

        // 严格游客拦截：加购、读取购物车、结算预览、个人中心均返回 401
        String addCartBody = objectMapper.writeValueAsString(Map.of("productId", museProd.getId(), "quantity", 1));
        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_CART_SUB))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.unauthorized").value(true));

        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_CART_ADD_SUB)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addCartBody))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.unauthorized").value(true));

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_CHECKOUT_SUB)
                        .param("productId", String.valueOf(museProd.getId()))
                        .param("quantity", "1"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ME_OVERVIEW_SUB))
                .andExpect(status().isUnauthorized());

        // 缺少防跨站请求头时返回 403
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_AUTH_LOGIN_SUB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.com\",\"password\":\"123456\"}"))
                .andExpect(status().isForbidden());

        // 3. 四层防 AI 与防恶意脚本攻防验证：漏传拦截、瞬时毫秒提交拦截、隐形蜜罐诱捕、动态算力升档与一次性防重放
        MockHttpSession aliceSession = new MockHttpSession();
        String aliceEmail = "Alice.Member@Gmail.com";
        String alicePass = "AlicePass#2026";

        // (a) 未携带人机验证令牌 -> 400 拦截
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_AUTH_REGISTER_SUB)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", aliceEmail,
                                "password", alicePass
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("人机安全验证")));

        // (b) 瞬时脚本提交（耗时 < 250ms 物理门禁）-> 400 拦截
        String instantIp = "198.51.100.21";
        String tooFastToken = solvePowToken(instantIp);
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_AUTH_REGISTER_SUB)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", aliceEmail,
                                "password", alicePass,
                                "captchaToken", tooFastToken,
                                "honeypot", ""
                        )))
                        .with(req -> {
                            req.setRemoteAddr(instantIp);
                            return req;
                        }))
                .andExpect(status().isBadRequest());

        // 验证耗时门禁生效后，将测试环境最小耗时设为 0ms 以加速后续用例执行
        settingService.updateSettings(Map.of(
                SettingKeyConstants.CAPTCHA_MIN_ELAPSED_MS, "0"
        ), SettingKeyConstants.CATEGORY_CAPTCHA);

        // (c) 隐形反 AI 蜜罐字段被爬虫/Agent 填入非空内容 -> 400 拦截，且该 IP 后续 PoW 难度自动升级 9 倍至 180,000
        String botAgentIp = "198.51.100.77";
        String botSolvedToken = solvePowToken(botAgentIp);
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_AUTH_REGISTER_SUB)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", aliceEmail,
                                "password", alicePass,
                                "captchaToken", botSolvedToken,
                                "honeypot", "https://malicious-ai-agent.example"
                        )))
                        .with(req -> {
                            req.setRemoteAddr(botAgentIp);
                            return req;
                        }))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_CAPTCHA_CHALLENGE_SUB)
                        .with(req -> {
                            req.setRemoteAddr(botAgentIp);
                            return req;
                        }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.maxNumber").value(SecurityConstants.POW_ELEVATED_MAX_NUMBER));

        // (d) 正常求解 PoW 挑战完成注册，并校验同一枚令牌二次重放立即被拒
        String aliceRegToken = solvePowToken(null);
        MvcResult regRes = mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_AUTH_REGISTER_SUB)
                        .session(aliceSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", aliceEmail,
                                "password", alicePass,
                                "emailCode", "",
                                "inviteCode", "",
                                "captchaToken", aliceRegToken,
                                "honeypot", ""
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(jsonPath("$.user.email").value("alice.member@gmail.com"))
                .andReturn();

        // 重放刚刚用过的 aliceRegToken -> 400 拦截
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_AUTH_LOGIN_SUB)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", aliceEmail,
                                "password", alicePass,
                                "captchaToken", aliceRegToken,
                                "honeypot", ""
                        ))))
                .andExpect(status().isBadRequest());

        String aliceInviteCode = objectMapper.readTree(regRes.getResponse().getContentAsString())
                .path("user").path("inviteCode").asText();
        assertThat(aliceInviteCode).isNotBlank();

        WebAccount savedAlice = webAccountRepository.findByEmail("alice.member@gmail.com").orElseThrow();
        assertThat(savedAlice.getPasswordHash()).startsWith("$2a$").doesNotContain(alicePass);

        // 退出登录后会话立即失去权限
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_AUTH_LOGOUT_SUB)
                        .session(aliceSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE))
                .andExpect(status().isOk());
        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ME_OVERVIEW_SUB).session(aliceSession))
                .andExpect(status().isUnauthorized());

        // 防爆破锁定测试（每次尝试均携带独立求解的 PoW 凭证，依然触发账号级 5 次锁定）
        String bruteIp = "203.0.113.88";
        for (int i = 0; i < SecurityConstants.MAX_LOGIN_FAILED_ATTEMPTS; i++) {
            String attemptToken = solvePowToken(bruteIp);
            mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_AUTH_LOGIN_SUB)
                            .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "email", aliceEmail,
                                    "password", "wrong-" + i,
                                    "captchaToken", attemptToken,
                                    "honeypot", ""
                            )))
                            .with(req -> {
                                req.setRemoteAddr(bruteIp);
                                return req;
                            }))
                    .andExpect(status().isBadRequest());
        }
        String lockedAttemptToken = solvePowToken(bruteIp);
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_AUTH_LOGIN_SUB)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", aliceEmail,
                                "password", alicePass,
                                "captchaToken", lockedAttemptToken,
                                "honeypot", ""
                        )))
                        .with(req -> {
                            req.setRemoteAddr(bruteIp);
                            return req;
                        }))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("次数过多")));

        // 正常 IP 重新登录成功
        aliceSession = new MockHttpSession();
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_AUTH_LOGIN_SUB)
                        .session(aliceSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", aliceEmail,
                                "password", alicePass,
                                "captchaToken", solvePowToken(null),
                                "honeypot", ""
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value("alice.member@gmail.com"));

        // 4. 后台生成礼品卡 -> Alice 个人中心兑换充入余额 -> 购物车与余额秒付自动发卡
        List<String> giftCodes = giftCardService.generateBatch(new BigDecimal("25.00"), 1, "集成测试福利卡");
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ME_GIFT_CARD_REDEEM_SUB)
                        .session(aliceSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "cardCode", giftCodes.get(0),
                                "captchaToken", solvePowToken(null),
                                "honeypot", ""
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.balance").value("25.00"));

        // 同一张礼品卡不可重复兑换
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ME_GIFT_CARD_REDEEM_SUB)
                        .session(aliceSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "cardCode", giftCodes.get(0),
                                "captchaToken", solvePowToken(null),
                                "honeypot", ""
                        ))))
                .andExpect(status().isBadRequest());

        // 加购并预览结算（余额 $25 >= 商品 $10，自动置顶推荐 BALANCE 选项）
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_CART_ADD_SUB)
                        .session(aliceSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addCartBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cartCount").value(1));

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_CHECKOUT_SUB)
                        .session(aliceSession)
                        .param("productId", String.valueOf(museProd.getId()))
                        .param("quantity", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canPayWithBalance").value(true))
                .andExpect(jsonPath("$.defaultPayOption").value(OrderConstants.PAY_OPTION_BALANCE));

        MvcResult balanceOrderRes = mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_CHECKOUT_SUBMIT_SUB)
                        .session(aliceSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "productId", museProd.getId(),
                                "quantity", 1,
                                "buyerNote", "会员余额秒付",
                                "payOption", OrderConstants.PAY_OPTION_BALANCE
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completed").value(true))
                .andExpect(jsonPath("$.user.balance").value("15.00"))
                .andReturn();

        String balanceOrderNo = objectMapper.readTree(balanceOrderRes.getResponse().getContentAsString())
                .get("orderNo").asText();

        // Alice 本人可直接提取卡密
        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + "/orders/" + balanceOrderNo).session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order.deliveryContent", containsString("WEB-CARD-SECRET-001")));

        // 5. 注册第二位会员 Bob（携带 Alice 邀请码），验证跨账号订单严格隔离（403）与推广返利统计
        MockHttpSession bobSession = new MockHttpSession();
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_AUTH_REGISTER_SUB)
                        .session(bobSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "email", "bob@outlook.com",
                                "password", "BobSecure#2026",
                                "emailCode", "",
                                "inviteCode", aliceInviteCode,
                                "captchaToken", solvePowToken(null),
                                "honeypot", ""
                        ))))
                .andExpect(status().isOk());

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + "/orders/" + balanceOrderNo).session(bobSession))
                .andExpect(status().isForbidden())
                .andExpect(content().string(not(containsString("WEB-CARD-SECRET-001"))));

        // Alice 开通推广返利并验证受邀人数为 1
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ME_AFFILIATE_ENABLE_SUB)
                        .session(aliceSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.inviteCount").value(1));

        // 6. 个人中心其他核心能力验证：钱包充值单、API 密钥生成、售后工单、资料改名与 Telegram 账号原子合并绑定
        MvcResult rechargeRes = mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ME_WALLET_RECHARGE_SUB)
                        .session(aliceSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "amount", new BigDecimal("20.00"),
                                "payOption", OrderConstants.PAY_OPTION_USDT_PREFIX + "Polygon",
                                "remark", "链上充值"
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        String rechargeOrderNo = objectMapper.readTree(rechargeRes.getResponse().getContentAsString())
                .get("orderNo").asText();
        assertThat(rechargeOrderNo).startsWith(OrderConstants.PREFIX_RECHARGE_ORDER);

        orderService.confirmPayment(rechargeOrderNo, "0xRechargeTx999", "充值自动到账");
        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ME_WALLET_SUB).session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value("35.00"));

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ME_ORDERS_SUB)
                        .session(aliceSession)
                        .param("orderType", "RECHARGE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMatched").value(1));

        // API 对接开通与生成 tgk_ 密钥
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ME_API_ENABLE_SUB)
                        .session(aliceSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.apiEnabled").value(true));

        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ME_API_KEYS_CREATE_SUB)
                        .session(aliceSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"MySite\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rawKey", startsWith("tgk_")));

        // 售后工单创建、追问与关闭
        MvcResult ticketRes = mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ME_TICKETS_SUB)
                        .session(aliceSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "subject", "账号咨询",
                                "content", "请问如何开启二次验证？",
                                "captchaToken", solvePowToken(null),
                                "honeypot", ""
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        String bareTicketNo = objectMapper.readTree(ticketRes.getResponse().getContentAsString())
                .get("bareTicketNo").asText();

        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + "/me/tickets/" + bareTicketNo + "/reply")
                        .session(aliceSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"补充订单号：" + balanceOrderNo + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.replies", hasSize(2)));

        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + "/me/tickets/" + bareTicketNo + "/close")
                        .session(aliceSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE))
                .andExpect(status().isOk());

        // 个人资料更新
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ME_PROFILE_SUB)
                        .session(aliceSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"StanVIP\",\"languageCode\":\"en\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.nickname").value("StanVIP"));

        // 安全中心生成绑定码并与真实 Telegram 用户（带初始 $5 余额）原子合并
        MvcResult bindRes = mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ME_SECURITY_TG_BIND_SUB)
                        .session(aliceSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE))
                .andExpect(status().isOk())
                .andReturn();
        String bindCode = objectMapper.readTree(bindRes.getResponse().getContentAsString())
                .get("bindCode").asText();

        TgUser realTgUser = tgUserService.upsertFromTelegram(888999001L, "stan_tg", "Stan", "Xu");
        String bindReply = webAccountService.bindFromTelegram(realTgUser, bindCode);
        assertThat(bindReply).contains("绑定成功");

        // 验证绑定后 Telegram 状态已打通，且 Alice 在网页端的 $35 余额与历史订单已完整迁移至真实 TG 用户下
        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ME_SECURITY_SUB).session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.telegramBound").value(true))
                .andExpect(jsonPath("$.telegramId").value("888999001"));

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ME_OVERVIEW_SUB).session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.balance").value("35.00"))
                .andExpect(jsonPath("$.totalOrders").value(2));

        assertThat(orderService.getByOrderNo(balanceOrderNo).getTgUserId()).isEqualTo(realTgUser.getId());
    }

    /**
     * 模拟前端拉取自托管 SHA-256 PoW 挑战并真实枚举求解随机数，编码为一次性 Base64URL 验证凭证。
     */
    private String solvePowToken(String remoteIp) throws Exception {
        var reqBuilder = get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_CAPTCHA_CHALLENGE_SUB);
        if (remoteIp != null) {
            reqBuilder.with(req -> {
                req.setRemoteAddr(remoteIp);
                return req;
            });
        }
        MvcResult res = mockMvc.perform(reqBuilder)
                .andExpect(status().isOk())
                .andReturn();
        JsonNode ch = objectMapper.readTree(res.getResponse().getContentAsString());
        String salt = ch.get("salt").asText();
        String target = ch.get("challenge").asText();
        int maxNumber = ch.get("maxNumber").asInt();

        int solved = -1;
        for (int n = 0; n <= maxNumber; n++) {
            if (WebCaptchaService.sha256Hex(salt + SecurityConstants.POW_HASH_DELIMITER + n).equalsIgnoreCase(target)) {
                solved = n;
                break;
            }
        }
        assertThat(solved).isGreaterThanOrEqualTo(0);

        WebCaptchaService.PowSolutionPayload payload = new WebCaptchaService.PowSolutionPayload(
                ch.get("challengeId").asText(),
                salt,
                target,
                solved,
                maxNumber,
                ch.get("issuedAtMs").asLong(),
                ch.get("expiresAtEpochSec").asLong(),
                ch.get("signature").asText()
        );
        String json = objectMapper.writeValueAsString(payload);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }
}
