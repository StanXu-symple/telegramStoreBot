package com.tgstore.controller.shop;

import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.SecurityConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.constant.ShopViewConstants;
import com.tgstore.constant.TelegramCommandConstants;
import com.tgstore.model.entity.Announcement;
import com.tgstore.model.entity.BalanceLog;
import com.tgstore.model.entity.Category;
import com.tgstore.model.entity.GiftCard;
import com.tgstore.model.entity.ProductDetail;
import com.tgstore.model.entity.ResellerApiKey;
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.entity.SupportTicket;
import com.tgstore.model.entity.SupportTicketReply;
import com.tgstore.model.entity.TgUser;
import com.tgstore.model.entity.WebAccount;
import com.tgstore.model.entity.WebLoginLog;
import com.tgstore.model.entity.WebOrderMeta;
import com.tgstore.model.enums.AnnouncementType;
import com.tgstore.model.enums.EmailCodePurpose;
import com.tgstore.model.enums.OrderStatus;
import com.tgstore.model.enums.OrderType;
import com.tgstore.model.enums.PaymentMethod;
import com.tgstore.model.enums.UsdtNetwork;
import com.tgstore.service.AnnouncementService;
import com.tgstore.service.GiftCardService;
import com.tgstore.service.LanguageService;
import com.tgstore.service.LoginAttemptService;
import com.tgstore.service.MembershipService;
import com.tgstore.service.OrderService;
import com.tgstore.service.PaymentStubService;
import com.tgstore.service.ProductService;
import com.tgstore.service.ReferralService;
import com.tgstore.service.ResellerApiService;
import com.tgstore.service.SupportContactService;
import com.tgstore.service.SystemSettingService;
import com.tgstore.service.TelegramTextUtil;
import com.tgstore.service.TgUserService;
import com.tgstore.service.TicketService;
import com.tgstore.service.WebAccountService;
import com.tgstore.service.WebCaptchaService;
import com.tgstore.service.WebMailService;
import com.tgstore.service.WebStoreService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Web 前台商城独立 REST JSON 接口控制器（供 Vue 3 单页商城前端调用）。
 * <p>严格执行「游客仅可浏览预览、会员登录方可加购下单与进入个人中心」边界：
 * 所有购物车、结算、订单与个人中心接口均强制校验会话内的已登录会员身份，未登录统一返回 HTTP 401。</p>
 */
@RestController
@RequestMapping(ApiPathConstants.SHOP_API_BASE)
public class ShopApiController {

    private static final DateTimeFormatter DATE_TIME_FMT =
            DateTimeFormatter.ofPattern(OrderConstants.DISPLAY_TIME_PATTERN);
    private static final DateTimeFormatter DATE_SHORT_FMT =
            DateTimeFormatter.ofPattern(ShopViewConstants.DATE_SHORT_PATTERN);

    private final ProductService productService;
    private final OrderService orderService;
    private final AnnouncementService announcementService;
    private final SystemSettingService settingService;
    private final WebStoreService webStoreService;
    private final WebAccountService webAccountService;
    private final WebCaptchaService webCaptchaService;
    private final WebMailService webMailService;
    private final TgUserService tgUserService;
    private final MembershipService membershipService;
    private final ReferralService referralService;
    private final GiftCardService giftCardService;
    private final ResellerApiService resellerApiService;
    private final TicketService ticketService;
    private final LanguageService languageService;
    private final SupportContactService supportContactService;

    public ShopApiController(ProductService productService,
                             OrderService orderService,
                             AnnouncementService announcementService,
                             SystemSettingService settingService,
                             WebStoreService webStoreService,
                             WebAccountService webAccountService,
                             WebCaptchaService webCaptchaService,
                             WebMailService webMailService,
                             TgUserService tgUserService,
                             MembershipService membershipService,
                             ReferralService referralService,
                             GiftCardService giftCardService,
                             ResellerApiService resellerApiService,
                             TicketService ticketService,
                             LanguageService languageService,
                             SupportContactService supportContactService) {
        this.productService = productService;
        this.orderService = orderService;
        this.announcementService = announcementService;
        this.settingService = settingService;
        this.webStoreService = webStoreService;
        this.webAccountService = webAccountService;
        this.webCaptchaService = webCaptchaService;
        this.webMailService = webMailService;
        this.tgUserService = tgUserService;
        this.membershipService = membershipService;
        this.referralService = referralService;
        this.giftCardService = giftCardService;
        this.resellerApiService = resellerApiService;
        this.ticketService = ticketService;
        this.languageService = languageService;
        this.supportContactService = supportContactService;
    }

    // ==================== 1. 公开预览接口（游客免登可读） ====================

    /**
     * 获取商城全局初始化配置、可选邮箱后缀、SMTP 开关状态以及当前已登录会员快照。
     *
     * @param request HTTP 请求
     * @return 全局初始化响应 DTO
     */
    @GetMapping(ApiPathConstants.SHOP_BOOTSTRAP_SUB)
    public BootstrapDto bootstrap(HttpServletRequest request) {
        String storeName = settingService.get(SettingKeyConstants.WEB_STORE_NAME, SettingKeyConstants.DEFAULT_WEB_STORE_NAME);
        String storeCurrency = settingService.get(SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY);
        String currencySymbol = webStoreService.resolveCurrencySymbol(storeCurrency);
        String botLink = resolveBotLink();
        String supportContact = supportContactService.buildWebSupportSummary();
        String supportNote = supportContactService.getWebSupportNote();
        List<SupportContactService.WebSupportChannelView> supportChannels =
                supportContactService.listActiveWebChannels();
        String announceChannel = settingService.getRaw(SettingKeyConstants.BOT_ANNOUNCE_CHANNEL).trim();
        String helpMessage = settingService.get(SettingKeyConstants.BOT_HELP_MESSAGE, SettingKeyConstants.DEFAULT_HELP_MESSAGE);
        List<Announcement> visible = announcementService.listVisibleAnnouncements();
        AnnouncementDto pinnedNotice = visible.isEmpty() ? null : toAnnouncementDto(visible.get(0));

        HttpSession session = request.getSession(false);
        Optional<WebAccount> currentAccount = resolveOptionalAccount(session);
        int cartCount = currentAccount.isPresent() ? calculateCartCount(session) : 0;
        WebCaptchaService.CaptchaPublicConfig captchaConfig = webCaptchaService.getPublicConfig();

        return new BootstrapDto(
                storeName,
                storeCurrency,
                currencySymbol,
                botLink,
                supportContact,
                supportNote,
                supportChannels,
                announceChannel,
                helpMessage,
                cartCount,
                pinnedNotice,
                settingService.isTestModeEnabled(),
                webMailService.isEmailVerificationEnabled(),
                captchaConfig.mode(),
                captchaConfig.turnstileSiteKey(),
                ShopViewConstants.EMAIL_COMMON_SUFFIXES,
                currentAccount.map(this::toMemberSummaryDto).orElse(null)
        );
    }

    /**
     * 签发自托管流金 SHA-256 工作量证明（PoW）人机验证挑战。
     *
     * @param request HTTP 请求（用于绑定真实客户端 IP 与动态风险难度）
     * @return PoW 挑战参数与服务端签名
     */
    @GetMapping(ApiPathConstants.SHOP_CAPTCHA_CHALLENGE_SUB)
    public WebCaptchaService.PowChallengeDto captchaChallenge(HttpServletRequest request) {
        return webCaptchaService.createPowChallenge(LoginAttemptService.resolveClientIp(request));
    }

    /**
     * 公开获取已启用售后客服渠道的二维码图片（仅限渠道开启且文件存在时返回，关闭后立即返回 404）。
     *
     * @param channel 渠道编码（qq / wechat / telegram）
     * @return 二维码图片二进制流或 404
     */
    @GetMapping(ApiPathConstants.SHOP_SUPPORT_QRCODE_SUB)
    public ResponseEntity<byte[]> supportQrCode(@PathVariable String channel) {
        return supportContactService.loadActiveQrCodeForPublic(channel)
                .map(qr -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(qr.contentType()))
                        .header(ShopViewConstants.HEADER_CACHE_CONTROL, ShopViewConstants.CACHE_CONTROL_QRCODE)
                        .body(qr.bytes()))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    /**
     * 获取商城首页聚合数据（Hero 5 张扇形金属卡、分类胶囊、精选商品与最新动态）。
     */
    @GetMapping(ApiPathConstants.SHOP_HOME_SUB)
    public HomeResponseDto home(@RequestParam(required = false) Long categoryId) {
        List<CategoryDto> categories = buildCategoryDtos();
        List<WebStoreService.ProductCardView> allCards = webStoreService.listCatalogCards(null, null, null);
        List<WebStoreService.ProductCardView> displayCards;
        if (categoryId != null) {
            displayCards = webStoreService.listCatalogCards(categoryId, null, null);
        } else if (allCards.size() > OrderConstants.WEB_HOME_CATALOG_LIMIT) {
            displayCards = allCards.subList(0, OrderConstants.WEB_HOME_CATALOG_LIMIT);
        } else {
            displayCards = allCards;
        }

        List<Announcement> visible = announcementService.listVisibleAnnouncements();
        List<AnnouncementDto> latestNews = visible.stream()
                .limit(OrderConstants.WEB_HOME_ANNOUNCEMENT_LIMIT)
                .map(this::toAnnouncementDto)
                .toList();
        AnnouncementDto pinned = visible.isEmpty() ? null : toAnnouncementDto(visible.get(0));

        return new HomeResponseDto(
                categories,
                allCards.size(),
                webStoreService.buildHeroFanCards(allCards),
                displayCards.stream().map(this::toProductCardDto).toList(),
                latestNews,
                pinned
        );
    }

