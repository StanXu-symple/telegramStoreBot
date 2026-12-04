package com.tgstore.controller.shop;

import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.constant.ShopViewConstants;
import com.tgstore.model.entity.Announcement;
import com.tgstore.model.entity.Category;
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
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Web 前台商城 MVC 控制器。
 * <p>提供流金风格商城首页、商品中心、商品详情、购物车、免登游客结算、
 * 订单收银台与卡密提取、游客订单查询、公告动态及售后帮助页面。</p>
 */
@Controller
public class ShopController {

    private final ProductService productService;
    private final OrderService orderService;
    private final AnnouncementService announcementService;
    private final SystemSettingService settingService;
    private final WebStoreService webStoreService;

    public ShopController(ProductService productService,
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
     * 渲染 Web 商城首页（Hero 扇形金属卡组、分类胶囊过滤、精选目录与最新动态）。
     *
     * @param categoryId 可选分类过滤 ID
     * @param model      视图模型
     * @return 首页模板名
     */
    @GetMapping(ApiPathConstants.SHOP_HOME)
    public String home(@RequestParam(required = false) Long categoryId, Model model) {
        List<Category> categories = productService.listEnabledCategories();
        List<WebStoreService.ProductCardView> allCards = webStoreService.listCatalogCards(null, null, null);
        List<WebStoreService.ProductCardView> displayCards;
        if (categoryId != null) {
            displayCards = webStoreService.listCatalogCards(categoryId, null, null);
        } else if (allCards.size() > OrderConstants.WEB_HOME_CATALOG_LIMIT) {
            displayCards = allCards.subList(0, OrderConstants.WEB_HOME_CATALOG_LIMIT);
        } else {
            displayCards = allCards;
        }

        List<Announcement> visibleAnnouncements = announcementService.listVisibleAnnouncements();
        List<Announcement> latestNews = visibleAnnouncements.size() > OrderConstants.WEB_HOME_ANNOUNCEMENT_LIMIT
                ? visibleAnnouncements.subList(0, OrderConstants.WEB_HOME_ANNOUNCEMENT_LIMIT)
                : visibleAnnouncements;
        Announcement pinnedNotice = visibleAnnouncements.isEmpty() ? null : visibleAnnouncements.get(0);

        model.addAttribute(ShopViewConstants.ATTR_CATEGORIES, categories);
        model.addAttribute(ShopViewConstants.ATTR_CATEGORY_COUNT_MAP, webStoreService.getEnabledCategoryProductCounts());
        model.addAttribute(ShopViewConstants.ATTR_TOTAL_PRODUCT_COUNT, allCards.size());
        model.addAttribute(ShopViewConstants.ATTR_SELECTED_CATEGORY_ID, categoryId);
        model.addAttribute(ShopViewConstants.ATTR_PRODUCT_CARDS, displayCards);
        model.addAttribute(ShopViewConstants.ATTR_HERO_CARDS, webStoreService.buildHeroFanCards(allCards));
        model.addAttribute(ShopViewConstants.ATTR_ANNOUNCEMENTS, latestNews);
        model.addAttribute(ShopViewConstants.ATTR_PINNED_NOTICE, pinnedNotice);
        return ShopViewConstants.VIEW_HOME;
    }

    /**
     * 渲染商品中心页（支持左侧粘性分类栏、关键词搜索与自动/人工发货筛选）。
     *
     * @param categoryId 可选分类 ID
     * @param keyword    可选搜索关键词
     * @param delivery   可选发货方式筛选（AUTO / MANUAL）
     * @param model      视图模型
     * @return 商品中心模板名
     */
    @GetMapping(ApiPathConstants.SHOP_PRODUCTS)
    public String products(@RequestParam(required = false) Long categoryId,
                           @RequestParam(required = false) String keyword,
                           @RequestParam(required = false) String delivery,
                           Model model) {
        List<Category> categories = productService.listEnabledCategories();
        List<WebStoreService.ProductCardView> allCards = webStoreService.listCatalogCards(null, null, null);
        List<WebStoreService.ProductCardView> filteredCards = webStoreService.listCatalogCards(categoryId, keyword, delivery);

        model.addAttribute(ShopViewConstants.ATTR_CATEGORIES, categories);
        model.addAttribute(ShopViewConstants.ATTR_CATEGORY_COUNT_MAP, webStoreService.getEnabledCategoryProductCounts());
        model.addAttribute(ShopViewConstants.ATTR_TOTAL_PRODUCT_COUNT, allCards.size());
        model.addAttribute(ShopViewConstants.ATTR_SELECTED_CATEGORY_ID, categoryId);
        model.addAttribute(ShopViewConstants.ATTR_KEYWORD, keyword);
        model.addAttribute(ShopViewConstants.ATTR_SELECTED_DELIVERY, delivery);
        model.addAttribute(ShopViewConstants.ATTR_PRODUCT_CARDS, filteredCards);
        return ShopViewConstants.VIEW_PRODUCTS;
    }

    /**
     * 渲染单个商品详情与选购页（含卡面正反切换、数量步进与下单前确认书）。
     *
     * @param id                 商品 ID
     * @param model              视图模型
     * @param redirectAttributes 重定向提示属性
     * @return 商品详情模板名或重定向
     */
    @GetMapping(ApiPathConstants.SHOP_PRODUCT_DETAIL)
    public String productDetail(@PathVariable Long id,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        try {
            WebStoreService.ProductCardView card = webStoreService.getProductCard(id);
            model.addAttribute(ShopViewConstants.ATTR_PRODUCT_CARD, card);
            model.addAttribute(ShopViewConstants.ATTR_RELATED_PRODUCTS,
                    webStoreService.listRelatedCards(card.product(), ShopViewConstants.RELATED_PRODUCT_LIMIT));
            return ShopViewConstants.VIEW_PRODUCT_DETAIL;
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
            return ApiPathConstants.REDIRECT_SHOP_PRODUCTS;
        }
    }

    /**
     * 渲染浏览器会话购物车页面。
     *
     * @param session HTTP 会话
     * @param model   视图模型
     * @return 购物车模板名
     */
    @GetMapping(ApiPathConstants.SHOP_CART)
    public String cart(HttpSession session, Model model) {
        Map<Long, Integer> rawMap = getOrCreateCartMap(session);
        List<WebStoreService.CartItemView> items = webStoreService.resolveCartItems(rawMap);
        BigDecimal total = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (WebStoreService.CartItemView item : items) {
            total = total.add(item.lineTotal());
        }
        model.addAttribute(ShopViewConstants.ATTR_CART_ITEMS, items);
        model.addAttribute(ShopViewConstants.ATTR_CART_TOTAL, total);
        return ShopViewConstants.VIEW_CART;
    }

    /**
     * 将商品加入当前会话购物车。
     *
     * @param productId          商品 ID
     * @param quantity           加入数量
     * @param session            HTTP 会话
     * @param redirectAttributes 重定向提示属性
     * @return 重定向至购物车页
     */
    @PostMapping(ApiPathConstants.SHOP_CART_ADD)
    public String addToCart(@RequestParam Long productId,
                            @RequestParam(required = false) Integer quantity,
                            HttpSession session,
                            RedirectAttributes redirectAttributes) {
        try {
            WebStoreService.ProductCardView card = webStoreService.getProductCard(productId);
            if (!card.inStock()) {
                throw new IllegalStateException(MessageConstants.ERR_STOCK_INSUFFICIENT_PREFIX + 0);
            }
            Map<Long, Integer> cartMap = getOrCreateCartMap(session);
            if (!cartMap.containsKey(productId) && cartMap.size() >= OrderConstants.WEB_CART_MAX_ITEMS) {
                throw new IllegalStateException(MessageConstants.ERR_WEB_CART_LIMIT_EXCEEDED);
            }
            int current = cartMap.getOrDefault(productId, 0);
            int delta = (quantity == null || quantity < 1) ? card.product().getMinQuantity() : quantity;
            int merged = webStoreService.clampQuantity(card.product(), card.availableStock(), current + delta);
            cartMap.put(productId, merged);
            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_WEB_CART_ADDED);
            return ApiPathConstants.REDIRECT_SHOP_CART;
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
            return ApiPathConstants.REDIRECT_SHOP_PRODUCT_PREFIX + productId;
        }
    }

