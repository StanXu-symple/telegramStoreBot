package com.tgstore;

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
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Web 前台商城全链路端到端集成测试。
 * <p>覆盖：公开页面流金主题渲染、后台管理端鉴权隔离、购物车 CSRF 防护与增删改、
 * 免登录游客下单与 BCrypt 查单密码加密存储、跨会话防越权提卡校验、游客查单防爆破限流、
 * 凭证提交与取消订单库存回补。</p>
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
    void webStorefrontEndToEndCheckoutVaultLookupAndSecurityIsolation() throws Exception {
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

        // 2. 公开页面均可免登录访问并正常渲染流金主题，而 /admin 依然强制跳转登录页
        mockMvc.perform(get(ApiPathConstants.SHOP_HOME))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("gilt-tokens")))
                .andExpect(content().string(containsString("挑选你的会员卡")))
                .andExpect(content().string(containsString("Muse 10亿Token 成品号")))
                .andExpect(content().string(containsString("gtNoticeModal")));

        mockMvc.perform(get(ApiPathConstants.SHOP_PRODUCTS).param("keyword", "Muse"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Muse 10亿Token 成品号")));

        mockMvc.perform(get("/products/" + museProd.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("下单前确认书")));

        mockMvc.perform(get(ApiPathConstants.SHOP_ANNOUNCEMENTS))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("购物提示：新品已上架")));

        mockMvc.perform(get(ApiPathConstants.SHOP_ABOUT))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("购买须知与售后服务")));

        mockMvc.perform(get(ApiPathConstants.ADMIN_BASE))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));

        // 3. 购物车 CSRF 保护与增改查校验
        MockHttpSession buyerSession = new MockHttpSession();
        mockMvc.perform(post(ApiPathConstants.SHOP_CART_ADD)
                        .session(buyerSession)
                        .param("productId", String.valueOf(museProd.getId()))
                        .param("quantity", "2"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post(ApiPathConstants.SHOP_CART_ADD)
                        .session(buyerSession)
                        .param("productId", String.valueOf(museProd.getId()))
                        .param("quantity", "2")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl(ApiPathConstants.SHOP_CART));

        mockMvc.perform(get(ApiPathConstants.SHOP_CART).session(buyerSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("20.00")));

        // 4. 游客结算下单（选择 USDT:Polygon）
        mockMvc.perform(get(ApiPathConstants.SHOP_CHECKOUT)
                        .session(buyerSession)
                        .param("productId", String.valueOf(museProd.getId()))
                        .param("quantity", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("USDT · Polygon")));

        String buyerEmail = "Buyer.Alice@Example.com";
        String rawQueryPass = "MyOrderPass#2026";
        MvcResult submitResult = mockMvc.perform(post(ApiPathConstants.SHOP_CHECKOUT_SUBMIT)
                        .session(buyerSession)
                        .param("productId", String.valueOf(museProd.getId()))
                        .param("quantity", "1")
                        .param("email", buyerEmail)
                        .param("queryPassword", rawQueryPass)
                        .param("buyerNote", "请发最新版本")
                        .param("payOption", OrderConstants.PAY_OPTION_USDT_PREFIX + "Polygon")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        String redirectTarget = submitResult.getResponse().getRedirectedUrl();
        assertThat(redirectTarget).startsWith("/orders/ORD");
        String orderNo = redirectTarget.substring("/orders/".length());

        // 验证数据库中查询密码已做 BCrypt 单向哈希且绝非明文，库存已原子预占
        WebOrderMeta meta = webOrderMetaRepository.findByOrderNo(orderNo).orElseThrow();
        assertThat(meta.getEmail()).isEqualTo("buyer.alice@example.com");
        assertThat(meta.getPasswordHash()).startsWith("$2a$").doesNotContain(rawQueryPass);
        assertThat(productService.getAvailableStock(museProd)).isEqualTo(1);

        // 下单会话可直接看到 Polygon 收款地址与精确 USDT 金额，轮询接口状态为 PENDING_PAYMENT
        mockMvc.perform(get("/orders/" + orderNo).session(buyerSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("0xPolygonTestWalletAddress8888")));

        mockMvc.perform(get("/orders/" + orderNo + "/status").session(buyerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authorized").value(true))
                .andExpect(jsonPath("$.terminalOrPaid").value(false));

        // 5. 模拟确认收款自动发卡后，原买家会话可提取卡密，而陌生人新会话访问同一 URL 绝不泄露卡密
        orderService.confirmPayment(orderNo, "0xTxPolygonSuccess001", "链上自动确认");

        mockMvc.perform(get("/orders/" + orderNo).session(buyerSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("WEB-CARD-SECRET-001")));

        MockHttpSession strangerSession = new MockHttpSession();
        mockMvc.perform(get("/orders/" + orderNo).session(strangerSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("验证订单查询密码")))
                .andExpect(content().string(not(containsString("WEB-CARD-SECRET-001"))));

        // 错误查询密码拒绝解锁
        mockMvc.perform(post("/orders/" + orderNo + "/verify")
                        .session(strangerSession)
                        .param("email", buyerEmail)
                        .param("queryPassword", "WrongPassword123")
                        .with(csrf())
                        .with(req -> {
                            req.setRemoteAddr("198.51.100.21");
                            return req;
                        }))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/orders/" + orderNo).session(strangerSession))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("WEB-CARD-SECRET-001"))));

        // 正确邮箱与查询密码解锁后即可跨设备提取卡密
        mockMvc.perform(post("/orders/" + orderNo + "/verify")
                        .session(strangerSession)
                        .param("email", buyerEmail)
                        .param("queryPassword", rawQueryPass)
                        .with(csrf())
                        .with(req -> {
                            req.setRemoteAddr("198.51.100.21");
                            return req;
                        }))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(get("/orders/" + orderNo).session(strangerSession))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("WEB-CARD-SECRET-001")));

        // 6. 游客查单页检索与防爆破锁定验证
        MockHttpSession lookupSession = new MockHttpSession();
        mockMvc.perform(post(ApiPathConstants.SHOP_ORDER_LOOKUP)
                        .session(lookupSession)
                        .param("email", buyerEmail)
                        .param("queryPassword", rawQueryPass)
                        .with(csrf())
                        .with(req -> {
                            req.setRemoteAddr("198.51.100.30");
                            return req;
                        }))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(orderNo)));

        String bruteForceIp = "203.0.113.99";
        for (int i = 0; i < SecurityConstants.MAX_LOGIN_FAILED_ATTEMPTS; i++) {
            mockMvc.perform(post(ApiPathConstants.SHOP_ORDER_LOOKUP)
                            .param("email", buyerEmail)
                            .param("queryPassword", "wrong-attempt-" + i)
                            .with(csrf())
                            .with(req -> {
                                req.setRemoteAddr(bruteForceIp);
                                return req;
                            }))
                    .andExpect(status().isOk());
        }
        // 触发锁定后，即便输入正确查询密码也会被拒绝
        mockMvc.perform(post(ApiPathConstants.SHOP_ORDER_LOOKUP)
                        .param("email", buyerEmail)
                        .param("queryPassword", rawQueryPass)
                        .with(csrf())
                        .with(req -> {
                            req.setRemoteAddr(bruteForceIp);
                            return req;
                        }))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("次数过多")))
                .andExpect(content().string(not(containsString(orderNo))));

        // 7. 人工转账下单 -> 提交付款凭证 -> 买家主动取消并释放预占库存
        MockHttpSession manualSession = new MockHttpSession();
        MvcResult manualRes = mockMvc.perform(post(ApiPathConstants.SHOP_CHECKOUT_SUBMIT)
                        .session(manualSession)
                        .param("productId", String.valueOf(museProd.getId()))
                        .param("quantity", "1")
                        .param("email", "bob@example.com")
                        .param("queryPassword", "BobPass#888")
                        .param("payOption", OrderConstants.PAY_OPTION_MANUAL)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        String manualOrderNo = manualRes.getResponse().getRedirectedUrl().substring("/orders/".length());
        assertThat(productService.getAvailableStock(museProd)).isEqualTo(0);

        mockMvc.perform(post("/orders/" + manualOrderNo + "/proof")
                        .session(manualSession)
                        .param("proof", "BANK-RECEIPT-778899")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());
        assertThat(orderService.getByOrderNo(manualOrderNo).getStatus()).isEqualTo(OrderStatus.PENDING_REVIEW);

        mockMvc.perform(post("/orders/" + manualOrderNo + "/cancel")
                        .session(manualSession)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection());
        StoreOrder cancelled = orderService.getByOrderNo(manualOrderNo);
        assertThat(cancelled.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        assertThat(productService.getAvailableStock(museProd)).isEqualTo(1);
    }
}