    /**
     * 获取商品中心列表数据（支持分类、关键词、交付方式组合过滤）。
     */
    @GetMapping(ApiPathConstants.SHOP_PRODUCTS_SUB)
    public CatalogResponseDto products(@RequestParam(required = false) Long categoryId,
                                       @RequestParam(required = false) String keyword,
                                       @RequestParam(required = false) String delivery) {
        List<CategoryDto> categories = buildCategoryDtos();
        int totalCount = webStoreService.listCatalogCards(null, null, null).size();
        List<ProductCardDto> filtered = webStoreService.listCatalogCards(categoryId, keyword, delivery)
                .stream()
                .map(this::toProductCardDto)
                .toList();
        return new CatalogResponseDto(categories, totalCount, filtered);
    }

    /**
     * 获取单个在售商品详情及同类推荐商品（游客可浏览详情预览，购买与加购需登录）。
     */
    @GetMapping(ApiPathConstants.SHOP_PRODUCT_DETAIL_SUB)
    public ProductDetailResponseDto productDetail(@PathVariable Long id) {
        WebStoreService.ProductCardView card = webStoreService.getProductCard(id);
        List<ProductCardDto> related = webStoreService.listRelatedCards(
                        card.product(), ShopViewConstants.RELATED_PRODUCT_LIMIT)
                .stream()
                .map(this::toProductCardDto)
                .toList();
        return new ProductDetailResponseDto(toProductCardDto(card), related);
    }

    /**
     * 获取公开可见的商城公告列表（支持按公告类型过滤）。
     */
    @GetMapping(ApiPathConstants.SHOP_ANNOUNCEMENTS_SUB)
    public AnnouncementsResponseDto announcements(@RequestParam(required = false) AnnouncementType type) {
        List<Announcement> visible = announcementService.listVisibleAnnouncements();
        List<AnnouncementDto> items = visible.stream()
                .filter(a -> type == null || a.getType() == type)
                .map(this::toAnnouncementDto)
                .toList();
        List<AnnouncementTypeDto> types = new ArrayList<>();
        for (AnnouncementType t : AnnouncementType.values()) {
            types.add(new AnnouncementTypeDto(t.name(), t.getLabel()));
        }
        return new AnnouncementsResponseDto(types, items);
    }

    // ==================== 2. 会员认证接口（注册 / 登录 / 找回密码 / 退出） ====================