    /**
     * 更新购物车内某商品的数量（数量小于等于 0 时移除该商品）。
     *
     * @param productId          商品 ID
     * @param quantity           目标数量
     * @param session            HTTP 会话
     * @param redirectAttributes 重定向提示属性
     * @return 重定向至购物车页
     */
    @PostMapping(ApiPathConstants.SHOP_CART_UPDATE)
    public String updateCart(@RequestParam Long productId,
                             @RequestParam Integer quantity,
                             HttpSession session,
                             RedirectAttributes redirectAttributes) {
        Map<Long, Integer> cartMap = getOrCreateCartMap(session);
        if (quantity == null || quantity <= 0) {
            cartMap.remove(productId);
            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_WEB_CART_REMOVED);
            return ApiPathConstants.REDIRECT_SHOP_CART;
        }
        try {
            WebStoreService.ProductCardView card = webStoreService.getProductCard(productId);
            int clamped = webStoreService.clampQuantity(card.product(), card.availableStock(), quantity);
            cartMap.put(productId, clamped);
            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_WEB_CART_UPDATED);
        } catch (Exception e) {
            cartMap.remove(productId);
            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_SHOP_CART;
    }

    /**
     * 从购物车移除单个商品。
     *
     * @param productId          商品 ID
     * @param session            HTTP 会话
     * @param redirectAttributes 重定向提示属性
     * @return 重定向至购物车页
     */
    @PostMapping(ApiPathConstants.SHOP_CART_REMOVE)
    public String removeFromCart(@RequestParam Long productId,
                                 HttpSession session,
                                 RedirectAttributes redirectAttributes) {
        getOrCreateCartMap(session).remove(productId);
        redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_WEB_CART_REMOVED);
        return ApiPathConstants.REDIRECT_SHOP_CART;
    }

    /**
     * 清空购物车。
     *
     * @param session            HTTP 会话
     * @param redirectAttributes 重定向提示属性
     * @return 重定向至购物车页
     */
    @PostMapping(ApiPathConstants.SHOP_CART_CLEAR)
    public String clearCart(HttpSession session, RedirectAttributes redirectAttributes) {
        getOrCreateCartMap(session).clear();
        redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_WEB_CART_CLEARED);
        return ApiPathConstants.REDIRECT_SHOP_CART;
    }

    /**
     * 渲染订单结算页（支持立即购买传参与购物车首项快捷结算）。
     *
     * @param productId          可选商品 ID（为空时自动取购物车第一项有效商品）
     * @param quantity           可选购买数量
     * @param session            HTTP 会话
     * @param model              视图模型
     * @param redirectAttributes 重定向提示属性
     * @return 订单结算页模板名或重定向
     */
    @GetMapping(ApiPathConstants.SHOP_CHECKOUT)
    public String checkout(@RequestParam(required = false) Long productId,
                           @RequestParam(required = false) Integer quantity,
                           HttpSession session,
                           Model model,
                           RedirectAttributes redirectAttributes) {
        Long targetProductId = productId;
        Integer targetQty = quantity;
        if (targetProductId == null) {
            List<WebStoreService.CartItemView> items = webStoreService.resolveCartItems(getOrCreateCartMap(session));
            if (items.isEmpty()) {
                redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_ERROR_MESSAGE, MessageConstants.ERR_WEB_CART_EMPTY);
                return ApiPathConstants.REDIRECT_SHOP_CART;
            }
            targetProductId = items.get(0).card().product().getId();
            targetQty = items.get(0).quantity();
        }

        try {
            WebStoreService.ProductCardView card = webStoreService.getProductCard(targetProductId);
            if (!card.inStock()) {
                redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_ERROR_MESSAGE,
                        MessageConstants.ERR_STOCK_INSUFFICIENT_PREFIX + 0);
                return ApiPathConstants.REDIRECT_SHOP_PRODUCT_PREFIX + targetProductId;
            }
            int finalQty = webStoreService.clampQuantity(card.product(), card.availableStock(), targetQty);
            BigDecimal subtotal = card.product().getPrice()
                    .multiply(BigDecimal.valueOf(finalQty))
                    .setScale(2, RoundingMode.HALF_UP);
            List<WebStoreService.WebPayOption> payOptions = webStoreService.buildPayOptions(subtotal);
            String defaultPayOption = payOptions.isEmpty() ? SettingKeyConstants.EMPTY : payOptions.get(0).code();

            if (!model.containsAttribute(ShopViewConstants.ATTR_PREFILL_EMAIL)) {
                Object savedEmail = session.getAttribute(ShopViewConstants.SESSION_LAST_BUYER_EMAIL);
                if (savedEmail instanceof String emailStr && !emailStr.isBlank()) {
                    model.addAttribute(ShopViewConstants.ATTR_PREFILL_EMAIL, emailStr);
                }
            }

            model.addAttribute(ShopViewConstants.ATTR_PRODUCT_CARD, card);
            model.addAttribute(ShopViewConstants.ATTR_QUANTITY, finalQty);
            model.addAttribute(ShopViewConstants.ATTR_SUBTOTAL, subtotal);
            model.addAttribute(ShopViewConstants.ATTR_PAY_OPTIONS, payOptions);
            model.addAttribute(ShopViewConstants.ATTR_DEFAULT_PAY_OPTION, defaultPayOption);
            return ShopViewConstants.VIEW_CHECKOUT;
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
            return ApiPathConstants.REDIRECT_SHOP_PRODUCTS;
        }
    }

    /**
     * 提交订单结算表单：创建订单、预占库存、写入 BCrypt 查询密码并在当前会话授权访问该订单。
     *
     * @param productId          商品 ID
     * @param quantity           购买数量
     * @param email              联系邮箱
     * @param queryPassword      订单查询密码
     * @param buyerNote          可选买家备注
     * @param payOption          选中的支付通道编码
     * @param session            HTTP 会话
     * @param redirectAttributes 重定向提示属性
     * @return 重定向至订单收银台详情页或回退结算页
     */
    @PostMapping(ApiPathConstants.SHOP_CHECKOUT_SUBMIT)
    public String submitCheckout(@RequestParam Long productId,
                                 @RequestParam Integer quantity,
                                 @RequestParam String email,
                                 @RequestParam String queryPassword,
                                 @RequestParam(required = false) String buyerNote,
                                 @RequestParam(required = false) String payOption,
                                 HttpSession session,
                                 RedirectAttributes redirectAttributes) {
        int safeQty = (quantity == null || quantity < 1) ? 1 : quantity;
        try {
            StoreOrder created = webStoreService.createWebOrder(
                    productId, safeQty, email, queryPassword, buyerNote, payOption);
            String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
            session.setAttribute(ShopViewConstants.SESSION_LAST_BUYER_EMAIL, normalizedEmail);
            authorizeOrderInSession(session, created.getOrderNo());
            // 若该商品同时存在于会话购物车中，下单成功后自动移除对应项
            getOrCreateCartMap(session).remove(productId);

            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_WEB_ORDER_CREATED);
            return ApiPathConstants.REDIRECT_SHOP_ORDER_PREFIX + created.getOrderNo();
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
            if (email != null && !email.isBlank()) {
                redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_PREFILL_EMAIL, email.trim());
            }
            return String.format(ApiPathConstants.REDIRECT_SHOP_CHECKOUT_FMT, productId, safeQty);
        }
    }

    /**
     * 渲染游客订单查询初始页。
     *
     * @param session HTTP 会话
     * @param model   视图模型
     * @return 游客查单页模板名
     */
    @GetMapping(ApiPathConstants.SHOP_ORDER_LOOKUP)
    public String orderLookupPage(HttpSession session, Model model) {
        Object savedEmail = session.getAttribute(ShopViewConstants.SESSION_LAST_BUYER_EMAIL);
        if (savedEmail instanceof String emailStr && !emailStr.isBlank()) {
            model.addAttribute(ShopViewConstants.ATTR_PREFILL_EMAIL, emailStr);
        }
        model.addAttribute(ShopViewConstants.ATTR_SEARCH_EXECUTED, false);
        model.addAttribute(ShopViewConstants.ATTR_MATCHED_ORDERS, List.of());
        return ShopViewConstants.VIEW_ORDER_LOOKUP;
    }

    /**
     * 执行游客订单查询：校验邮箱与 BCrypt 订单密码，匹配成功后在当前会话授权直达订单详情。
     *
     * @param email         下单邮箱
     * @param queryPassword 订单查询密码
     * @param orderNo       可选订单号筛选
     * @param request       HTTP 请求（用于提取真实客户端 IP 限流防爆破）
     * @param session       HTTP 会话
     * @param model         视图模型
     * @return 游客查单页模板名
     */
    @PostMapping(ApiPathConstants.SHOP_ORDER_LOOKUP)
    public String submitOrderLookup(@RequestParam String email,
                                    @RequestParam String queryPassword,
                                    @RequestParam(required = false) String orderNo,
                                    HttpServletRequest request,
                                    HttpSession session,
                                    Model model) {
        model.addAttribute(ShopViewConstants.ATTR_PREFILL_EMAIL, email == null ? SettingKeyConstants.EMPTY : email.trim());
        model.addAttribute(ShopViewConstants.ATTR_QUERY_ORDER_NO, orderNo == null ? SettingKeyConstants.EMPTY : orderNo.trim());
        model.addAttribute(ShopViewConstants.ATTR_SEARCH_EXECUTED, true);
        try {
            String clientIp = LoginAttemptService.resolveClientIp(request);
            List<WebStoreService.GuestOrderSummary> matched =
                    webStoreService.lookupGuestOrders(email, queryPassword, orderNo, clientIp);
            for (WebStoreService.GuestOrderSummary summary : matched) {
                authorizeOrderInSession(session, summary.order().getOrderNo());
            }
            if (email != null && !email.isBlank()) {
                session.setAttribute(ShopViewConstants.SESSION_LAST_BUYER_EMAIL, email.trim().toLowerCase(Locale.ROOT));
            }
            model.addAttribute(ShopViewConstants.ATTR_MATCHED_ORDERS, matched);
        } catch (Exception e) {
            model.addAttribute(ShopViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
            model.addAttribute(ShopViewConstants.ATTR_MATCHED_ORDERS, List.of());
        }
        return ShopViewConstants.VIEW_ORDER_LOOKUP;
    }

    /**
     * 渲染订单收银台与提卡详情页。
     * <p>严格防越权：若当前浏览器会话尚未授权该订单号，模板仅拿到 {@code lockedOrderNo} 用于渲染密码验证框，
     * 绝不把 {@code StoreOrder} 或卡密内容注入页面模型。</p>
     *
     * @param orderNo            订单编号
     * @param session            HTTP 会话
     * @param model              视图模型
     * @param redirectAttributes 重定向提示属性
     * @return 订单详情模板名或重定向
     */
    @GetMapping(ApiPathConstants.SHOP_ORDER_DETAIL)
    public String orderDetail(@PathVariable String orderNo,
                              HttpSession session,
                              Model model,
                              RedirectAttributes redirectAttributes) {
        StoreOrder order;
        try {
            order = orderService.getByOrderNo(orderNo);
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_ERROR_MESSAGE, MessageConstants.ERR_ORDER_NOT_FOUND + orderNo);
            return ApiPathConstants.REDIRECT_SHOP_ORDER_LOOKUP;
        }

        if (!isOrderAuthorized(session, order.getOrderNo())) {
            model.addAttribute(ShopViewConstants.ATTR_ORDER_AUTHORIZED, false);
            model.addAttribute(ShopViewConstants.ATTR_LOCKED_ORDER_NO, order.getOrderNo());
            Object savedEmail = session.getAttribute(ShopViewConstants.SESSION_LAST_BUYER_EMAIL);
            if (savedEmail instanceof String emailStr && !emailStr.isBlank()) {
                model.addAttribute(ShopViewConstants.ATTR_PREFILL_EMAIL, emailStr);
            }
            return ShopViewConstants.VIEW_ORDER_DETAIL;
        }

        WebOrderMeta meta = webStoreService.findOrderMeta(order.getId()).orElse(null);
        UsdtNetwork usdtNetwork = webStoreService.resolveOrderUsdtNetwork(order);
        long remainingSeconds = 0L;
        if (order.getStatus() == OrderStatus.PENDING_PAYMENT && order.getExpiresAt() != null) {
            remainingSeconds = Math.max(0L, Duration.between(LocalDateTime.now(), order.getExpiresAt()).getSeconds());
        }

        model.addAttribute(ShopViewConstants.ATTR_ORDER_AUTHORIZED, true);
        model.addAttribute(ShopViewConstants.ATTR_ORDER, order);
        model.addAttribute(ShopViewConstants.ATTR_ORDER_META, meta);
        model.addAttribute(ShopViewConstants.ATTR_USDT_NETWORK_NAME, usdtNetwork.getCode());
        model.addAttribute(ShopViewConstants.ATTR_USDT_ADDRESS, webStoreService.resolveOrderUsdtAddress(order));
        model.addAttribute(ShopViewConstants.ATTR_USDT_NOTE,
                settingService.get(SettingKeyConstants.PAY_USDT_NOTE, SettingKeyConstants.DEFAULT_USDT_NOTE));
        model.addAttribute(ShopViewConstants.ATTR_MANUAL_INSTRUCTIONS,
                settingService.get(SettingKeyConstants.PAY_MANUAL_INSTRUCTIONS, SettingKeyConstants.DEFAULT_MANUAL_INSTRUCTIONS));
        model.addAttribute(ShopViewConstants.ATTR_REMAINING_SECONDS, remainingSeconds);
        model.addAttribute(ShopViewConstants.ATTR_TEST_MODE_ENABLED, settingService.isTestModeEnabled());
        return ShopViewConstants.VIEW_ORDER_DETAIL;
    }

    /**
     * 在订单详情页通过邮箱与查询密码解锁查看权限。
     *
     * @param orderNo            订单编号
     * @param email              下单邮箱
     * @param queryPassword      订单查询密码
     * @param request            HTTP 请求
     * @param session            HTTP 会话
     * @param redirectAttributes 重定向提示属性
     * @return 重定向回订单详情页
     */
    @PostMapping(ApiPathConstants.SHOP_ORDER_VERIFY)
    public String verifyOrder(@PathVariable String orderNo,
                              @RequestParam String email,
                              @RequestParam String queryPassword,
                              HttpServletRequest request,
                              HttpSession session,
                              RedirectAttributes redirectAttributes) {
        try {
            String clientIp = LoginAttemptService.resolveClientIp(request);
            StoreOrder verified = webStoreService.verifySingleOrderAccess(orderNo, email, queryPassword, clientIp);
            authorizeOrderInSession(session, verified.getOrderNo());
            session.setAttribute(ShopViewConstants.SESSION_LAST_BUYER_EMAIL, email.trim().toLowerCase(Locale.ROOT));
            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_WEB_ORDER_UNLOCKED);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_SHOP_ORDER_PREFIX + orderNo;
    }

    /**
     * Web 买家提交付款凭证（如银行转账回执号或 USDT TxHash）。
     *
     * @param orderNo            订单编号
     * @param proof              付款凭证
     * @param session            HTTP 会话
     * @param redirectAttributes 重定向提示属性
     * @return 重定向至订单详情页
     */
    @PostMapping(ApiPathConstants.SHOP_ORDER_PROOF)
    public String submitProof(@PathVariable String orderNo,
                              @RequestParam String proof,
                              HttpSession session,
                              RedirectAttributes redirectAttributes) {
        if (!isOrderAuthorized(session, orderNo)) {
            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_ERROR_MESSAGE, MessageConstants.ERR_WEB_ORDER_UNAUTHORIZED);
            return ApiPathConstants.REDIRECT_SHOP_ORDER_PREFIX + orderNo;
        }
        try {
            webStoreService.submitWebOrderProof(orderNo, proof);
            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_WEB_PROOF_SUBMITTED);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_SHOP_ORDER_PREFIX + orderNo;
    }

    /**
     * Web 买家主动取消未支付订单并释放库存。
     *
     * @param orderNo            订单编号
     * @param session            HTTP 会话
     * @param redirectAttributes 重定向提示属性
     * @return 重定向至订单详情页
     */
    @PostMapping(ApiPathConstants.SHOP_ORDER_CANCEL)
    public String cancelOrder(@PathVariable String orderNo,
                              HttpSession session,
                              RedirectAttributes redirectAttributes) {
        if (!isOrderAuthorized(session, orderNo)) {
            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_ERROR_MESSAGE, MessageConstants.ERR_WEB_ORDER_UNAUTHORIZED);
            return ApiPathConstants.REDIRECT_SHOP_ORDER_PREFIX + orderNo;
        }
        try {
            webStoreService.cancelWebOrder(orderNo);
            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_WEB_ORDER_CANCELLED);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_SHOP_ORDER_PREFIX + orderNo;
    }

    /**
     * 测试模式下一键触发挡板支付模拟到账（仅已授权会话且测试订单可用）。
     *
     * @param orderNo            订单编号
     * @param session            HTTP 会话
     * @param redirectAttributes 重定向提示属性
     * @return 重定向至订单详情页
     */
    @PostMapping(ApiPathConstants.SHOP_ORDER_TEST_SIMULATE)
    public String simulateTestOrder(@PathVariable String orderNo,
                                    HttpSession session,
                                    RedirectAttributes redirectAttributes) {
        if (!isOrderAuthorized(session, orderNo)) {
            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_ERROR_MESSAGE, MessageConstants.ERR_WEB_ORDER_UNAUTHORIZED);
            return ApiPathConstants.REDIRECT_SHOP_ORDER_PREFIX + orderNo;
        }
        try {
            PaymentStubService.StubResult result = webStoreService.simulateWebTestOrder(orderNo);
            String msg = String.format(MessageConstants.FLASH_STUB_SIMULATED_FMT, result.message(), result.httpStatus());
            if (result.ok()) {
                redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_SUCCESS_MESSAGE, msg);
            } else {
                redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_ERROR_MESSAGE, msg);
            }
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(ShopViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_SHOP_ORDER_PREFIX + orderNo;
    }

    /**
     * 待支付收银台前端轻量轮询订单状态接口（绝不返回卡密明文，状态变更后由前端刷新页面展示）。
     *
     * @param orderNo 订单编号
     * @param session HTTP 会话
     * @return 订单当前状态摘要 JSON
     */
    @GetMapping(ApiPathConstants.SHOP_ORDER_STATUS_JSON)
    @ResponseBody
    public ResponseEntity<Map<String, Object>> orderStatusJson(@PathVariable String orderNo, HttpSession session) {
        if (!isOrderAuthorized(session, orderNo)) {
            return ResponseEntity.ok(Map.of(ShopViewConstants.JSON_AUTHORIZED, false));
        }
        try {
            StoreOrder order = orderService.getByOrderNo(orderNo);
            return ResponseEntity.ok(Map.of(
                    ShopViewConstants.JSON_AUTHORIZED, true,
                    ShopViewConstants.JSON_STATUS, order.getStatus().name(),
                    ShopViewConstants.JSON_STATUS_LABEL, order.getStatus().getLabel(),
                    ShopViewConstants.JSON_COMPLETED, order.getStatus() == OrderStatus.COMPLETED,
                    ShopViewConstants.JSON_TERMINAL_OR_PAID, order.getStatus() != OrderStatus.PENDING_PAYMENT
            ));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.ok(Map.of(ShopViewConstants.JSON_AUTHORIZED, false));
        }
    }

    /**
     * 渲染商城公告与最新动态列表页。
     *
     * @param type  可选公告类型过滤
     * @param model 视图模型
     * @return 公告页模板名
     */
    @GetMapping(ApiPathConstants.SHOP_ANNOUNCEMENTS)
    public String announcements(@RequestParam(required = false) AnnouncementType type, Model model) {
        List<Announcement> allVisible = announcementService.listVisibleAnnouncements();
        List<Announcement> filtered = (type == null)
                ? allVisible
                : allVisible.stream().filter(a -> a.getType() == type).toList();
        model.addAttribute(ShopViewConstants.ATTR_ANNOUNCEMENTS, filtered);
        model.addAttribute(ShopViewConstants.ATTR_ANNOUNCEMENT_TYPES, AnnouncementType.values());
        model.addAttribute(ShopViewConstants.ATTR_SELECTED_TYPE, type);
        return ShopViewConstants.VIEW_ANNOUNCEMENTS;
    }

    /**
     * 渲染商城帮助指南、购买流程与售后政策页面。
     *
     * @return 帮助与关于页模板名
     */
    @GetMapping(ApiPathConstants.SHOP_ABOUT)
    public String about() {
        return ShopViewConstants.VIEW_ABOUT;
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
        if (!(existing instanceof Set<?> set)) {
            return false;
        }
        return set.contains(orderNo);
    }
}
