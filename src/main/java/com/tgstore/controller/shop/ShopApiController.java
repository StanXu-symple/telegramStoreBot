package com.tgstore.controller.shop;

import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.SecurityConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.constant.ShopViewConstants;
import com.tgstore.constant.TelegramCommandConstants;
import com.tgstore.model.entity.Announcement;
import com.tgstore.model.entity.Category;
import com.tgstore.model.entity.ProductDetail;
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.entity.WebOrderMeta;
import com.tgstore.model.enums.AnnouncementType;
import com.tgstore.model.enums.OrderStatus;
import com.tgstore.model.enums.UsdtNetwork;
import com.tgstore.service.AnnouncementService;
import com.tgstore.service.LoginAttemptService;
import com.tgstore.service.OrderService;
import com.tgstore.service.PaymentStubService;
import com.tgstore.service.ProductService;
import com.tgstore.service.SystemSettingService;
import com.tgstore.service.WebStoreService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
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
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Web 前台商城独立 REST JSON 接口控制器（供 Vue 3 单页商城前端调用）。
 * <p>部署在单容器内时，仅由商城端口 Nginx 将 {@code /api/shop/**} 反代至内部 Spring Boot，
 * 与管理后台端口及 Webhook 回调端口严格隔离。</p>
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

    public ShopApiController(ProductService productService,
                             OrderService orderService,
                             AnnouncementService announcementService,
                             SystemSettingService settingService,
                             WebStoreService webStoreService) {
        this.productService = productService;
        this.orderService = orderService;
        this.announcementService = announcementService;
        this.settingService = settingService;
        this.webStoreService = webStoreService;
    }

    /**
     * 获取商城全局初始化信息（店名、计价货币、机器人链接、客服说明、购物车件数与置顶公告）。
     *
     * @param request HTTP 请求
     * @return 全局初始化配置 DTO
     */
    @GetMapping(ApiPathConstants.SHOP_BOOTSTRAP_SUB)
    public BootstrapDto bootstrap(HttpServletRequest request) {
        String storeName = settingService.get(SettingKeyConstants.WEB_STORE_NAME, SettingKeyConstants.DEFAULT_WEB_STORE_NAME);
        String storeCurrency = settingService.get(SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY);
        String currencySymbol = webStoreService.resolveCurrencySymbol(storeCurrency);
        String botLink = resolveBotLink();
        String supportContact = settingService.get(SettingKeyConstants.BOT_SUPPORT_CONTACT, SettingKeyConstants.DEFAULT_SUPPORT_CONTACT);
        String announceChannel = settingService.getRaw(SettingKeyConstants.BOT_ANNOUNCE_CHANNEL).trim();
        String helpMessage = settingService.get(SettingKeyConstants.BOT_HELP_MESSAGE, SettingKeyConstants.DEFAULT_HELP_MESSAGE);
        List<Announcement> visible = announcementService.listVisibleAnnouncements();
        AnnouncementDto pinnedNotice = visible.isEmpty() ? null : toAnnouncementDto(visible.get(0));

        return new BootstrapDto(
                storeName,
                storeCurrency,
                currencySymbol,
                botLink,
                supportContact,
                announceChannel,
                helpMessage,
                calculateCartCount(request.getSession(false)),
                pinnedNotice,
                settingService.isTestModeEnabled()
        );
    }

    /**
     * 获取商城首页聚合数据（Hero 5 张扇形金属卡、分类胶囊、精选商品与最新动态）。
     *
     * @param categoryId 可选分类筛选 ID
     * @return 首页聚合响应 DTO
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
     *
     * @param categoryId 可选分类 ID
     * @param keyword    可选搜索关键词
     * @param delivery   可选交付过滤（AUTO / MANUAL）
     * @return 商品中心列表 DTO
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
     * 获取单个在售商品详情及同类推荐商品。
     *
     * @param id 商品主键 ID
     * @return 商品详情响应 DTO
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
     * 获取当前浏览器会话购物车明细。
     *
     * @param session HTTP 会话
     * @return 购物车响应 DTO
     */
    @GetMapping(ApiPathConstants.SHOP_CART_SUB)
    public CartResponseDto getCart(HttpSession session) {
        return buildCartResponse(session);
    }

    /**
     * 将商品加入当前会话购物车。
     *
     * @param req     加购请求体
     * @param request HTTP 请求
     * @param session HTTP 会话
     * @return 更新后的购物车响应 DTO
     */
    @PostMapping(ApiPathConstants.SHOP_CART_ADD_SUB)
    public CartResponseDto addToCart(@RequestBody CartMutationRequest req,
                                     HttpServletRequest request,
                                     HttpSession session) {
        requireAjaxHeader(request);
        if (req == null || req.productId() == null) {
            throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_NOT_EXIST);
        }
        WebStoreService.ProductCardView card = webStoreService.getProductCard(req.productId());
        if (!card.inStock()) {
            throw new IllegalStateException(MessageConstants.ERR_STOCK_INSUFFICIENT_PREFIX + 0);
        }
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
     * 更新购物车内某商品数量（小于等于 0 时自动移除）。
     *
     * @param req     更新请求体
     * @param request HTTP 请求
     * @param session HTTP 会话
     * @return 更新后的购物车响应 DTO
     */
    @PostMapping(ApiPathConstants.SHOP_CART_UPDATE_SUB)
    public CartResponseDto updateCart(@RequestBody CartMutationRequest req,
                                      HttpServletRequest request,
                                      HttpSession session) {
        requireAjaxHeader(request);
        if (req == null || req.productId() == null) {
            throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_NOT_EXIST);
        }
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
     * 从购物车移除指定商品。
     *
     * @param req     移除请求体
     * @param request HTTP 请求
     * @param session HTTP 会话
     * @return 更新后的购物车响应 DTO
     */
    @PostMapping(ApiPathConstants.SHOP_CART_REMOVE_SUB)
    public CartResponseDto removeFromCart(@RequestBody CartMutationRequest req,
                                          HttpServletRequest request,
                                          HttpSession session) {
        requireAjaxHeader(request);
        if (req != null && req.productId() != null) {
            getOrCreateCartMap(session).remove(req.productId());
        }
        return buildCartResponse(session);
    }

    /**
     * 清空当前会话购物车。
     *
     * @param request HTTP 请求
     * @param session HTTP 会话
     * @return 空购物车响应 DTO
     */
    @PostMapping(ApiPathConstants.SHOP_CART_CLEAR_SUB)
    public CartResponseDto clearCart(HttpServletRequest request, HttpSession session) {
        requireAjaxHeader(request);
        getOrCreateCartMap(session).clear();
        return buildCartResponse(session);
    }

    /**
     * 获取订单结算页预览数据（商品、合法数量、应付小计、可用支付通道与预填邮箱）。
     *
     * @param productId 可选商品 ID（未传时默认取购物车第一项）
     * @param quantity  可选购买数量
     * @param session   HTTP 会话
     * @return 结算预览响应 DTO
     */
    @GetMapping(ApiPathConstants.SHOP_CHECKOUT_SUB)
    public CheckoutPreviewDto checkoutPreview(@RequestParam(required = false) Long productId,
                                              @RequestParam(required = false) Integer quantity,
                                              HttpSession session) {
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
        List<WebStoreService.WebPayOption> payOptions = webStoreService.buildPayOptions(subtotal);
        String defaultPayOption = payOptions.isEmpty() ? SettingKeyConstants.EMPTY : payOptions.get(0).code();

        String prefillEmail = SettingKeyConstants.EMPTY;
        Object savedEmail = session.getAttribute(ShopViewConstants.SESSION_LAST_BUYER_EMAIL);
        if (savedEmail instanceof String s && !s.isBlank()) {
            prefillEmail = s;
        }
        return new CheckoutPreviewDto(
                toProductCardDto(card),
                finalQty,
                subtotal.toPlainString(),
                payOptions,
                defaultPayOption,
                prefillEmail
        );
    }

    /**
     * 提交订单结算请求：原子锁定库存、加密存储查单密码并在当前会话授权查看该订单。
     *
     * @param req     结算提交请求体
     * @param request HTTP 请求
     * @param session HTTP 会话
     * @return 创建成功的订单号结果
     */
    @PostMapping(ApiPathConstants.SHOP_CHECKOUT_SUBMIT_SUB)
    public Map<String, Object> submitCheckout(@RequestBody CheckoutSubmitRequest req,
                                              HttpServletRequest request,
                                              HttpSession session) {
        requireAjaxHeader(request);
        if (req == null || req.productId() == null) {
            throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_NOT_EXIST);
        }
        int safeQty = (req.quantity() == null || req.quantity() < 1) ? 1 : req.quantity();
        StoreOrder created = webStoreService.createWebOrder(
                req.productId(), safeQty, req.email(), req.queryPassword(), req.buyerNote(), req.payOption());

        String normalizedEmail = req.email().trim().toLowerCase(Locale.ROOT);
        session.setAttribute(ShopViewConstants.SESSION_LAST_BUYER_EMAIL, normalizedEmail);
        authorizeOrderInSession(session, created.getOrderNo());
        getOrCreateCartMap(session).remove(req.productId());

        return Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_ORDER_NO, created.getOrderNo(),
                ShopViewConstants.JSON_MESSAGE, MessageConstants.FLASH_WEB_ORDER_CREATED
        );
    }

    /**
     * 执行免登游客订单查询（校验邮箱与 BCrypt 订单密码，内置按 IP + 邮箱防爆破锁定）。
     *
     * @param req     查单请求体
     * @param request HTTP 请求
     * @param session HTTP 会话
     * @return 匹配的订单列表
     */
    @PostMapping(ApiPathConstants.SHOP_ORDER_LOOKUP_SUB)
    public LookupResponseDto lookupOrders(@RequestBody OrderLookupRequest req,
                                          HttpServletRequest request,
                                          HttpSession session) {
        requireAjaxHeader(request);
        if (req == null) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_ORDER_VERIFY_FAILED);
        }
        String clientIp = LoginAttemptService.resolveClientIp(request);
        List<WebStoreService.GuestOrderSummary> matched = webStoreService.lookupGuestOrders(
                req.email(), req.queryPassword(), req.orderNo(), clientIp);
        for (WebStoreService.GuestOrderSummary summary : matched) {
            authorizeOrderInSession(session, summary.order().getOrderNo());
        }
        if (req.email() != null && !req.email().isBlank()) {
            session.setAttribute(ShopViewConstants.SESSION_LAST_BUYER_EMAIL, req.email().trim().toLowerCase(Locale.ROOT));
        }
        List<OrderPublicDto> dtos = matched.stream()
                .map(s -> toOrderPublicDto(s.order(), s.meta()))
                .toList();
        return new LookupResponseDto(true, dtos);
    }

    /**
     * 获取订单收银与卡密提取详情（未授权会话仅返回 {@code authorized=false}，绝不返回订单金额或卡密内容）。
     *
     * @param orderNo 订单编号
     * @param request HTTP 请求
     * @return 订单详情响应 DTO
     */
    @GetMapping(ApiPathConstants.SHOP_ORDER_DETAIL_SUB)
    public ResponseEntity<?> orderDetail(@PathVariable String orderNo, HttpServletRequest request) {
        StoreOrder order;
        try {
            order = orderService.getByOrderNo(orderNo);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of(
                    ShopViewConstants.JSON_OK, false,
                    ShopViewConstants.JSON_MESSAGE, MessageConstants.ERR_ORDER_NOT_FOUND + orderNo
            ));
        }

        HttpSession session = request.getSession(false);
        String prefillEmail = SettingKeyConstants.EMPTY;
        if (session != null) {
            Object savedEmail = session.getAttribute(ShopViewConstants.SESSION_LAST_BUYER_EMAIL);
            if (savedEmail instanceof String s && !s.isBlank()) {
                prefillEmail = s;
            }
        }

        if (!isOrderAuthorized(session, order.getOrderNo())) {
            return ResponseEntity.ok(new OrderDetailResponseDto(
                    false, order.getOrderNo(), prefillEmail, null,
                    null, null, null, null, 0L, false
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
                prefillEmail,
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
     * 在新设备或新会话中通过邮箱与订单查询密码解锁单个订单查看权限。
     *
     * @param orderNo 订单编号
     * @param req     密码解锁请求体
     * @param request HTTP 请求
     * @param session HTTP 会话
     * @return 解锁结果 JSON
     */
    @PostMapping(ApiPathConstants.SHOP_ORDER_VERIFY_SUB)
    public Map<String, Object> verifyOrder(@PathVariable String orderNo,
                                           @RequestBody OrderVerifyRequest req,
                                           HttpServletRequest request,
                                           HttpSession session) {
        requireAjaxHeader(request);
        if (req == null) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_ORDER_VERIFY_FAILED);
        }
        String clientIp = LoginAttemptService.resolveClientIp(request);
        StoreOrder verified = webStoreService.verifySingleOrderAccess(
                orderNo, req.email(), req.queryPassword(), clientIp);
        authorizeOrderInSession(session, verified.getOrderNo());
        session.setAttribute(ShopViewConstants.SESSION_LAST_BUYER_EMAIL, req.email().trim().toLowerCase(Locale.ROOT));
        return Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_MESSAGE, MessageConstants.FLASH_WEB_ORDER_UNLOCKED
        );
    }

    /**
     * Web 买家为已授权的待支付订单提交转账单号或链上 TxHash。
     *
     * @param orderNo 订单编号
     * @param req     凭证提交请求体
     * @param request HTTP 请求
     * @param session HTTP 会话
     * @return 提交结果 JSON
     */
    @PostMapping(ApiPathConstants.SHOP_ORDER_PROOF_SUB)
    public ResponseEntity<Map<String, Object>> submitProof(@PathVariable String orderNo,
                                                           @RequestBody OrderProofRequest req,
                                                           HttpServletRequest request,
                                                           HttpSession session) {
        requireAjaxHeader(request);
        if (!isOrderAuthorized(session, orderNo)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    ShopViewConstants.JSON_OK, false,
                    ShopViewConstants.JSON_MESSAGE, MessageConstants.ERR_WEB_ORDER_UNAUTHORIZED
            ));
        }
        webStoreService.submitWebOrderProof(orderNo, req == null ? null : req.proof());
        return ResponseEntity.ok(Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_MESSAGE, MessageConstants.FLASH_WEB_PROOF_SUBMITTED
        ));
    }

    /**
     * Web 买家主动取消未支付订单并释放预占库存。
     *
     * @param orderNo 订单编号
     * @param request HTTP 请求
     * @param session HTTP 会话
     * @return 取消结果 JSON
     */
    @PostMapping(ApiPathConstants.SHOP_ORDER_CANCEL_SUB)
    public ResponseEntity<Map<String, Object>> cancelOrder(@PathVariable String orderNo,
                                                           HttpServletRequest request,
                                                           HttpSession session) {
        requireAjaxHeader(request);
        if (!isOrderAuthorized(session, orderNo)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    ShopViewConstants.JSON_OK, false,
                    ShopViewConstants.JSON_MESSAGE, MessageConstants.ERR_WEB_ORDER_UNAUTHORIZED
            ));
        }
        webStoreService.cancelWebOrder(orderNo);
        return ResponseEntity.ok(Map.of(
                ShopViewConstants.JSON_OK, true,
                ShopViewConstants.JSON_MESSAGE, MessageConstants.FLASH_WEB_ORDER_CANCELLED
        ));
    }

    /**
     * 测试模式下一键触发测试订单挡板模拟支付到账。
     *
     * @param orderNo 订单编号
     * @param request HTTP 请求
     * @param session HTTP 会话
     * @return 模拟结果 JSON
     */
    @PostMapping(ApiPathConstants.SHOP_ORDER_TEST_SIMULATE_SUB)
    public ResponseEntity<Map<String, Object>> simulateTestOrder(@PathVariable String orderNo,
                                                                 HttpServletRequest request,
                                                                 HttpSession session) {
        requireAjaxHeader(request);
        if (!isOrderAuthorized(session, orderNo)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    ShopViewConstants.JSON_OK, false,
                    ShopViewConstants.JSON_MESSAGE, MessageConstants.ERR_WEB_ORDER_UNAUTHORIZED
            ));
        }
        PaymentStubService.StubResult result = webStoreService.simulateWebTestOrder(orderNo);
        String msg = String.format(MessageConstants.FLASH_STUB_SIMULATED_FMT, result.message(), result.httpStatus());
        return ResponseEntity.status(result.ok() ? HttpStatus.OK : HttpStatus.BAD_REQUEST).body(Map.of(
                ShopViewConstants.JSON_OK, result.ok(),
                ShopViewConstants.JSON_MESSAGE, msg
        ));
    }

    /**
     * 待支付收银台前端轻量轮询订单状态接口（绝不返回卡密明文）。
     *
     * @param orderNo 订单编号
     * @param request HTTP 请求
     * @return 状态摘要 JSON
     */
    @GetMapping(ApiPathConstants.SHOP_ORDER_STATUS_SUB)
    public Map<String, Object> orderStatus(@PathVariable String orderNo, HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (!isOrderAuthorized(session, orderNo)) {
            return Map.of(ShopViewConstants.JSON_AUTHORIZED, false);
        }
        try {
            StoreOrder order = orderService.getByOrderNo(orderNo);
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

    /**
     * 获取公开可见的商城公告列表（支持按公告类型过滤）。
     *
     * @param type 可选公告类型枚举
     * @return 公告列表响应 DTO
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

    /**
     * 统一捕获前台商城业务参数与状态校验异常，转换为结构化中文 JSON 响应。
     *
     * @param ex 业务校验异常
     * @return HTTP 400 错误响应（防跨站头缺失时返回 403）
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
        // 同步清理已失效商品或修正超限数量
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

    @SuppressWarnings("unchecked")
    private void authorizeOrderInSession(HttpSession session, String orderNo) {
        Object existing = session.getAttribute(ShopViewConstants.SESSION_AUTHORIZED_ORDERS);
        Set<String> set;
        if (existing instanceof Set<?>) {
            set = (Set<String>) existing;
        } else {
            set = new LinkedHashSet<>();
            session.setAttribute(ShopViewConstants.SESSION_AUTHORIZED_ORDERS, set);
        }
        set.add(orderNo);
        while (set.size() > OrderConstants.WEB_SESSION_AUTH_ORDERS_MAX) {
            Iterator<String> it = set.iterator();
            if (it.hasNext()) {
                it.next();
                it.remove();
            }
        }
    }

    @SuppressWarnings("unchecked")
    private boolean isOrderAuthorized(HttpSession session, String orderNo) {
        if (session == null || orderNo == null) {
            return false;
        }
        Object existing = session.getAttribute(ShopViewConstants.SESSION_AUTHORIZED_ORDERS);
        return (existing instanceof Set<?> set) && set.contains(orderNo);
    }

    private ProductCardDto toProductCardDto(WebStoreService.ProductCardView v) {
        ProductDetail d = v.detail();
        return new ProductCardDto(
                v.product().getId(),
                v.category().getId(),
                v.category().getName(),
                v.category().getEffectiveIcon(),
                v.product().getName(),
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
        return new AnnouncementDto(
                a.getId(),
                a.getType().name(),
                a.getType().getLabel(),
                a.getTitle(),
                a.getContent(),
                ts != null ? ts.format(DATE_SHORT_FMT) : SettingKeyConstants.EMPTY,
                ts != null ? ts.format(DATE_TIME_FMT) : SettingKeyConstants.EMPTY
        );
    }

    private OrderPublicDto toOrderPublicDto(StoreOrder o, WebOrderMeta meta) {
        return new OrderPublicDto(
                o.getOrderNo(),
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
                o.getCreatedAt() != null ? o.getCreatedAt().format(DATE_TIME_FMT) : SettingKeyConstants.EMPTY,
                o.getPaidAt() != null ? o.getPaidAt().format(DATE_TIME_FMT) : null,
                o.getDeliveredAt() != null ? o.getDeliveredAt().format(DATE_TIME_FMT) : null,
                meta != null ? meta.getEmail() : null,
                meta != null ? meta.getBuyerNote() : null
        );
    }

    // ==================== 请求与响应数据传输对象 ====================

    /** 全局初始化响应 DTO */
    public record BootstrapDto(
            String storeName,
            String storeCurrency,
            String currencySymbol,
            String botLink,
            String supportContact,
            String announceChannel,
            String helpMessage,
            int cartCount,
            AnnouncementDto pinnedNotice,
            boolean testModeEnabled
    ) {
    }

    /** 分类展示 DTO */
    public record CategoryDto(
            Long id,
            String name,
            String icon,
            String description,
            int productCount
    ) {
    }

    /** 商品金属卡展示 DTO */
    public record ProductCardDto(
            Long id,
            Long categoryId,
            String categoryName,
            String categoryIcon,
            String name,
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

    /** 公告展示 DTO */
    public record AnnouncementDto(
            Long id,
            String type,
            String typeLabel,
            String title,
            String content,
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
            List<CategoryDto> categories,
            int totalProductCount,
            List<ProductCardDto> productCards
    ) {
    }

    /** 商品详情响应 DTO */
    public record ProductDetailResponseDto(
            ProductCardDto productCard,
            List<ProductCardDto> relatedProducts
    ) {
    }

    /** 购物车条目 DTO */
    public record CartItemDto(
            ProductCardDto productCard,
            int quantity,
            String lineTotal
    ) {
    }

    /** 购物车响应 DTO */
    public record CartResponseDto(
            List<CartItemDto> items,
            int cartCount,
            String cartTotal
    ) {
    }

    /** 购物车变更请求体 */
    public record CartMutationRequest(Long productId, Integer quantity) {
    }

    /** 结算预览响应 DTO */
    public record CheckoutPreviewDto(
            ProductCardDto productCard,
            int quantity,
            String subtotal,
            List<WebStoreService.WebPayOption> payOptions,
            String defaultPayOption,
            String prefillEmail
    ) {
    }

    /** 结算提交请求体 */
    public record CheckoutSubmitRequest(
            Long productId,
            Integer quantity,
            String email,
            String queryPassword,
            String buyerNote,
            String payOption
    ) {
    }

    /** 游客查单请求体 */
    public record OrderLookupRequest(
            String email,
            String queryPassword,
            String orderNo
    ) {
    }

    /** 游客查单响应 DTO */
    public record LookupResponseDto(
            boolean ok,
            List<OrderPublicDto> orders
    ) {
    }

    /** 订单详情密码验证请求体 */
    public record OrderVerifyRequest(String email, String queryPassword) {
    }

    /** 订单付款凭证提交请求体 */
    public record OrderProofRequest(String proof) {
    }

    /** 已授权公开订单详情 DTO */
    public record OrderPublicDto(
            String orderNo,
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
            String prefillEmail,
            OrderPublicDto order,
            String usdtNetworkName,
            String usdtAddress,
            String usdtNote,
            String manualInstructions,
            long remainingSeconds,
            boolean testModeEnabled
    ) {
    }

    /** 公告列表页响应 DTO */
    public record AnnouncementsResponseDto(
            List<AnnouncementTypeDto> types,
            List<AnnouncementDto> announcements
    ) {
    }
}