    /**
     * 发送注册或找回密码 6 位邮箱验证码（仅在后台启用 SMTP 时可用，强制校验双模人机验证与反 AI 蜜罐）。
     */
    @PostMapping(ApiPathConstants.SHOP_AUTH_SEND_CODE_SUB)
    public Map<String, Object> sendEmailCode(@RequestBody SendCodeRequest req, HttpServletRequest request) {
        requireAjaxHeader(request);
        if (req == null || req.purpose() == null) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_EMAIL_INVALID);
        }
        String clientIp = LoginAttemptService.resolveClientIp(request);
        webCaptchaService.verifyHumanCheck(req.captchaToken(), req.honeypot(), clientIp);
        EmailCodePurpose purpose = EmailCodePurpose.valueOf(req.purpose().trim().toUpperCase(Locale.ROOT));
        webMailService.sendVerificationCode(req.email(), purpose, clientIp);
        return Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_MESSAGE, MessageConstants.FLASH_WEB_EMAIL_CODE_SENT
        );
    }

    /**
     * 注册新会员并自动建立登录会话（强制校验双模人机验证与反 AI 蜜罐，轮换 Session ID 防止会话固定攻击）。
     */
    @PostMapping(ApiPathConstants.SHOP_AUTH_REGISTER_SUB)
    public Map<String, Object> register(@RequestBody AuthRegisterRequest req, HttpServletRequest request) {
        requireAjaxHeader(request);
        if (req == null) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_EMAIL_INVALID);
        }
        String clientIp = LoginAttemptService.resolveClientIp(request);
        webCaptchaService.verifyHumanCheck(req.captchaToken(), req.honeypot(), clientIp);
        String userAgent = request.getHeader(HttpHeaders.USER_AGENT);
        WebAccount account = webAccountService.register(
                req.email(), req.password(), req.emailCode(), req.inviteCode(), clientIp, userAgent);

        HttpSession session = establishAuthenticatedSession(request, account.getId());
        String storeName = settingService.get(SettingKeyConstants.WEB_STORE_NAME, SettingKeyConstants.DEFAULT_WEB_STORE_NAME);
        return Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_MESSAGE, MessageConstants.FLASH_WEB_REGISTER_SUCCESS + storeName,
                ShopViewConstants.JSON_USER, toMemberSummaryDto(account),
                ShopViewConstants.ATTR_CART_COUNT, calculateCartCount(session)
        );
    }

    /**
     * 会员邮箱与密码登录并轮换安全会话（强制校验双模人机验证与反 AI 蜜罐）。
     */
    @PostMapping(ApiPathConstants.SHOP_AUTH_LOGIN_SUB)
    public Map<String, Object> login(@RequestBody AuthLoginRequest req, HttpServletRequest request) {
        requireAjaxHeader(request);
        if (req == null) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_LOGIN_INVALID_CREDENTIALS);
        }
        String clientIp = LoginAttemptService.resolveClientIp(request);
        webCaptchaService.verifyHumanCheck(req.captchaToken(), req.honeypot(), clientIp);
        String userAgent = request.getHeader(HttpHeaders.USER_AGENT);
        WebAccount account = webAccountService.login(req.email(), req.password(), clientIp, userAgent);

        HttpSession session = establishAuthenticatedSession(request, account.getId());
        return Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_MESSAGE, MessageConstants.FLASH_WEB_LOGIN_SUCCESS,
                ShopViewConstants.JSON_USER, toMemberSummaryDto(account),
                ShopViewConstants.ATTR_CART_COUNT, calculateCartCount(session)
        );
    }

    /**
     * 会员退出当前登录会话。
     */
    @PostMapping(ApiPathConstants.SHOP_AUTH_LOGOUT_SUB)
    public Map<String, Object> logout(HttpServletRequest request) {
        requireAjaxHeader(request);
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.removeAttribute(ShopViewConstants.SESSION_WEB_ACCOUNT_ID);
            session.removeAttribute(ShopViewConstants.SESSION_CART_MAP);
        }
        return Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_MESSAGE, MessageConstants.FLASH_WEB_LOGOUT_SUCCESS
        );
    }

    /**
     * 通过邮箱验证码重置忘记的登录密码（强制校验双模人机验证与反 AI 蜜罐）。
     */
    @PostMapping(ApiPathConstants.SHOP_AUTH_FORGOT_SUB)
    public Map<String, Object> forgotPassword(@RequestBody AuthForgotRequest req, HttpServletRequest request) {
        requireAjaxHeader(request);
        if (req == null) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_EMAIL_INVALID);
        }
        String clientIp = LoginAttemptService.resolveClientIp(request);
        webCaptchaService.verifyHumanCheck(req.captchaToken(), req.honeypot(), clientIp);
        webAccountService.resetPasswordByEmailCode(req.email(), req.emailCode(), req.newPassword(), clientIp);
        return Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_MESSAGE, MessageConstants.FLASH_WEB_PASSWORD_RESET_SUCCESS
        );
    }

    // ==================== 3. 会员购物车、结算与订单接口（未登录一律 401） ====================

    /**
     * 获取已登录会员购物车明细。
     */
    @GetMapping(ApiPathConstants.SHOP_CART_SUB)
    public CartResponseDto getCart(HttpServletRequest request) {
        requireLoggedInAccount(request);
        return buildCartResponse(request.getSession(true));
    }

    /**
     * 已登录会员将商品加入购物车。
     */
    @PostMapping(ApiPathConstants.SHOP_CART_ADD_SUB)
    public CartResponseDto addToCart(@RequestBody CartMutationRequest req, HttpServletRequest request) {
        requireAjaxHeader(request);
        requireLoggedInAccount(request);
        if (req == null || req.productId() == null) {
            throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_NOT_EXIST);
        }
        WebStoreService.ProductCardView card = webStoreService.getProductCard(req.productId());
        if (!card.inStock()) {
            throw new IllegalStateException(MessageConstants.ERR_STOCK_INSUFFICIENT_PREFIX + 0);
        }
        HttpSession session = request.getSession(true);
        Map<Long, Integer> cartMap = getOrCreateCartMap(session);
        if (!cartMap.containsKey(req.productId()) && cartMap.size() >= OrderConstants.WEB_CART_MAX_ITEMS) {
            throw new IllegalStateException(MessageConstants.ERR_WEB_CART_LIMIT_EXCEEDED);
        }
        int current = cartMap.getOrDefault(req.productId(), 0);
        int delta = (req.quantity() == null || req.quantity() < 1) ? card.product().getMinQuantity() : req.quantity();
        int merged = webStoreService.clampQuantity(card.product(), card.availableStock(), current + delta);
        cartMap.put(req.productId(), merged);
        return buildCartResponse(session);
    }

    /**
     * 已登录会员更新购物车商品数量。
     */
    @PostMapping(ApiPathConstants.SHOP_CART_UPDATE_SUB)
    public CartResponseDto updateCart(@RequestBody CartMutationRequest req, HttpServletRequest request) {
        requireAjaxHeader(request);
        requireLoggedInAccount(request);
        if (req == null || req.productId() == null) {
            throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_NOT_EXIST);
        }
        HttpSession session = request.getSession(true);
        Map<Long, Integer> cartMap = getOrCreateCartMap(session);
        if (req.quantity() == null || req.quantity() <= 0) {
            cartMap.remove(req.productId());
            return buildCartResponse(session);
        }
        WebStoreService.ProductCardView card = webStoreService.getProductCard(req.productId());
        int clamped = webStoreService.clampQuantity(card.product(), card.availableStock(), req.quantity());
        cartMap.put(req.productId(), clamped);
        return buildCartResponse(session);
    }

    /**
     * 已登录会员从购物车移除单项商品。
     */
    @PostMapping(ApiPathConstants.SHOP_CART_REMOVE_SUB)
    public CartResponseDto removeFromCart(@RequestBody CartMutationRequest req, HttpServletRequest request) {
        requireAjaxHeader(request);
        requireLoggedInAccount(request);
        HttpSession session = request.getSession(true);
        if (req != null && req.productId() != null) {
            getOrCreateCartMap(session).remove(req.productId());
        }
        return buildCartResponse(session);
    }

    /**
     * 已登录会员清空购物车。
     */
    @PostMapping(ApiPathConstants.SHOP_CART_CLEAR_SUB)
    public CartResponseDto clearCart(HttpServletRequest request) {
        requireAjaxHeader(request);
        requireLoggedInAccount(request);
        HttpSession session = request.getSession(true);
        getOrCreateCartMap(session).clear();
        return buildCartResponse(session);
    }

    /**
     * 获取已登录会员订单结算预览数据（含钱包余额与优先余额抵扣支付选项）。
     */
    @GetMapping(ApiPathConstants.SHOP_CHECKOUT_SUB)
    public CheckoutPreviewDto checkoutPreview(@RequestParam(required = false) Long productId,
                                              @RequestParam(required = false) Integer quantity,
                                              HttpServletRequest request) {
        WebAccount account = requireLoggedInAccount(request);
        HttpSession session = request.getSession(true);

        Long targetProductId = productId;
        Integer targetQty = quantity;
        if (targetProductId == null) {
            List<WebStoreService.CartItemView> items = webStoreService.resolveCartItems(getOrCreateCartMap(session));
            if (items.isEmpty()) {
                throw new IllegalStateException(MessageConstants.ERR_WEB_CART_EMPTY);
            }
            targetProductId = items.get(0).card().product().getId();
            targetQty = items.get(0).quantity();
        }
        WebStoreService.ProductCardView card = webStoreService.getProductCard(targetProductId);
        if (!card.inStock()) {
            throw new IllegalStateException(MessageConstants.ERR_STOCK_INSUFFICIENT_PREFIX + 0);
        }
        int finalQty = webStoreService.clampQuantity(card.product(), card.availableStock(), targetQty);
        BigDecimal subtotal = card.product().getPrice()
                .multiply(BigDecimal.valueOf(finalQty))
                .setScale(2, RoundingMode.HALF_UP);

        TgUser tgUser = tgUserService.getById(account.getTgUserId());
        BigDecimal balance = tgUser.getBalance() == null
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : tgUser.getBalance().setScale(2, RoundingMode.HALF_UP);
        String storeCurrency = settingService.get(SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY);
        String currencySymbol = webStoreService.resolveCurrencySymbol(storeCurrency);
        boolean balancePayEnabled = settingService.isPaymentMethodEnabled(PaymentMethod.BALANCE, false);

        List<WebStoreService.WebPayOption> payOptions =
                webStoreService.buildMemberPayOptions(subtotal, balance, currencySymbol);
        String defaultPayOption = payOptions.isEmpty() ? SettingKeyConstants.EMPTY : payOptions.get(0).code();

        return new CheckoutPreviewDto(
                toProductCardDto(card),
                finalQty,
                subtotal.toPlainString(),
                balance.toPlainString(),
                balancePayEnabled,
                balancePayEnabled && balance.compareTo(subtotal) >= 0,
                payOptions,
                defaultPayOption,
                account.getEmail()
        );
    }

    /**
     * 已登录会员提交商品结算下单（支持余额即时扣款自动发卡或创建外部支付单）。
     */
    @PostMapping(ApiPathConstants.SHOP_CHECKOUT_SUBMIT_SUB)
    public Map<String, Object> submitCheckout(@RequestBody CheckoutSubmitRequest req, HttpServletRequest request) {
        requireAjaxHeader(request);
        WebAccount account = requireLoggedInAccount(request);
        if (req == null || req.productId() == null) {
            throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_NOT_EXIST);
        }
        int safeQty = (req.quantity() == null || req.quantity() < 1) ? 1 : req.quantity();
        StoreOrder created = webStoreService.createMemberProductOrder(
                account, req.productId(), safeQty, req.buyerNote(), req.payOption());

        HttpSession session = request.getSession(true);
        getOrCreateCartMap(session).remove(req.productId());

        return Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_ORDER_NO, created.getOrderNo(),
                ShopViewConstants.JSON_STATUS, created.getStatus().name(),
                ShopViewConstants.JSON_COMPLETED, created.getStatus() == OrderStatus.COMPLETED,
                ShopViewConstants.JSON_USER, toMemberSummaryDto(account),
                ShopViewConstants.JSON_MESSAGE, MessageConstants.FLASH_WEB_ORDER_CREATED
        );
    }

    /**
     * 获取当前登录会员名下的订单收银与提卡详情（支持商品订单与余额充值订单，严禁跨账号越权查看）。
     */
    @GetMapping(ApiPathConstants.SHOP_ORDER_DETAIL_SUB)
    public ResponseEntity<?> orderDetail(@PathVariable String orderNo, HttpServletRequest request) {
        WebAccount account = requireLoggedInAccount(request);
        StoreOrder order;
        try {
            order = orderService.getByOrderNo(orderNo);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                    ShopViewConstants.JSON_OK, false,
                    ShopViewConstants.JSON_MESSAGE, MessageConstants.ERR_ORDER_NOT_FOUND + orderNo
            ));
        }

        if (!order.getTgUserId().equals(account.getTgUserId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    ShopViewConstants.JSON_OK, false,
                    ShopViewConstants.JSON_MESSAGE, MessageConstants.ERR_ORDER_NO_PERMISSION
            ));
        }

        WebOrderMeta meta = webStoreService.findOrderMeta(order.getId()).orElse(null);
        UsdtNetwork usdtNetwork = webStoreService.resolveOrderUsdtNetwork(order);
        long remainingSeconds = 0L;
        if (order.getStatus() == OrderStatus.PENDING_PAYMENT && order.getExpiresAt() != null) {
            remainingSeconds = Math.max(0L, Duration.between(LocalDateTime.now(), order.getExpiresAt()).getSeconds());
        }

        return ResponseEntity.ok(new OrderDetailResponseDto(
                true,
                order.getOrderNo(),
                toOrderPublicDto(order, meta),
                usdtNetwork.getCode(),
                webStoreService.resolveOrderUsdtAddress(order),
                settingService.get(SettingKeyConstants.PAY_USDT_NOTE, SettingKeyConstants.DEFAULT_USDT_NOTE),
                settingService.get(SettingKeyConstants.PAY_MANUAL_INSTRUCTIONS, SettingKeyConstants.DEFAULT_MANUAL_INSTRUCTIONS),
                remainingSeconds,
                settingService.isTestModeEnabled()
        ));
    }

    /**
     * 会员为本人待支付订单提交付款凭证或链上 TxHash。
     */
    @PostMapping(ApiPathConstants.SHOP_ORDER_PROOF_SUB)
    public Map<String, Object> submitProof(@PathVariable String orderNo,
                                           @RequestBody OrderProofRequest req,
                                           HttpServletRequest request) {
        requireAjaxHeader(request);
        WebAccount account = requireLoggedInAccount(request);
        StoreOrder owned = webStoreService.getMemberOwnedOrder(account, orderNo);
        orderService.submitPaymentProof(owned.getOrderNo(), account.getTgUserId(), req == null ? null : req.proof());
        return Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_MESSAGE, MessageConstants.FLASH_WEB_PROOF_SUBMITTED
        );
    }

    /**
     * 会员主动取消本人名下未支付订单并释放预占库存。
     */
    @PostMapping(ApiPathConstants.SHOP_ORDER_CANCEL_SUB)
    public Map<String, Object> cancelOrder(@PathVariable String orderNo, HttpServletRequest request) {
        requireAjaxHeader(request);
        WebAccount account = requireLoggedInAccount(request);
        StoreOrder owned = webStoreService.getMemberOwnedOrder(account, orderNo);
        orderService.cancelOrderByUser(owned.getOrderNo(), account.getTgUserId());
        return Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_MESSAGE, MessageConstants.FLASH_WEB_ORDER_CANCELLED
        );
    }

    /**
     * 测试模式下一键触发本人测试订单挡板模拟支付到账。
     */
    @PostMapping(ApiPathConstants.SHOP_ORDER_TEST_SIMULATE_SUB)
    public ResponseEntity<Map<String, Object>> simulateTestOrder(@PathVariable String orderNo,
                                                                 HttpServletRequest request) {
        requireAjaxHeader(request);
        WebAccount account = requireLoggedInAccount(request);
        StoreOrder owned = webStoreService.getMemberOwnedOrder(account, orderNo);
        PaymentStubService.StubResult result = webStoreService.simulateWebTestOrder(owned.getOrderNo());
        String msg = String.format(MessageConstants.FLASH_STUB_SIMULATED_FMT, result.message(), result.httpStatus());
        return ResponseEntity.status(result.ok() ? HttpStatus.OK : HttpStatus.BAD_REQUEST).body(Map.of(
                ShopViewConstants.JSON_OK, result.ok(),
                ShopViewConstants.JSON_MESSAGE, msg,
                ShopViewConstants.JSON_USER, toMemberSummaryDto(account)
        ));
    }

    /**
     * 待支付收银台前端轻量轮询订单状态接口（仅限订单所属会员本人，不返回卡密明文）。
     */
    @GetMapping(ApiPathConstants.SHOP_ORDER_STATUS_SUB)
    public Map<String, Object> orderStatus(@PathVariable String orderNo, HttpServletRequest request) {
        WebAccount account = requireLoggedInAccount(request);
        try {
            StoreOrder order = orderService.getByOrderNo(orderNo);
            if (!order.getTgUserId().equals(account.getTgUserId())) {
                return Map.of(ShopViewConstants.JSON_AUTHORIZED, false);
            }
            return Map.of(
                    ShopViewConstants.JSON_AUTHORIZED, true,
                    ShopViewConstants.JSON_STATUS, order.getStatus().name(),
                    ShopViewConstants.JSON_STATUS_LABEL, order.getStatus().getLabel(),
                    ShopViewConstants.JSON_COMPLETED, order.getStatus() == OrderStatus.COMPLETED,
                    ShopViewConstants.JSON_TERMINAL_OR_PAID, order.getStatus() != OrderStatus.PENDING_PAYMENT
            );
        } catch (IllegalArgumentException e) {
            return Map.of(ShopViewConstants.JSON_AUTHORIZED, false);
        }
    }

    // ==================== 4. 个人中心全套接口（/api/shop/me/**） ====================

    /**
     * 个人中心「概览」：返回会员等级、累计消费、钱包余额、订单汇总与最近订单。
     */
    @GetMapping(ApiPathConstants.SHOP_ME_OVERVIEW_SUB)
    public MeOverviewResponseDto meOverview(HttpServletRequest request) {
        WebAccount account = requireLoggedInAccount(request);
        MembershipService.MembershipInfo info = membershipService.membershipInfo(account.getTgUserId());
        List<StoreOrder> recent = orderService.listUserOrders(account.getTgUserId(), 6);
        Map<Long, WebOrderMeta> metaMap = webStoreService.getOrderMetaMap(recent);
        List<OrderPublicDto> recentDtos = recent.stream()
                .map(o -> toOrderPublicDto(o, metaMap.get(o.getId())))
                .toList();

        return new MeOverviewResponseDto(
                toMemberSummaryDto(account),
                info.level().name(),
                info.level().getLabel(),
                info.cumulativeSpend().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                info.amountToNext().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                info.totalOrders(),
                info.pendingPayment(),
                info.waitingDelivery(),
                info.completed(),
                recentDtos
        );
    }

    /**
     * 个人中心「我的订单」：支持切换「普通订单（PRODUCT）」与「余额充值订单（RECHARGE）」，并支持单号与状态筛选。
     */
    @GetMapping(ApiPathConstants.SHOP_ME_ORDERS_SUB)
    public MeOrdersResponseDto meOrders(@RequestParam(defaultValue = "PRODUCT") OrderType orderType,
                                        @RequestParam(required = false) String orderNo,
                                        @RequestParam(required = false) OrderStatus status,
                                        HttpServletRequest request) {
        WebAccount account = requireLoggedInAccount(request);
        List<StoreOrder> allOfType = orderService.listUserOrdersByType(
                account.getTgUserId(), orderType, OrderConstants.WEB_MEMBER_ORDER_LIMIT);

        String keyword = orderNo == null ? SettingKeyConstants.EMPTY : orderNo.trim().toLowerCase(Locale.ROOT);
        List<StoreOrder> filtered = allOfType.stream()
                .filter(o -> keyword.isEmpty() || o.getOrderNo().toLowerCase(Locale.ROOT).contains(keyword))
                .filter(o -> status == null || o.getStatus() == status)
                .toList();

        long pendingCount = filtered.stream()
                .filter(o -> o.getStatus() == OrderStatus.PENDING_PAYMENT || o.getStatus() == OrderStatus.PENDING_REVIEW)
                .count();
        long processingCount = filtered.stream()
                .filter(o -> o.getStatus() == OrderStatus.PAID_WAITING_DELIVERY)
                .count();
        long completedCount = filtered.stream()
                .filter(o -> o.getStatus() == OrderStatus.COMPLETED)
                .count();

        Map<Long, WebOrderMeta> metaMap = webStoreService.getOrderMetaMap(filtered);
        List<OrderPublicDto> dtos = filtered.stream()
                .map(o -> toOrderPublicDto(o, metaMap.get(o.getId())))
                .toList();

        List<StatusOptionDto> statusOptions = new ArrayList<>();
        for (OrderStatus st : OrderStatus.values()) {
            statusOptions.add(new StatusOptionDto(st.name(), st.getLabel()));
        }

        return new MeOrdersResponseDto(
                orderType.name(),
                filtered.size(),
                pendingCount,
                processingCount,
                completedCount,
                statusOptions,
                dtos
        );
    }

    /**
     * 个人中心「我的钱包」：查询当前余额、充值上下限、充值渠道选项与资金流水列表。
     */
    @GetMapping(ApiPathConstants.SHOP_ME_WALLET_SUB)
    public MeWalletResponseDto meWallet(HttpServletRequest request) {
        WebAccount account = requireLoggedInAccount(request);
        TgUser user = tgUserService.getById(account.getTgUserId());
        BigDecimal balance = user.getBalance() == null
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : user.getBalance().setScale(2, RoundingMode.HALF_UP);

        BigDecimal minAmount = settingService.getBigDecimal(
                SettingKeyConstants.RECHARGE_MIN_AMOUNT, OrderConstants.DEFAULT_RECHARGE_MIN_AMOUNT);
        BigDecimal maxAmount = settingService.getBigDecimal(
                SettingKeyConstants.RECHARGE_MAX_AMOUNT, OrderConstants.DEFAULT_RECHARGE_MAX_AMOUNT);

        List<WebStoreService.WebPayOption> payOptions = webStoreService.buildRechargePayOptions(new BigDecimal("50.00"));
        String defaultPayOption = payOptions.isEmpty() ? SettingKeyConstants.EMPTY : payOptions.get(0).code();

        List<BalanceLogDto> logs = tgUserService.listRecentBalanceLogs(
                        account.getTgUserId(), OrderConstants.WEB_BALANCE_LOG_LIMIT)
                .stream()
                .map(this::toBalanceLogDto)
                .toList();

        int rechargeOrders = orderService.listUserOrdersByType(
                account.getTgUserId(), OrderType.RECHARGE, OrderConstants.WEB_MEMBER_ORDER_LIMIT).size();

        return new MeWalletResponseDto(
                balance.toPlainString(),
                minAmount.setScale(2, RoundingMode.HALF_UP).toPlainString(),
                maxAmount.setScale(2, RoundingMode.HALF_UP).toPlainString(),
                payOptions,
                defaultPayOption,
                rechargeOrders,
                logs
        );
    }

    /**
     * 个人中心「我的钱包」：创建余额充值订单并返回订单号以跳转收银台。
     */
    @PostMapping(ApiPathConstants.SHOP_ME_WALLET_RECHARGE_SUB)
    public Map<String, Object> createRechargeOrder(@RequestBody WalletRechargeRequest req, HttpServletRequest request) {
        requireAjaxHeader(request);
        WebAccount account = requireLoggedInAccount(request);
        if (req == null || req.amount() == null) {
            throw new IllegalArgumentException(MessageConstants.ERR_GIFT_CARD_AMOUNT_INVALID);
        }
        StoreOrder created = webStoreService.createMemberRechargeOrder(
                account, req.amount(), req.payOption(), req.remark());
        return Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_ORDER_NO, created.getOrderNo(),
                ShopViewConstants.JSON_MESSAGE, MessageConstants.FLASH_WEB_ORDER_CREATED
        );
    }

    /**
     * 个人中心「推广返利」：查询推广权限开通状态、专属邀请码、返佣比例与累计统计。
     */
    @GetMapping(ApiPathConstants.SHOP_ME_AFFILIATE_SUB)
    public MeAffiliateResponseDto meAffiliate(HttpServletRequest request) {
        WebAccount account = requireLoggedInAccount(request);
        return buildAffiliateResponse(account);
    }

    /**
     * 个人中心「推广返利」：一键开通推广联盟权限。
     */
    @PostMapping(ApiPathConstants.SHOP_ME_AFFILIATE_ENABLE_SUB)
    public MeAffiliateResponseDto enableAffiliate(HttpServletRequest request) {
        requireAjaxHeader(request);
        WebAccount account = requireLoggedInAccount(request);
        WebAccount updated = webAccountService.enableAffiliate(account.getId());
        return buildAffiliateResponse(updated);
    }

    /**
     * 个人中心「礼品卡兑换」：查询历史已兑换礼品卡列表与当前余额。
     */
    @GetMapping(ApiPathConstants.SHOP_ME_GIFT_CARDS_SUB)
    public MeGiftCardsResponseDto meGiftCards(HttpServletRequest request) {
        WebAccount account = requireLoggedInAccount(request);
        TgUser user = tgUserService.getById(account.getTgUserId());
        List<GiftCardDto> items = giftCardService.listRedeemedByUser(account.getTgUserId())
                .stream()
                .map(this::toGiftCardDto)
                .toList();
        return new MeGiftCardsResponseDto(
                user.getBalance().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                items
        );
    }

    /**
     * 个人中心「礼品卡兑换」：核销礼品卡卡密并即时充入钱包余额（强制人机校验防批量猜卡密）。
     */
    @PostMapping(ApiPathConstants.SHOP_ME_GIFT_CARD_REDEEM_SUB)
    public Map<String, Object> redeemGiftCard(@RequestBody GiftCardRedeemRequest req, HttpServletRequest request) {
        requireAjaxHeader(request);
        WebAccount account = requireLoggedInAccount(request);
        if (req == null || req.cardCode() == null || req.cardCode().isBlank()) {
            throw new IllegalArgumentException(MessageConstants.ERR_GIFT_CARD_INVALID);
        }
        webCaptchaService.verifyHumanCheck(
                req.captchaToken(), req.honeypot(), LoginAttemptService.resolveClientIp(request));
        GiftCard redeemed = giftCardService.redeem(account.getTgUserId(), req.cardCode());
        String currency = settingService.get(SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY);
        String amountStr = redeemed.getAmount().setScale(2, RoundingMode.HALF_UP).toPlainString();
        return Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_MESSAGE, String.format(MessageConstants.FLASH_GIFT_CARD_REDEEMED_FMT, amountStr, currency),
                ShopViewConstants.JSON_USER, toMemberSummaryDto(account)
        );
    }

    /**
     * 个人中心「安全中心」：查询邮箱验证状态、Telegram 绑定状态与最近登录记录。
     */
    @GetMapping(ApiPathConstants.SHOP_ME_SECURITY_SUB)
    public MeSecurityResponseDto meSecurity(HttpServletRequest request) {
        WebAccount account = requireLoggedInAccount(request);
        TgUser tgUser = tgUserService.getById(account.getTgUserId());
        boolean tgBound = tgUser.getTelegramId() != null && tgUser.getTelegramId() > 0;
        List<LoginLogDto> logs = webAccountService.listRecentLoginLogs(account.getId())
                .stream()
                .map(this::toLoginLogDto)
                .toList();
        return new MeSecurityResponseDto(
                account.getEmail(),
                account.isEmailVerified(),
                tgBound,
                tgBound ? String.valueOf(tgUser.getTelegramId()) : null,
                resolveBotLink(),
                logs
        );
    }

    /**
     * 个人中心「安全中心」：修改登录密码。
     */
    @PostMapping(ApiPathConstants.SHOP_ME_SECURITY_PASSWORD_SUB)
    public Map<String, Object> changePassword(@RequestBody ChangePasswordRequest req, HttpServletRequest request) {
        requireAjaxHeader(request);
        WebAccount account = requireLoggedInAccount(request);
        if (req == null) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_OLD_PASSWORD_MISMATCH);
        }
        webAccountService.changePassword(account.getId(), req.oldPassword(), req.newPassword());
        return Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_MESSAGE, MessageConstants.FLASH_WEB_PASSWORD_CHANGED
        );
    }

    /**
     * 个人中心「安全中心」：生成一次性 Telegram 账号绑定码。
     */
    @PostMapping(ApiPathConstants.SHOP_ME_SECURITY_TG_BIND_SUB)
    public WebAccountService.TelegramBindTicket createTelegramBindCode(HttpServletRequest request) {
        requireAjaxHeader(request);
        WebAccount account = requireLoggedInAccount(request);
        return webAccountService.generateTelegramBindTicket(account.getId());
    }

    /**
     * 个人中心「API 对接」：查询开通状态、API 文档路径与名下全部密钥。
     */
    @GetMapping(ApiPathConstants.SHOP_ME_API_SUB)
    public MeApiResponseDto meApi(HttpServletRequest request) {
        WebAccount account = requireLoggedInAccount(request);
        return buildMeApiResponse(account);
    }

    /**
     * 个人中心「API 对接」：一键开通 API 对接权限。
     */
    @PostMapping(ApiPathConstants.SHOP_ME_API_ENABLE_SUB)
    public MeApiResponseDto enableApi(HttpServletRequest request) {
        requireAjaxHeader(request);
        WebAccount account = requireLoggedInAccount(request);
        WebAccount updated = webAccountService.enableApiAccess(account.getId());
        return buildMeApiResponse(updated);
    }

    /**
     * 个人中心「API 对接」：生成新的分销商 API 密钥（密钥明文仅本次返回）。
     */
    @PostMapping(ApiPathConstants.SHOP_ME_API_KEYS_CREATE_SUB)
    public Map<String, Object> createApiKey(@RequestBody ApiKeyCreateRequest req, HttpServletRequest request) {
        requireAjaxHeader(request);
        WebAccount account = requireLoggedInAccount(request);
        if (!account.isApiEnabled()) {
            throw new IllegalStateException(MessageConstants.ERR_WEB_API_NOT_ENABLED);
        }
        String rawKey = resellerApiService.createApiKey(account.getTgUserId(), req == null ? null : req.name());
        return Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_RAW_KEY, rawKey
        );
    }

    /**
     * 个人中心「API 对接」：轮换指定密钥并返回新密钥明文。
     */
    @PostMapping(ApiPathConstants.SHOP_ME_API_KEY_ROTATE_SUB)
    public Map<String, Object> rotateApiKey(@PathVariable Long id, HttpServletRequest request) {
        requireAjaxHeader(request);
        WebAccount account = requireLoggedInAccount(request);
        String rawKey = resellerApiService.rotateApiKey(account.getTgUserId(), id)
                .orElseThrow(() -> new IllegalArgumentException(MessageConstants.ERR_ORDER_NO_PERMISSION));
        return Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_RAW_KEY, rawKey
        );
    }

    /**
     * 个人中心「API 对接」：停用指定密钥。
     */
    @PostMapping(ApiPathConstants.SHOP_ME_API_KEY_REVOKE_SUB)
    public Map<String, Object> revokeApiKey(@PathVariable Long id, HttpServletRequest request) {
        requireAjaxHeader(request);
        WebAccount account = requireLoggedInAccount(request);
        if (!resellerApiService.revokeApiKey(account.getTgUserId(), id)) {
            throw new IllegalArgumentException(MessageConstants.ERR_ORDER_NO_PERMISSION);
        }
        return Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_MESSAGE, MessageConstants.TG_TOAST_API_KEY_REVOKED
        );
    }

    /**
     * 个人中心「售后工单」：查询当前会员名下全部工单列表。
     */
    @GetMapping(ApiPathConstants.SHOP_ME_TICKETS_SUB)
    public List<TicketSummaryDto> meTickets(HttpServletRequest request) {
        WebAccount account = requireLoggedInAccount(request);
        return ticketService.listAllTicketsByUser(account.getTgUserId())
                .stream()
                .map(this::toTicketSummaryDto)
                .toList();
    }

    /**
     * 个人中心「售后工单」：提交新的售后支持工单（强制人机校验防恶意脚本灌水炸工单）。
     */
    @PostMapping(ApiPathConstants.SHOP_ME_TICKETS_SUB)
    public TicketSummaryDto createTicket(@RequestBody TicketCreateRequest req, HttpServletRequest request) {
        requireAjaxHeader(request);
        WebAccount account = requireLoggedInAccount(request);
        if (req == null || req.subject() == null || req.subject().isBlank()
                || req.content() == null || req.content().isBlank()) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_TICKET_CONTENT_REQUIRED);
        }
        webCaptchaService.verifyHumanCheck(
                req.captchaToken(), req.honeypot(), LoginAttemptService.resolveClientIp(request));
        SupportTicket ticket = ticketService.createTicket(account.getTgUserId(), req.subject(), req.content());
        return toTicketSummaryDto(ticket);
    }

    /**
     * 个人中心「售后工单」：获取本人单个工单及往来对话记录。
     */
    @GetMapping(ApiPathConstants.SHOP_ME_TICKET_DETAIL_SUB)
    public TicketDetailDto ticketDetail(@PathVariable String ticketNo, HttpServletRequest request) {
        WebAccount account = requireLoggedInAccount(request);
        SupportTicket ticket = getOwnedTicket(account, ticketNo);
        List<TicketReplyDto> replies = ticketService.listReplies(ticket.getId())
                .stream()
                .map(this::toTicketReplyDto)
                .toList();
        return new TicketDetailDto(toTicketSummaryDto(ticket), replies);
    }

    /**
     * 个人中心「售后工单」：向未关闭工单追加追问内容。
     */
    @PostMapping(ApiPathConstants.SHOP_ME_TICKET_REPLY_SUB)
    public TicketDetailDto replyTicket(@PathVariable String ticketNo,
                                       @RequestBody TicketReplyRequest req,
                                       HttpServletRequest request) {
        requireAjaxHeader(request);
        WebAccount account = requireLoggedInAccount(request);
        SupportTicket ticket = getOwnedTicket(account, ticketNo);
        if (req == null || req.content() == null || req.content().isBlank()) {
            throw new IllegalArgumentException(MessageConstants.ERR_TICKET_REPLY_REQUIRED);
        }
        if (!ticketService.addUserFollowup(ticket, req.content())) {
            throw new IllegalStateException(MessageConstants.ERR_WEB_TICKET_CLOSED);
        }
        SupportTicket refreshed = ticketService.getById(ticket.getId());
        List<TicketReplyDto> replies = ticketService.listReplies(ticket.getId())
                .stream()
                .map(this::toTicketReplyDto)
                .toList();
        return new TicketDetailDto(toTicketSummaryDto(refreshed), replies);
    }

    /**
     * 个人中心「售后工单」：主动关闭已解决的工单。
     */
    @PostMapping(ApiPathConstants.SHOP_ME_TICKET_CLOSE_SUB)
    public Map<String, Object> closeTicket(@PathVariable String ticketNo, HttpServletRequest request) {
        requireAjaxHeader(request);
        WebAccount account = requireLoggedInAccount(request);
        SupportTicket ticket = getOwnedTicket(account, ticketNo);
        ticketService.closeTicket(ticket);
        return Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_MESSAGE, MessageConstants.FLASH_TICKET_CLOSED
        );
    }

    /**
     * 个人中心「资料设置」：查询当前会员资料与语言偏好。
     */
    @GetMapping(ApiPathConstants.SHOP_ME_PROFILE_SUB)
    public MeProfileDto getProfile(HttpServletRequest request) {
        WebAccount account = requireLoggedInAccount(request);
        String lang = languageService.getLanguage(account.getTgUserId());
        return new MeProfileDto(account.getEmail(), account.getNickname(), lang);
    }

    /**
     * 个人中心「资料设置」：保存昵称与语言偏好。
     */
    @PostMapping(ApiPathConstants.SHOP_ME_PROFILE_SUB)
    public Map<String, Object> saveProfile(@RequestBody ProfileUpdateRequest req, HttpServletRequest request) {
        requireAjaxHeader(request);
        WebAccount account = requireLoggedInAccount(request);
        if (req == null) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_NICKNAME_INVALID);
        }
        WebAccount updated = webAccountService.updateProfile(account.getId(), req.nickname(), req.languageCode());
        return Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_MESSAGE, MessageConstants.FLASH_WEB_PROFILE_SAVED,
                ShopViewConstants.JSON_USER, toMemberSummaryDto(updated)
        );
    }

    // ==================== 5. 异常拦截与私有辅助方法 ====================

    /**
     * 未登录访问受保护接口时统一返回 HTTP 401 JSON，通知前端重定向至登录页。
     */
    @ExceptionHandler(WebAuthRequiredException.class)
    public ResponseEntity<Map<String, Object>> handleAuthRequired(WebAuthRequiredException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of(
                ShopViewConstants.JSON_OK, false,
                ShopViewConstants.JSON_UNAUTHORIZED, true,
                ShopViewConstants.JSON_MESSAGE, ex.getMessage()
        ));
    }

    /**
     * 统一捕获前台商城业务参数与状态校验异常，转换为结构化中文 JSON 响应。
     */
    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public ResponseEntity<Map<String, Object>> handleShopBusinessException(RuntimeException ex) {
        HttpStatus status = MessageConstants.ERR_WEB_CSRF_HEADER_REQUIRED.equals(ex.getMessage())
                ? HttpStatus.FORBIDDEN
                : HttpStatus.BAD_REQUEST;
        return ResponseEntity.status(status).body(Map.of(
                ShopViewConstants.JSON_OK, false,
                ShopViewConstants.JSON_MESSAGE, ex.getMessage() == null ? SettingKeyConstants.EMPTY : ex.getMessage()
        ));
    }

    private void requireAjaxHeader(HttpServletRequest request) {
        String header = request.getHeader(SecurityConstants.HEADER_X_REQUESTED_WITH);
        if (!SecurityConstants.XML_HTTP_REQUEST_VALUE.equalsIgnoreCase(header)) {
            throw new IllegalStateException(MessageConstants.ERR_WEB_CSRF_HEADER_REQUIRED);
        }
    }

    private WebAccount requireLoggedInAccount(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            throw new WebAuthRequiredException(MessageConstants.ERR_WEB_LOGIN_REQUIRED);
        }
        Object rawId = session.getAttribute(ShopViewConstants.SESSION_WEB_ACCOUNT_ID);
        if (!(rawId instanceof Long accountId)) {
            throw new WebAuthRequiredException(MessageConstants.ERR_WEB_LOGIN_REQUIRED);
        }
        try {
            return webAccountService.getRequiredActiveAccount(accountId);
        } catch (IllegalStateException ex) {
            if (MessageConstants.ERR_WEB_LOGIN_REQUIRED.equals(ex.getMessage())) {
                session.removeAttribute(ShopViewConstants.SESSION_WEB_ACCOUNT_ID);
                throw new WebAuthRequiredException(MessageConstants.ERR_WEB_LOGIN_REQUIRED);
            }
            throw ex;
        }
    }

    private Optional<WebAccount> resolveOptionalAccount(HttpSession session) {
        if (session == null) {
            return Optional.empty();
        }
        Object rawId = session.getAttribute(ShopViewConstants.SESSION_WEB_ACCOUNT_ID);
        if (!(rawId instanceof Long accountId)) {
            return Optional.empty();
        }
        return webAccountService.findActiveAccount(accountId);
    }

    private HttpSession establishAuthenticatedSession(HttpServletRequest request, Long accountId) {
        HttpSession session = request.getSession(true);
        try {
            request.changeSessionId();
            session = request.getSession(false);
        } catch (IllegalStateException ignored) {
            // MockMvc 测试容器若无真实底层会话管理器忽略即可
        }
        session.setAttribute(ShopViewConstants.SESSION_WEB_ACCOUNT_ID, accountId);
        return session;
    }

    private SupportTicket getOwnedTicket(WebAccount account, String rawTicketNo) {
        String formattedNo = rawTicketNo != null && rawTicketNo.startsWith(MessageConstants.TICKET_NO_PREFIX)
                ? rawTicketNo
                : (MessageConstants.TICKET_NO_PREFIX + (rawTicketNo == null ? SettingKeyConstants.EMPTY : rawTicketNo));
        SupportTicket ticket = ticketService.getByTicketNo(formattedNo);
        if (ticket == null || !ticket.getTgUserId().equals(account.getTgUserId())) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_TICKET_NOT_FOUND);
        }
        return ticket;
    }

    private MeAffiliateResponseDto buildAffiliateResponse(WebAccount account) {
        ReferralService.InviteStats stats = referralService.inviteStats(account.getTgUserId());
        BigDecimal rate = settingService.getBigDecimal(
                SettingKeyConstants.INVITE_COMMISSION_RATE,
                new BigDecimal(SettingKeyConstants.DEFAULT_INVITE_COMMISSION_RATE_STR));
        String ratePercent = rate.multiply(new BigDecimal("100"))
                .setScale(1, RoundingMode.HALF_UP)
                .stripTrailingZeros()
                .toPlainString() + "%";
        String withdrawNote = settingService.get(
                SettingKeyConstants.INVITE_WITHDRAW_NOTE, SettingKeyConstants.DEFAULT_INVITE_WITHDRAW_NOTE);

        TgUser tgUser = tgUserService.getById(account.getTgUserId());
        String botUsername = settingService.getRaw(SettingKeyConstants.BOT_USERNAME).trim();
        if (botUsername.startsWith(TelegramCommandConstants.BOT_MENTION_SEPARATOR)) {
            botUsername = botUsername.substring(TelegramCommandConstants.BOT_MENTION_SEPARATOR.length());
        }
        String botInviteLink = (!botUsername.isEmpty() && tgUser.getTelegramId() != null && tgUser.getTelegramId() > 0)
                ? referralService.buildInviteLink(botUsername, tgUser.getTelegramId())
                : SettingKeyConstants.EMPTY;

        return new MeAffiliateResponseDto(
                account.isAffiliateEnabled(),
                account.getInviteCode(),
                ratePercent,
                stats.inviteCount(),
                stats.estimatedCommission().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                withdrawNote,
                botInviteLink
        );
    }

    private MeApiResponseDto buildMeApiResponse(WebAccount account) {
        boolean systemEnabled = settingService.getBoolean(SettingKeyConstants.RESELLER_ENABLED, true);
        List<ApiKeyDto> keys = account.isApiEnabled()
                ? resellerApiService.listApiKeys(account.getTgUserId()).stream().map(this::toApiKeyDto).toList()
                : List.of();
        return new MeApiResponseDto(systemEnabled, account.isApiEnabled(), resellerApiService.docsUrl(), keys);
    }

    private String resolveBotLink() {
        String username = settingService.getRaw(SettingKeyConstants.BOT_USERNAME).trim();
        if (username.startsWith(TelegramCommandConstants.BOT_MENTION_SEPARATOR)) {
            username = username.substring(TelegramCommandConstants.BOT_MENTION_SEPARATOR.length());
        }
        return username.isEmpty() ? SettingKeyConstants.EMPTY : (ShopViewConstants.TELEGRAM_ME_PREFIX + username);
    }

    private List<CategoryDto> buildCategoryDtos() {
        Map<Long, Integer> counts = webStoreService.getEnabledCategoryProductCounts();
        List<CategoryDto> list = new ArrayList<>();
        for (Category cat : productService.listEnabledCategories()) {
            list.add(new CategoryDto(
                    cat.getId(),
                    cat.getName(),
                    cat.getEffectiveIcon(),
                    cat.getDescription(),
                    counts.getOrDefault(cat.getId(), 0)
            ));
        }
        return list;
    }

    private CartResponseDto buildCartResponse(HttpSession session) {
        Map<Long, Integer> rawMap = getOrCreateCartMap(session);
        List<WebStoreService.CartItemView> resolved = webStoreService.resolveCartItems(rawMap);
        rawMap.clear();
        BigDecimal total = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        int totalQty = 0;
        List<CartItemDto> items = new ArrayList<>();
        for (WebStoreService.CartItemView item : resolved) {
            rawMap.put(item.card().product().getId(), item.quantity());
            totalQty += item.quantity();
            total = total.add(item.lineTotal());
            items.add(new CartItemDto(toProductCardDto(item.card()), item.quantity(), item.lineTotal().toPlainString()));
        }
        return new CartResponseDto(items, totalQty, total.toPlainString());
    }

    @SuppressWarnings("unchecked")
    private int calculateCartCount(HttpSession session) {
        if (session == null) {
            return 0;
        }
        Object raw = session.getAttribute(ShopViewConstants.SESSION_CART_MAP);
        if (!(raw instanceof Map<?, ?> map) || map.isEmpty()) {
            return 0;
        }
        int sum = 0;
        for (Object val : map.values()) {
            if (val instanceof Integer q && q > 0) {
                sum += q;
            }
        }
        return sum;
    }

    @SuppressWarnings("unchecked")
    private Map<Long, Integer> getOrCreateCartMap(HttpSession session) {
        Object existing = session.getAttribute(ShopViewConstants.SESSION_CART_MAP);
        if (existing instanceof Map<?, ?>) {
            return (Map<Long, Integer>) existing;
        }
        Map<Long, Integer> created = new LinkedHashMap<>();
        session.setAttribute(ShopViewConstants.SESSION_CART_MAP, created);
        return created;
    }

    private MemberSummaryDto toMemberSummaryDto(WebAccount account) {
        TgUser tgUser = tgUserService.getById(account.getTgUserId());
        BigDecimal balance = tgUser.getBalance() == null
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : tgUser.getBalance().setScale(2, RoundingMode.HALF_UP);
        MembershipService.MembershipInfo mem = membershipService.membershipInfo(account.getTgUserId());
        boolean tgBound = tgUser.getTelegramId() != null && tgUser.getTelegramId() > 0;
        return new MemberSummaryDto(
                account.getId(),
                account.getEmail(),
                account.getNickname(),
                account.isEmailVerified(),
                balance.toPlainString(),
                mem.level().name(),
                mem.level().getLabel(),
                tgBound,
                account.getInviteCode()
        );
    }

    private ProductCardDto toProductCardDto(WebStoreService.ProductCardView v) {
        ProductDetail d = v.detail();
        return new ProductCardDto(
                v.product().getId(),
                v.category().getId(),
                v.category().getName(),
                v.category().getEffectiveIcon(),
                v.product().getName(),
                v.product().getShortName(),
                v.product().getEffectiveIcon(),
                v.product().getDescription(),
                v.product().getPrice().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                v.priceIntPart(),
                v.priceDecPart(),
                v.product().getDeliveryType().name(),
                v.product().getDeliveryType().getLabel(),
                v.deliveryBadge(),
                v.product().getMinQuantity(),
                v.product().getMaxQuantity(),
                v.maxBuyableQuantity(),
                v.availableStock(),
                v.inStock(),
                v.stockLevel(),
                v.stockLabel(),
                v.highlightText(),
                v.finishClass(),
                v.finishLabel(),
                v.cardBrand(),
                v.cardMonogram(),
                v.cardHeadline(),
                v.cardSubtitle(),
                v.cardSerial(),
                d != null && d.getForm() != null ? d.getForm().getLabel() : null,
                d != null ? d.getWarranty() : null,
                d != null ? d.getDuration() : null
        );
    }

    private AnnouncementDto toAnnouncementDto(Announcement a) {
        LocalDateTime ts = a.getCreatedAt();
        String plainSummary = TelegramTextUtil.extractPlainSummary(
                a.getContent(), ShopViewConstants.ANNOUNCEMENT_EXCERPT_MAX_LEN);
        return new AnnouncementDto(
                a.getId(),
                a.getType().name(),
                a.getType().getLabel(),
                a.getTitle(),
                a.getContent(),
                plainSummary,
                ts != null ? ts.format(DATE_SHORT_FMT) : SettingKeyConstants.EMPTY,
                ts != null ? ts.format(DATE_TIME_FMT) : SettingKeyConstants.EMPTY
        );
    }

    private OrderPublicDto toOrderPublicDto(StoreOrder o, WebOrderMeta meta) {
        return new OrderPublicDto(
                o.getOrderNo(),
                o.getOrderType().name(),
                o.getProductId(),
                o.getProductName(),
                o.getUnitPrice().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                o.getQuantity(),
                o.getTotalAmount().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                o.getPayAmount().stripTrailingZeros().scale() < 2
                        ? o.getPayAmount().setScale(2, RoundingMode.HALF_UP).toPlainString()
                        : o.getPayAmount().toPlainString(),
                o.getPayCurrency(),
                o.getPaymentMethod().name(),
                o.getPaymentMethod().getLabel(),
                o.getDeliveryType().name(),
                o.getDeliveryType().getLabel(),
                o.getStatus().name(),
                o.getStatus().getLabel(),
                o.isTestOrder(),
                o.getPaymentProof(),
                o.getPaymentUrl(),
                o.getDeliveryContent(),
                o.getDeliveryMessage(),
                o.getCreatedAt() != null ? o.getCreatedAt().format(DATE_TIME_FMT) : SettingKeyConstants.EMPTY,
                o.getPaidAt() != null ? o.getPaidAt().format(DATE_TIME_FMT) : null,
                o.getDeliveredAt() != null ? o.getDeliveredAt().format(DATE_TIME_FMT) : null,
                meta != null ? meta.getEmail() : null,
                meta != null ? meta.getBuyerNote() : null
        );
    }

    private BalanceLogDto toBalanceLogDto(BalanceLog l) {
        return new BalanceLogDto(
                l.getId(),
                l.getChangeAmount().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                l.getChangeAmount().compareTo(BigDecimal.ZERO) >= 0,
                l.getBalanceBefore().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                l.getBalanceAfter().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                l.getType().name(),
                l.getType().getLabel(),
                l.getReferenceNo(),
                l.getRemark(),
                l.getCreatedAt() != null ? l.getCreatedAt().format(DATE_TIME_FMT) : SettingKeyConstants.EMPTY
        );
    }

    private GiftCardDto toGiftCardDto(GiftCard c) {
        return new GiftCardDto(
                c.getId(),
                c.getCardCode(),
                c.getAmount().setScale(2, RoundingMode.HALF_UP).toPlainString(),
                c.getRedeemedAt() != null ? c.getRedeemedAt().format(DATE_TIME_FMT) : SettingKeyConstants.EMPTY
        );
    }

    private LoginLogDto toLoginLogDto(WebLoginLog l) {
        return new LoginLogDto(
                l.getId(),
                l.getClientIp(),
                l.getUserAgent(),
                l.isSuccess(),
                l.getCreatedAt() != null ? l.getCreatedAt().format(DATE_TIME_FMT) : SettingKeyConstants.EMPTY
        );
    }

    private ApiKeyDto toApiKeyDto(ResellerApiKey k) {
        return new ApiKeyDto(
                k.getId(),
                k.getKeyPrefix(),
                k.getName(),
                Boolean.TRUE.equals(k.getEnabled()),
                k.getCreatedAt() != null ? k.getCreatedAt().format(DATE_TIME_FMT) : SettingKeyConstants.EMPTY,
                k.getLastUsedAt() != null ? k.getLastUsedAt().format(DATE_TIME_FMT) : null
        );
    }

    private TicketSummaryDto toTicketSummaryDto(SupportTicket t) {
        String bareNo = t.getTicketNo().startsWith(MessageConstants.TICKET_NO_PREFIX)
                ? t.getTicketNo().substring(MessageConstants.TICKET_NO_PREFIX.length())
                : t.getTicketNo();
        return new TicketSummaryDto(
                t.getId(),
                t.getTicketNo(),
                bareNo,
                t.getSubject(),
                t.getStatus().name(),
                t.getStatus().getLabel(),
                t.getCreatedAt() != null ? t.getCreatedAt().format(DATE_TIME_FMT) : SettingKeyConstants.EMPTY,
                t.getUpdatedAt() != null ? t.getUpdatedAt().format(DATE_TIME_FMT) : SettingKeyConstants.EMPTY
        );
    }

    private TicketReplyDto toTicketReplyDto(SupportTicketReply r) {
        return new TicketReplyDto(
                r.getId(),
                r.getAuthorType(),
                r.getContent(),
                r.getCreatedAt() != null ? r.getCreatedAt().format(DATE_TIME_FMT) : SettingKeyConstants.EMPTY
        );
    }

    private static final class WebAuthRequiredException extends RuntimeException {
        private WebAuthRequiredException(String message) {
            super(message);
        }
    }

    // ==================== 6. 请求体与响应 DTO 定义 ====================

    /** 会员身份摘要 DTO */
    public record MemberSummaryDto(
            Long id,
            String email,
            String nickname,
            boolean emailVerified,
            String balance,
            String levelCode,
            String levelLabel,
            boolean telegramBound,
            String inviteCode
    ) {
    }

    /** 全局初始化响应 DTO */
    public record BootstrapDto(
            String storeName,
            String storeCurrency,
            String currencySymbol,
            String botLink,
            String supportContact,
            String supportNote,
            List<SupportContactService.WebSupportChannelView> supportChannels,
            String announceChannel,
            String helpMessage,
            int cartCount,
            AnnouncementDto pinnedNotice,
            boolean testModeEnabled,
            boolean emailVerificationEnabled,
            String captchaMode,
            String turnstileSiteKey,
            List<String> emailSuffixes,
            MemberSummaryDto currentUser
    ) {
    }

    /** 分类展示 DTO */
    public record CategoryDto(Long id, String name, String icon, String description, int productCount) {
    }

    /** 商品金属卡展示 DTO */
    public record ProductCardDto(
            Long id,
            Long categoryId,
            String categoryName,
            String categoryIcon,
            String name,
            String shortName,
            String icon,
            String description,
            String price,
            String priceIntPart,
            String priceDecPart,
            String deliveryType,
            String deliveryTypeLabel,
            String deliveryBadge,
            Integer minQuantity,
            Integer maxQuantity,
            int maxBuyableQuantity,
            int availableStock,
            boolean inStock,
            String stockLevel,
            String stockLabel,
            String highlightText,
            String finishClass,
            String finishLabel,
            String cardBrand,
            String cardMonogram,
            String cardHeadline,
            String cardSubtitle,
            String cardSerial,
            String formLabel,
            String warranty,
            String duration
    ) {
    }

    /** 公告展示 DTO（content 为 Markdown 原文，summary 为去除语法符号后的纯文本摘要） */
    public record AnnouncementDto(
            Long id,
            String type,
            String typeLabel,
            String title,
            String content,
            String summary,
            String dateShort,
            String createdAt
    ) {
    }

    /** 公告类型选项 DTO */
    public record AnnouncementTypeDto(String code, String label) {
    }

    /** 首页聚合响应 DTO */
    public record HomeResponseDto(
            List<CategoryDto> categories,
            int totalProductCount,
            List<WebStoreService.HeroCardView> heroCards,
            List<ProductCardDto> productCards,
            List<AnnouncementDto> announcements,
            AnnouncementDto pinnedNotice
    ) {
    }

    /** 商品中心响应 DTO */
    public record CatalogResponseDto(
            List<CategoryDto> categories, int totalProductCount, List<ProductCardDto> productCards
    ) {
    }

    /** 商品详情响应 DTO */
    public record ProductDetailResponseDto(ProductCardDto productCard, List<ProductCardDto> relatedProducts) {
    }

    /** 公告列表页响应 DTO */
    public record AnnouncementsResponseDto(List<AnnouncementTypeDto> types, List<AnnouncementDto> announcements) {
    }

    /** 发送邮箱验证码请求体 */
    public record SendCodeRequest(String email, String purpose, String captchaToken, String honeypot) {
    }

    /** 会员注册请求体 */
    public record AuthRegisterRequest(
            String email, String password, String emailCode, String inviteCode, String captchaToken, String honeypot
    ) {
    }

    /** 会员登录请求体 */
    public record AuthLoginRequest(String email, String password, String captchaToken, String honeypot) {
    }

    /** 找回密码请求体 */
    public record AuthForgotRequest(
            String email, String emailCode, String newPassword, String captchaToken, String honeypot
    ) {
    }

    /** 购物车条目 DTO */
    public record CartItemDto(ProductCardDto productCard, int quantity, String lineTotal) {
    }

    /** 购物车响应 DTO */
    public record CartResponseDto(List<CartItemDto> items, int cartCount, String cartTotal) {
    }

    /** 购物车变更请求体 */
    public record CartMutationRequest(Long productId, Integer quantity) {
    }

    /** 会员结算预览响应 DTO */
    public record CheckoutPreviewDto(
            ProductCardDto productCard,
            int quantity,
            String subtotal,
            String walletBalance,
            boolean balancePayEnabled,
            boolean canPayWithBalance,
            List<WebStoreService.WebPayOption> payOptions,
            String defaultPayOption,
            String memberEmail
    ) {
    }

    /** 会员结算提交请求体 */
    public record CheckoutSubmitRequest(
            Long productId,
            Integer quantity,
            String buyerNote,
            String payOption
    ) {
    }

    /** 订单付款凭证提交请求体 */
    public record OrderProofRequest(String proof) {
    }

    /** 会员订单详情 DTO */
    public record OrderPublicDto(
            String orderNo,
            String orderType,
            Long productId,
            String productName,
            String unitPrice,
            Integer quantity,
            String totalAmount,
            String payAmount,
            String payCurrency,
            String paymentMethod,
            String paymentMethodLabel,
            String deliveryType,
            String deliveryTypeLabel,
            String status,
            String statusLabel,
            boolean testOrder,
            String paymentProof,
            String paymentUrl,
            String deliveryContent,
            String deliveryMessage,
            String createdAt,
            String paidAt,
            String deliveredAt,
            String email,
            String buyerNote
    ) {
    }

    /** 订单收银与提卡综合响应 DTO */
    public record OrderDetailResponseDto(
            boolean authorized,
            String orderNo,
            OrderPublicDto order,
            String usdtNetworkName,
            String usdtAddress,
            String usdtNote,
            String manualInstructions,
            long remainingSeconds,
            boolean testModeEnabled
    ) {
    }

    /** 个人中心概览响应 DTO */
    public record MeOverviewResponseDto(
            MemberSummaryDto user,
            String levelCode,
            String levelLabel,
            String cumulativeSpend,
            String amountToNext,
            long totalOrders,
            long pendingPayment,
            long waitingDelivery,
            long completed,
            List<OrderPublicDto> recentOrders
    ) {
    }

    /** 状态筛选项 DTO */
    public record StatusOptionDto(String code, String label) {
    }

    /** 个人中心订单列表响应 DTO */
    public record MeOrdersResponseDto(
            String orderType,
            long totalMatched,
            long pendingCount,
            long processingCount,
            long completedCount,
            List<StatusOptionDto> statuses,
            List<OrderPublicDto> orders
    ) {
    }

    /** 资金流水明细 DTO */
    public record BalanceLogDto(
            Long id,
            String changeAmount,
            boolean positive,
            String balanceBefore,
            String balanceAfter,
            String type,
            String typeLabel,
            String referenceNo,
            String remark,
            String createdAt
    ) {
    }

    /** 个人中心钱包响应 DTO */
    public record MeWalletResponseDto(
            String balance,
            String minRechargeAmount,
            String maxRechargeAmount,
            List<WebStoreService.WebPayOption> payOptions,
            String defaultPayOption,
            int rechargeOrderCount,
            List<BalanceLogDto> balanceLogs
    ) {
    }

    /** 钱包充值下单请求体 */
    public record WalletRechargeRequest(BigDecimal amount, String payOption, String remark) {
    }

    /** 推广返利响应 DTO */
    public record MeAffiliateResponseDto(
            boolean enabled,
            String inviteCode,
            String commissionRate,
            long inviteCount,
            String estimatedCommission,
            String withdrawNote,
            String botInviteLink
    ) {
    }

    /** 已兑换礼品卡记录 DTO */
    public record GiftCardDto(Long id, String cardCode, String amount, String redeemedAt) {
    }

    /** 个人中心礼品卡页响应 DTO */
    public record MeGiftCardsResponseDto(String balance, List<GiftCardDto> redeemedCards) {
    }

    /** 礼品卡兑换请求体 */
    public record GiftCardRedeemRequest(String cardCode, String captchaToken, String honeypot) {
    }

    /** 登录日志 DTO */
    public record LoginLogDto(Long id, String clientIp, String userAgent, boolean success, String createdAt) {
    }

    /** 安全中心响应 DTO */
    public record MeSecurityResponseDto(
            String email,
            boolean emailVerified,
            boolean telegramBound,
            String telegramId,
            String botLink,
            List<LoginLogDto> loginLogs
    ) {
    }

    /** 修改密码请求体 */
    public record ChangePasswordRequest(String oldPassword, String newPassword) {
    }

    /** API 密钥展示 DTO */
    public record ApiKeyDto(
            Long id, String keyPrefix, String name, boolean enabled, String createdAt, String lastUsedAt
    ) {
    }

    /** API 对接页响应 DTO */
    public record MeApiResponseDto(
            boolean resellerSystemEnabled, boolean apiEnabled, String docsUrl, List<ApiKeyDto> keys
    ) {
    }

    /** 新建 API 密钥请求体 */
    public record ApiKeyCreateRequest(String name) {
    }

    /** 售后工单摘要 DTO */
    public record TicketSummaryDto(
            Long id,
            String ticketNo,
            String bareTicketNo,
            String subject,
            String status,
            String statusLabel,
            String createdAt,
            String updatedAt
    ) {
    }

    /** 工单消息往来 DTO */
    public record TicketReplyDto(Long id, String authorType, String content, String createdAt) {
    }

    /** 工单详情响应 DTO */
    public record TicketDetailDto(TicketSummaryDto ticket, List<TicketReplyDto> replies) {
    }

    /** 新建工单请求体 */
    public record TicketCreateRequest(String subject, String content, String captchaToken, String honeypot) {
    }

    /** 工单追问请求体 */
    public record TicketReplyRequest(String content) {
    }

    /** 个人资料响应与更新 DTO */
    public record MeProfileDto(String email, String nickname, String languageCode) {
    }

    /** 个人资料保存请求体 */
    public record ProfileUpdateRequest(String nickname, String languageCode) {
    }
}
