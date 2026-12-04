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
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.entity.WebOrderMeta;
import com.tgstore.model.enums.AnnouncementType;
import com.tgstore.model.enums.DeliveryType;
import com.tgstore.model.enums.OrderStatus;
import com.tgstore.model.enums.ProductForm;
import com.tgstore.repository.WebOrderMetaRepository;
import com.tgstore.service.AnnouncementService;
import com.tgstore.service.OrderService;
import com.tgstore.service.ProductService;
import com.tgstore.service.SecretCrypto;
import com.tgstore.service.SystemSettingService;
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
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web 前台商城 REST JSON 接口（{@code /api/shop/**}）全链路端到端集成测试。
 * <p>覆盖：全局初始化与首页 5 卡扇形聚合数据、后台管理端与根路径鉴权隔离、购物车 {@code X-Requested-With}
 * 跨站写防护与增删改、免登录游客结算下单与 BCrypt 查单密码加密存储、跨会话防越权提卡校验、
 * 游客查单防爆破限流锁定、凭证提交与取消订单库存回补。</p>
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
    private WebOrderMetaRepository webOrderMetaRepository;

    @Test
    void webStorefrontApiEndToEndCheckoutVaultLookupAndSecurityIsolation() throws Exception {
        // 1. 准备分类、商品、卡密、公告与多链收款地址
        settingService.updateSettings(Map.of(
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

        // 2. 商城公开 API 均可免登录访问，而内部根路径 / 与 /admin 均强制要求管理员鉴权跳转登录页
        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_BOOTSTRAP_SUB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.storeName").value(SettingKeyConstants.DEFAULT_WEB_STORE_NAME))
                .andExpect(jsonPath("$.cartCount").value(0))
                .andExpect(jsonPath("$.pinnedNotice.title").value("购物提示：新品已上架"));

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_HOME_SUB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.heroCards", hasSize(OrderConstants.WEB_HERO_FAN_CARD_COUNT)))
                .andExpect(jsonPath("$.productCards[0].name").value("Muse 10亿Token 成品号"));

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_PRODUCTS_SUB)
                        .param("keyword", "Muse"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productCards[0].name").value("Muse 10亿Token 成品号"));

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + "/products/" + museProd.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.productCard.name").value("Muse 10亿Token 成品号"))
                .andExpect(jsonPath("$.productCard.warranty").value("3天质保"));

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ANNOUNCEMENTS_SUB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.announcements[0].title").value("购物提示：新品已上架"));

        mockMvc.perform(get(SecurityConstants.ROOT_PATH))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));

        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));

        // 3. 购物车 X-Requested-With 跨站写防护与增改查校验
        MockHttpSession buyerSession = new MockHttpSession();
        String addCartBody = objectMapper.writeValueAsString(Map.of(
                "productId", museProd.getId(),
                "quantity", 2
        ));

        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_CART_ADD_SUB)
                        .session(buyerSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addCartBody))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.ok").value(false));

        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_CART_ADD_SUB)
                        .session(buyerSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(addCartBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cartCount").value(2))
                .andExpect(jsonPath("$.cartTotal").value("20.00"));

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_CART_SUB)
                        .session(buyerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cartTotal").value("20.00"));

        String updateCartBody = objectMapper.writeValueAsString(Map.of(
                "productId", museProd.getId(),
                "quantity", 1
        ));
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_CART_UPDATE_SUB)
                        .session(buyerSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateCartBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cartCount").value(1))
                .andExpect(jsonPath("$.cartTotal").value("10.00"));

        // 4. 游客结算下单（选择 USDT:Polygon）
        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_CHECKOUT_SUB)
                        .session(buyerSession)
                        .param("productId", String.valueOf(museProd.getId()))
                        .param("quantity", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payOptions[0].title", containsString("USDT · Polygon")));

        String buyerEmail = "Buyer.Alice@Example.com";
        String rawQueryPass = "MyOrderPass#2026";
        String checkoutBody = objectMapper.writeValueAsString(Map.of(
                "productId", museProd.getId(),
                "quantity", 1,
                "email", buyerEmail,
                "queryPassword", rawQueryPass,
                "buyerNote", "请发最新版本",
                "payOption", OrderConstants.PAY_OPTION_USDT_PREFIX + "Polygon"
        ));

        MvcResult submitResult = mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_CHECKOUT_SUBMIT_SUB)
                        .session(buyerSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(checkoutBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andReturn();

        JsonNode submitJson = objectMapper.readTree(submitResult.getResponse().getContentAsString());
        String orderNo = submitJson.get("orderNo").asText();
        assertThat(orderNo).startsWith(OrderConstants.PREFIX_PRODUCT_ORDER);

        // 验证数据库中查询密码已做 BCrypt 单向哈希且绝非明文，库存已原子预占
        WebOrderMeta meta = webOrderMetaRepository.findByOrderNo(orderNo).orElseThrow();
        assertThat(meta.getEmail()).isEqualTo("buyer.alice@example.com");
        assertThat(meta.getPasswordHash()).startsWith("$2a$").doesNotContain(rawQueryPass);
        assertThat(productService.getAvailableStock(museProd)).isEqualTo(1);

        // 下单会话可直接获取 Polygon 收款地址与订单详情，轻量轮询接口状态为 PENDING_PAYMENT
        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + "/orders/" + orderNo)
                        .session(buyerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authorized").value(true))
                .andExpect(jsonPath("$.usdtAddress").value("0xPolygonTestWalletAddress8888"));

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + "/orders/" + orderNo + "/status")
                        .session(buyerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authorized").value(true))
                .andExpect(jsonPath("$.terminalOrPaid").value(false));

        // 5. 模拟确认收款自动发卡后，原买家会话可提取卡密，而陌生人新会话访问同一接口绝不泄露卡密或金额
        orderService.confirmPayment(orderNo, "0xTxPolygonSuccess001", "链上自动确认");

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + "/orders/" + orderNo)
                        .session(buyerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authorized").value(true))
                .andExpect(content().string(containsString("WEB-CARD-SECRET-001")));

        MockHttpSession strangerSession = new MockHttpSession();
        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + "/orders/" + orderNo)
                        .session(strangerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authorized").value(false))
                .andExpect(content().string(not(containsString("WEB-CARD-SECRET-001"))));

        // 错误查询密码拒绝解锁
        String wrongVerifyBody = objectMapper.writeValueAsString(Map.of(
                "email", buyerEmail,
                "queryPassword", "WrongPassword123"
        ));
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + "/orders/" + orderNo + "/verify")
                        .session(strangerSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(wrongVerifyBody)
                        .with(req -> {
                            req.setRemoteAddr("198.51.100.21");
                            return req;
                        }))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.ok").value(false));

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + "/orders/" + orderNo)
                        .session(strangerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authorized").value(false))
                .andExpect(content().string(not(containsString("WEB-CARD-SECRET-001"))));

        // 正确邮箱与查询密码解锁后即可跨设备提取卡密
        String validVerifyBody = objectMapper.writeValueAsString(Map.of(
                "email", buyerEmail,
                "queryPassword", rawQueryPass
        ));
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + "/orders/" + orderNo + "/verify")
                        .session(strangerSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validVerifyBody)
                        .with(req -> {
                            req.setRemoteAddr("198.51.100.21");
                            return req;
                        }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));

        mockMvc.perform(get(ApiPathConstants.SHOP_API_BASE + "/orders/" + orderNo)
                        .session(strangerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authorized").value(true))
                .andExpect(content().string(containsString("WEB-CARD-SECRET-001")));

        // 6. 游客查单检索与防爆破锁定验证
        MockHttpSession lookupSession = new MockHttpSession();
        String validLookupBody = objectMapper.writeValueAsString(Map.of(
                "email", buyerEmail,
                "queryPassword", rawQueryPass,
                "orderNo", ""
        ));
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ORDER_LOOKUP_SUB)
                        .session(lookupSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validLookupBody)
                        .with(req -> {
                            req.setRemoteAddr("198.51.100.30");
                            return req;
                        }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andExpect(content().string(containsString(orderNo)));

        String bruteForceIp = "203.0.113.99";
        for (int i = 0; i < SecurityConstants.MAX_LOGIN_FAILED_ATTEMPTS; i++) {
            String wrongLookupBody = objectMapper.writeValueAsString(Map.of(
                    "email", buyerEmail,
                    "queryPassword", "wrong-attempt-" + i,
                    "orderNo", ""
            ));
            mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ORDER_LOOKUP_SUB)
                            .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(wrongLookupBody)
                            .with(req -> {
                                req.setRemoteAddr(bruteForceIp);
                                return req;
                            }))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.ok").value(false));
        }
        // 触发锁定后，即便输入正确查询密码也会被拒绝
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_ORDER_LOOKUP_SUB)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validLookupBody)
                        .with(req -> {
                            req.setRemoteAddr(bruteForceIp);
                            return req;
                        }))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.ok").value(false))
                .andExpect(jsonPath("$.message", containsString("次数过多")))
                .andExpect(content().string(not(containsString(orderNo))));

        // 7. 人工转账下单 -> 未授权会话越权提交凭证拦截 -> 买家提交付款凭证 -> 主动取消并释放预占库存
        MockHttpSession manualSession = new MockHttpSession();
        String manualCheckoutBody = objectMapper.writeValueAsString(Map.of(
                "productId", museProd.getId(),
                "quantity", 1,
                "email", "bob@example.com",
                "queryPassword", "BobPass#888",
                "payOption", OrderConstants.PAY_OPTION_MANUAL
        ));
        MvcResult manualRes = mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + ApiPathConstants.SHOP_CHECKOUT_SUBMIT_SUB)
                        .session(manualSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(manualCheckoutBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true))
                .andReturn();

        String manualOrderNo = objectMapper.readTree(manualRes.getResponse().getContentAsString())
                .get("orderNo").asText();
        assertThat(productService.getAvailableStock(museProd)).isEqualTo(0);

        String proofBody = objectMapper.writeValueAsString(Map.of("proof", "BANK-RECEIPT-778899"));
        // 陌生人未授权会话尝试越权提交凭证应返回 403
        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + "/orders/" + manualOrderNo + "/proof")
                        .session(new MockHttpSession())
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(proofBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + "/orders/" + manualOrderNo + "/proof")
                        .session(manualSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(proofBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));
        assertThat(orderService.getByOrderNo(manualOrderNo).getStatus()).isEqualTo(OrderStatus.PENDING_REVIEW);

        mockMvc.perform(post(ApiPathConstants.SHOP_API_BASE + "/orders/" + manualOrderNo + "/cancel")
                        .session(manualSession)
                        .header(SecurityConstants.HEADER_X_REQUESTED_WITH, SecurityConstants.XML_HTTP_REQUEST_VALUE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok").value(true));
        StoreOrder cancelled = orderService.getByOrderNo(manualOrderNo);
        assertThat(cancelled.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(productService.getAvailableStock(museProd)).isEqualTo(1);
    }
}
