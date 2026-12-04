package com.tgstore.service;

import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.SecurityConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.constant.ShopViewConstants;
import com.tgstore.model.entity.Category;
import com.tgstore.model.entity.Product;
import com.tgstore.model.entity.ProductDetail;
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.entity.TgUser;
import com.tgstore.model.entity.WebAccount;
import com.tgstore.model.entity.WebOrderMeta;
import com.tgstore.model.enums.DeliveryType;
import com.tgstore.model.enums.PaymentMethod;
import com.tgstore.model.enums.ProductIconPreset;
import com.tgstore.model.enums.StubScenario;
import com.tgstore.model.enums.UsdtNetwork;
import com.tgstore.repository.StoreOrderRepository;
import com.tgstore.repository.WebOrderMetaRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Web 前台商城核心业务编排服务。
 * <p>负责将分类、商品、库存与扩展属性组装为流金金属卡面视图对象，提供免登录游客下单、
 * 多网络 USDT / 在线支付 / 人工转账通道组装、BCrypt 订单查询密码哈希存储与防爆破查单鉴权。</p>
 */
@Service
public class WebStoreService {

    private static final Pattern EMAIL_PATTERN = Pattern.compile(OrderConstants.EMAIL_SIMPLE_REGEX);

    private final ProductService productService;
    private final OrderService orderService;
    private final TgUserService tgUserService;
    private final SystemSettingService settingService;
    private final PaymentGatewayService paymentGatewayService;
    private final PaymentStubService paymentStubService;
    private final LoginAttemptService loginAttemptService;
    private final StoreOrderRepository storeOrderRepository;
    private final WebOrderMetaRepository webOrderMetaRepository;
    private final PasswordEncoder passwordEncoder;

    public WebStoreService(ProductService productService,
                           OrderService orderService,
                           TgUserService tgUserService,
                           SystemSettingService settingService,
                           PaymentGatewayService paymentGatewayService,
                           PaymentStubService paymentStubService,
                           LoginAttemptService loginAttemptService,
                           StoreOrderRepository storeOrderRepository,
                           WebOrderMetaRepository webOrderMetaRepository,
                           PasswordEncoder passwordEncoder) {
        this.productService = productService;
        this.orderService = orderService;
        this.tgUserService = tgUserService;
        this.settingService = settingService;
        this.paymentGatewayService = paymentGatewayService;
        this.paymentStubService = paymentStubService;
        this.loginAttemptService = loginAttemptService;
        this.storeOrderRepository = storeOrderRepository;
        this.webOrderMetaRepository = webOrderMetaRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * 根据商城货币代码解析前端展示符号（如 USD -> $、CNY -> ¥）。
     *
     * @param currencyCode 货币代码
     * @return 展示用货币符号
     */
    public String resolveCurrencySymbol(String currencyCode) {
        if (currencyCode == null || currencyCode.isBlank()) {
            return ShopViewConstants.SYMBOL_USD;
        }
        String upper = currencyCode.trim().toUpperCase(Locale.ROOT);
        return switch (upper) {
            case ShopViewConstants.CURRENCY_CNY -> ShopViewConstants.SYMBOL_CNY;
            case ShopViewConstants.CURRENCY_USD -> ShopViewConstants.SYMBOL_USD;
            case ShopViewConstants.CURRENCY_EUR -> ShopViewConstants.SYMBOL_EUR;
            case ShopViewConstants.CURRENCY_GBP -> ShopViewConstants.SYMBOL_GBP;
            default -> upper;
        };
    }

    /**
     * 查询所有已启用分类及每个分类下的已上架商品数量。
     *
     * @return 分类 ID -> 已上架商品数量映射
     */
    public Map<Long, Integer> getEnabledCategoryProductCounts() {
        List<Category> enabledCategories = productService.listEnabledCategories();
        Set<Long> enabledCatIds = new LinkedHashSet<>();
        Map<Long, Integer> counts = new LinkedHashMap<>();
        for (Category cat : enabledCategories) {
            enabledCatIds.add(cat.getId());
            counts.put(cat.getId(), 0);
        }
        for (Product p : productService.listAllProducts()) {
            if (Boolean.TRUE.equals(p.getEnabled()) && enabledCatIds.contains(p.getCategoryId())) {
                counts.merge(p.getCategoryId(), 1, Integer::sum);
            }
        }
        return counts;
    }

    /**
     * 按分类、关键词与发货类型筛选前台可售商品，并转换为流金金属卡片视图列表。
     *
     * @param categoryId     可选分类 ID
     * @param keyword        可选搜索关键词
     * @param deliveryFilter 可选发货方式过滤（AUTO / MANUAL）
     * @return 商品金属卡片视图列表
     */
    public List<ProductCardView> listCatalogCards(Long categoryId, String keyword, String deliveryFilter) {
        Map<Long, Category> enabledCategoryMap = getEnabledCategoryMap();
        List<Product> matched = productService.searchProducts(keyword, categoryId, null, true);
        Map<Long, ProductDetail> detailMap = productService.getProductDetailMap(matched);

        List<ProductCardView> cards = new ArrayList<>();
        for (Product product : matched) {
            Category category = enabledCategoryMap.get(product.getCategoryId());
            if (category == null) {
                // 所属分类被禁用时不在前台曝光
                continue;
            }
            if (ShopViewConstants.DELIVERY_FILTER_AUTO.equalsIgnoreCase(deliveryFilter)
                    && product.getDeliveryType() != DeliveryType.AUTO_CARD) {
                continue;
            }
            if (ShopViewConstants.DELIVERY_FILTER_MANUAL.equalsIgnoreCase(deliveryFilter)
                    && product.getDeliveryType() == DeliveryType.AUTO_CARD) {
                continue;
            }
            int stock = productService.getAvailableStock(product);
            cards.add(toProductCardView(product, category, detailMap.get(product.getId()), stock));
        }
        return cards;
    }

    /**
     * 按商品 ID 获取单个前台在售商品的完整卡片详情视图。
     *
     * @param productId 商品主键 ID
     * @return 商品卡片详情视图
     * @throws IllegalArgumentException 商品不存在、已下架或所属分类未启用时抛出
     */
    public ProductCardView getProductCard(Long productId) {
        Product product = productService.getProduct(productId);
        if (!Boolean.TRUE.equals(product.getEnabled())) {
            throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_DISABLED);
        }
        Category category = productService.getCategory(product.getCategoryId());
        if (!Boolean.TRUE.equals(category.getEnabled())) {
            throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_DISABLED);
        }
        ProductDetail detail = productService.getProductDetail(product.getId());
        int stock = productService.getAvailableStock(product);
        return toProductCardView(product, category, detail, stock);
    }

    /**
     * 查询同分类或全站推荐的其他在售商品卡片（排除当前浏览商品）。
     *
     * @param currentProduct 当前商品
     * @param limit          最大返回条数
     * @return 推荐商品卡片列表
     */
    public List<ProductCardView> listRelatedCards(Product currentProduct, int limit) {
        List<ProductCardView> sameCat = listCatalogCards(currentProduct.getCategoryId(), null, null);
        List<ProductCardView> result = new ArrayList<>();
        for (ProductCardView card : sameCat) {
            if (!card.product().getId().equals(currentProduct.getId())) {
                result.add(card);
                if (result.size() >= limit) {
                    return result;
                }
            }
        }
        if (result.size() < limit) {
            for (ProductCardView card : listCatalogCards(null, null, null)) {
                if (!card.product().getId().equals(currentProduct.getId())
                        && result.stream().noneMatch(existing -> existing.product().getId().equals(card.product().getId()))) {
                    result.add(card);
                    if (result.size() >= limit) {
                        break;
                    }
                }
            }
        }
        return result;
    }

    /**
     * 构建首页 Hero 右侧展示的 5 张扇形实体金属会员卡组。
     * <p>优先选取有现货的真实上架商品（确保不同金属色泽错落排布），当商城商品不足 5 件时，
     * 自动以预设流金样卡补齐，保证首次启动空库状态下的首页扇形卡组视觉依然完整饱满。</p>
     *
     * @param catalogCards 当前全部上架商品卡片
     * @return 固定长度为 5 的 Hero 扇形卡片列表（索引 0 为正中主卡，1..4 为两侧翼卡）
     */
    public List<HeroCardView> buildHeroFanCards(List<ProductCardView> catalogCards) {
        List<HeroCardView> hero = new ArrayList<>(OrderConstants.WEB_HERO_FAN_CARD_COUNT);
        if (catalogCards != null && !catalogCards.isEmpty()) {
            // 优先排入有库存商品，其次补入缺货商品
            List<ProductCardView> ordered = new ArrayList<>();
            for (ProductCardView card : catalogCards) {
                if (card.inStock()) {
                    ordered.add(card);
                }
            }
            for (ProductCardView card : catalogCards) {
                if (!card.inStock()) {
                    ordered.add(card);
                }
            }
            for (int i = 0; i < ordered.size() && hero.size() < OrderConstants.WEB_HERO_FAN_CARD_COUNT; i++) {
                ProductCardView c = ordered.get(i);
                int finishIdx = i % ShopViewConstants.CARD_FINISH_CLASSES.size();
                hero.add(new HeroCardView(
                        c.product().getId(),
                        c.product().getEffectiveIcon(),
                        c.cardBrand(),
                        c.cardMonogram(),
                        c.cardHeadline(),
                        c.cardSubtitle(),
                        c.cardSerial(),
                        ShopViewConstants.CARD_FINISH_CLASSES.get(finishIdx),
                        ShopViewConstants.CARD_FINISH_LABELS.get(finishIdx)
                ));
            }
        }
        // 商品不足 5 件时自动填充高质感展示样卡
        while (hero.size() < OrderConstants.WEB_HERO_FAN_CARD_COUNT) {
            int idx = hero.size();
            int finishIdx = idx % ShopViewConstants.CARD_FINISH_CLASSES.size();
            String brand = ShopViewConstants.HERO_FALLBACK_BRANDS.get(idx);
            hero.add(new HeroCardView(
                    null,
                    ProductIconPreset.SPARKLES.getSymbol(),
                    brand,
                    brand.substring(0, 1),
                    ShopViewConstants.HERO_FALLBACK_TITLES.get(idx),
                    ShopViewConstants.HERO_FALLBACK_SUBTITLES.get(idx),
                    ShopViewConstants.CARD_SERIAL_MASK_PREFIX
                            + String.format(ShopViewConstants.CARD_SERIAL_NUMBER_FMT, 8500 + idx),
                    ShopViewConstants.CARD_FINISH_CLASSES.get(finishIdx),
                    ShopViewConstants.CARD_FINISH_LABELS.get(finishIdx)
            ));
        }
        return hero;
    }

    /**
     * 将 Session 中的购物车映射解析为实时有效商品条目（自动剔除已下架商品并裁剪超界数量）。
     *
     * @param rawCartMap Session 中保存的 productId -> quantity 映射
     * @return 有效购物车条目列表
     */
    public List<CartItemView> resolveCartItems(Map<Long, Integer> rawCartMap) {
        if (rawCartMap == null || rawCartMap.isEmpty()) {
            return List.of();
        }
        List<CartItemView> items = new ArrayList<>();
        for (Map.Entry<Long, Integer> entry : rawCartMap.entrySet()) {
            Long productId = entry.getKey();
            Integer qty = entry.getValue();
            if (productId == null || qty == null || qty <= 0) {
                continue;
            }
            try {
                ProductCardView card = getProductCard(productId);
                if (!card.inStock()) {
                    continue;
                }
                int clampedQty = clampQuantity(card.product(), card.availableStock(), qty);
                BigDecimal lineTotal = card.product().getPrice()
                        .multiply(BigDecimal.valueOf(clampedQty))
                        .setScale(2, RoundingMode.HALF_UP);
                items.add(new CartItemView(card, clampedQty, lineTotal));
            } catch (IllegalArgumentException ignored) {
                // 商品已被下架或删除时静默忽略，不在购物车报错中断页面
            }
        }
        return items;
    }

    /**
     * 根据系统配置动态构建 Web 订单结算页可选的支付方式列表。
     * <p>站内余额支付仅适用于 Telegram 预充值会员，Web 免登游客结算展示所有已开启的外部支付通道：
     * USDT 多链收款（自动按已配置收款地址展开各链选项）、第三方在线支付、人工转账确认，
     * 以及测试模式开启时的挡板模拟支付通道。</p>
     *
     * @param subtotal 订单基础货币应付小计
     * @return 可选支付方式卡片列表
     */
    public List<WebPayOption> buildPayOptions(BigDecimal subtotal) {
        List<WebPayOption> options = new ArrayList<>();

        if (settingService.isPaymentMethodEnabled(PaymentMethod.USDT, false)) {
            BigDecimal estimatedUsdt = paymentGatewayService.calculateUsdtAmount(subtotal);
            Set<UsdtNetwork> networks = resolveAvailableUsdtNetworks();
            for (UsdtNetwork net : networks) {
                String code = OrderConstants.PAY_OPTION_USDT_PREFIX + net.getCode();
                String title = String.format(ShopViewConstants.PAY_TITLE_USDT_NETWORK_FMT,
                        net.getCode(), net.getChain());
                String sub = String.format(ShopViewConstants.PAY_SUBTITLE_USDT_FMT, estimatedUsdt.toPlainString());
                options.add(new WebPayOption(code, title, sub, ShopViewConstants.PAY_BADGE_ZERO_FEE));
            }
        }

        if (settingService.isPaymentMethodEnabled(PaymentMethod.THIRD_PARTY, false)) {
            String gatewayName = settingService.get(SettingKeyConstants.PAY_GATEWAY_NAME,
                    SettingKeyConstants.DEFAULT_GATEWAY_NAME);
            options.add(new WebPayOption(
                    OrderConstants.PAY_OPTION_THIRD_PARTY,
                    gatewayName,
                    ShopViewConstants.PAY_SUBTITLE_GATEWAY,
                    ShopViewConstants.PAY_BADGE_INSTANT
            ));
        }

        if (settingService.isPaymentMethodEnabled(PaymentMethod.MANUAL, false)) {
            String manualTitle = settingService.get(SettingKeyConstants.PAY_MANUAL_TITLE,
                    SettingKeyConstants.DEFAULT_MANUAL_TITLE);
            options.add(new WebPayOption(
                    OrderConstants.PAY_OPTION_MANUAL,
                    manualTitle,
                    ShopViewConstants.PAY_SUBTITLE_MANUAL,
                    ShopViewConstants.PAY_BADGE_MANUAL
            ));
        }

        if (settingService.isTestModeEnabled()) {
            options.add(new WebPayOption(
                    OrderConstants.PAY_OPTION_TEST_STUB,
                    ShopViewConstants.PAY_TITLE_TEST_STUB,
                    ShopViewConstants.PAY_SUBTITLE_TEST_STUB,
                    ShopViewConstants.PAY_BADGE_TEST
            ));
        }

        return options;
    }

    /**
     * 为已登录会员构建商品结算页可选支付方式（若启用站内余额且当前余额足够，置顶展示钱包余额全额抵扣选项）。
     *
     * @param subtotal       应付小计金额
     * @param memberBalance  会员当前钱包余额
     * @param currencySymbol 货币符号
     * @return 可选支付方式列表
     */
    public List<WebPayOption> buildMemberPayOptions(BigDecimal subtotal, BigDecimal memberBalance, String currencySymbol) {
        List<WebPayOption> options = new ArrayList<>();
        BigDecimal safeBalance = memberBalance == null ? BigDecimal.ZERO : memberBalance;
        if (settingService.isPaymentMethodEnabled(PaymentMethod.BALANCE, false)
                && safeBalance.compareTo(subtotal) >= 0) {
            String formattedBalance = currencySymbol + safeBalance.setScale(2, RoundingMode.HALF_UP).toPlainString();
            options.add(new WebPayOption(
                    OrderConstants.PAY_OPTION_BALANCE,
                    ShopViewConstants.PAY_TITLE_BALANCE,
                    String.format(ShopViewConstants.PAY_SUBTITLE_BALANCE_FMT, formattedBalance),
                    ShopViewConstants.PAY_BADGE_BALANCE
            ));
        }
        options.addAll(buildPayOptions(subtotal));
        return options;
    }

    /**
     * 为个人中心「我的钱包」构建余额充值可用的外部支付方式列表。
     *
     * @param previewAmount 预览参考充值金额
     * @return 可选充值渠道卡片列表
     */
    public List<WebPayOption> buildRechargePayOptions(BigDecimal previewAmount) {
        BigDecimal refAmount = (previewAmount == null || previewAmount.compareTo(BigDecimal.ZERO) <= 0)
                ? new BigDecimal("10.00")
                : previewAmount.setScale(2, RoundingMode.HALF_UP);
        List<WebPayOption> options = new ArrayList<>();

        if (settingService.isPaymentMethodEnabled(PaymentMethod.USDT, true)) {
            BigDecimal estimatedUsdt = paymentGatewayService.calculateUsdtAmount(refAmount);
            for (UsdtNetwork net : resolveAvailableUsdtNetworks()) {
                String code = OrderConstants.PAY_OPTION_USDT_PREFIX + net.getCode();
                String title = String.format(ShopViewConstants.PAY_TITLE_USDT_NETWORK_FMT,
                        net.getCode(), net.getChain());
                String sub = String.format(ShopViewConstants.PAY_SUBTITLE_USDT_FMT, estimatedUsdt.toPlainString());
                options.add(new WebPayOption(code, title, sub, ShopViewConstants.PAY_BADGE_ZERO_FEE));
            }
        }
        if (settingService.isPaymentMethodEnabled(PaymentMethod.THIRD_PARTY, true)) {
            String gatewayName = settingService.get(SettingKeyConstants.PAY_GATEWAY_NAME,
                    SettingKeyConstants.DEFAULT_GATEWAY_NAME);
            options.add(new WebPayOption(
                    OrderConstants.PAY_OPTION_THIRD_PARTY,
                    gatewayName,
                    ShopViewConstants.PAY_SUBTITLE_GATEWAY,
                    ShopViewConstants.PAY_BADGE_INSTANT
            ));
        }
        if (settingService.isPaymentMethodEnabled(PaymentMethod.MANUAL, true)) {
            String manualTitle = settingService.get(SettingKeyConstants.PAY_MANUAL_TITLE,
                    SettingKeyConstants.DEFAULT_MANUAL_TITLE);
            options.add(new WebPayOption(
                    OrderConstants.PAY_OPTION_MANUAL,
                    manualTitle,
                    ShopViewConstants.PAY_SUBTITLE_MANUAL,
                    ShopViewConstants.PAY_BADGE_MANUAL
            ));
        }
        if (settingService.isTestModeEnabled()) {
            options.add(new WebPayOption(
                    OrderConstants.PAY_OPTION_TEST_STUB,
                    ShopViewConstants.PAY_TITLE_TEST_STUB,
                    ShopViewConstants.PAY_SUBTITLE_TEST_STUB,
                    ShopViewConstants.PAY_BADGE_TEST
            ));
        }
        return options;
    }

    /**
     * 已登录会员提交商品购买结算（支持站内钱包余额即时扣款秒发卡，或创建外部待支付订单）。
     *
     * @param account       当前登录会员实体
     * @param productId     商品 ID
     * @param quantity      购买数量
     * @param buyerNote     可选买家备注
     * @param payOptionCode 选中的支付方式编码
     * @return 创建或已完成发货的订单实体
     */
    @Transactional
    public StoreOrder createMemberProductOrder(WebAccount account,
                                               Long productId,
                                               int quantity,
                                               String buyerNote,
                                               String payOptionCode) {
        String trimmedNote = normalizeBuyerNote(buyerNote);
        if (payOptionCode == null || payOptionCode.isBlank()) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_PAY_OPTION_REQUIRED);
        }
        String option = payOptionCode.trim();
        Long tgUserId = account.getTgUserId();
        StoreOrder order;

        if (OrderConstants.PAY_OPTION_BALANCE.equalsIgnoreCase(option)) {
            order = orderService.createProductOrder(tgUserId, productId, quantity, PaymentMethod.BALANCE);
        } else if (OrderConstants.PAY_OPTION_TEST_STUB.equalsIgnoreCase(option)) {
            if (!settingService.isTestModeEnabled()) {
                throw new IllegalStateException(MessageConstants.ERR_TEST_MODE_DISABLED);
            }
            PaymentMethod testBaseChannel = resolveTestStubBaseChannel();
            order = orderService.createProductOrder(tgUserId, productId, quantity, testBaseChannel);
            order = paymentStubService.markAsTestOrder(order.getId());
        } else if (option.toUpperCase(Locale.ROOT).startsWith(OrderConstants.PAY_OPTION_USDT_PREFIX)) {
            String netCode = option.substring(OrderConstants.PAY_OPTION_USDT_PREFIX.length()).trim();
            UsdtNetwork network = UsdtNetwork.fromCode(netCode);
            order = orderService.createProductOrder(tgUserId, productId, quantity, PaymentMethod.USDT, network);
        } else if (OrderConstants.PAY_OPTION_THIRD_PARTY.equalsIgnoreCase(option)) {
            order = orderService.createProductOrder(tgUserId, productId, quantity, PaymentMethod.THIRD_PARTY);
        } else if (OrderConstants.PAY_OPTION_MANUAL.equalsIgnoreCase(option)) {
            order = orderService.createProductOrder(tgUserId, productId, quantity, PaymentMethod.MANUAL);
        } else {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_PAY_OPTION_REQUIRED);
        }

        if (!trimmedNote.isEmpty()) {
            order.setAdminRemark(MessageConstants.REMARK_WEB_BUYER_NOTE_PREFIX + trimmedNote);
            order = storeOrderRepository.save(order);
        }

        // 记录订单关联的 Web 会员邮箱与备注，便于管理后台统一展示 [Web] 渠道与联系邮箱
        WebOrderMeta meta = new WebOrderMeta();
        meta.setOrderId(order.getId());
        meta.setOrderNo(order.getOrderNo());
        meta.setEmail(account.getEmail());
        meta.setPasswordHash(account.getPasswordHash());
        meta.setBuyerNote(trimmedNote.isEmpty() ? null : trimmedNote);
        meta.setCreatedAt(LocalDateTime.now());
        webOrderMetaRepository.save(meta);
        return order;
    }

    /**
     * 已登录会员在「我的钱包」创建余额充值订单。
     *
     * @param account       当前登录会员实体
     * @param amount        充值金额
     * @param payOptionCode 选中的充值通道编码
     * @param remark        可选充值备注
     * @return 创建成功的 TOP... 充值订单实体
     */
    @Transactional
    public StoreOrder createMemberRechargeOrder(WebAccount account,
                                                BigDecimal amount,
                                                String payOptionCode,
                                                String remark) {
        String trimmedNote = normalizeBuyerNote(remark);
        if (payOptionCode == null || payOptionCode.isBlank()) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_PAY_OPTION_REQUIRED);
        }
        String option = payOptionCode.trim();
        Long tgUserId = account.getTgUserId();
        StoreOrder order;

        if (OrderConstants.PAY_OPTION_TEST_STUB.equalsIgnoreCase(option)) {
            if (!settingService.isTestModeEnabled()) {
                throw new IllegalStateException(MessageConstants.ERR_TEST_MODE_DISABLED);
            }
            PaymentMethod testBaseChannel = resolveTestStubBaseChannel();
            order = orderService.createRechargeOrder(tgUserId, amount, testBaseChannel);
            order = paymentStubService.markAsTestOrder(order.getId());
        } else if (option.toUpperCase(Locale.ROOT).startsWith(OrderConstants.PAY_OPTION_USDT_PREFIX)) {
            String netCode = option.substring(OrderConstants.PAY_OPTION_USDT_PREFIX.length()).trim();
            UsdtNetwork network = UsdtNetwork.fromCode(netCode);
            order = orderService.createRechargeOrder(tgUserId, amount, PaymentMethod.USDT, network);
        } else if (OrderConstants.PAY_OPTION_THIRD_PARTY.equalsIgnoreCase(option)) {
            order = orderService.createRechargeOrder(tgUserId, amount, PaymentMethod.THIRD_PARTY);
        } else if (OrderConstants.PAY_OPTION_MANUAL.equalsIgnoreCase(option)) {
            order = orderService.createRechargeOrder(tgUserId, amount, PaymentMethod.MANUAL);
        } else {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_PAY_OPTION_REQUIRED);
        }

        if (!trimmedNote.isEmpty()) {
            order.setAdminRemark(MessageConstants.REMARK_WEB_BUYER_NOTE_PREFIX + trimmedNote);
            order = storeOrderRepository.save(order);
        }

        WebOrderMeta meta = new WebOrderMeta();
        meta.setOrderId(order.getId());
        meta.setOrderNo(order.getOrderNo());
        meta.setEmail(account.getEmail());
        meta.setPasswordHash(account.getPasswordHash());
        meta.setBuyerNote(trimmedNote.isEmpty() ? null : trimmedNote);
        meta.setCreatedAt(LocalDateTime.now());
        webOrderMetaRepository.save(meta);
        return order;
    }

    /**
     * 校验订单归属当前登录会员并返回订单实体（非本人订单抛出权限异常）。
     *
     * @param account 当前登录会员
     * @param orderNo 订单编号
     * @return 归属本人的订单实体
     */
    public StoreOrder getMemberOwnedOrder(WebAccount account, String orderNo) {
        StoreOrder order = orderService.getByOrderNo(orderNo);
        if (!order.getTgUserId().equals(account.getTgUserId())) {
            throw new IllegalStateException(MessageConstants.ERR_ORDER_NO_PERMISSION);
        }
        return order;
    }

    /**
     * 创建一笔 Web 免登游客商品订单，原子预占卡密/库存并保存 BCrypt 加密的订单查询密码。
     *
     * @param productId     商品 ID
     * @param quantity      购买数量
     * @param rawEmail      买家联系邮箱
     * @param queryPassword 买家自定义订单查询密码（明文仅用于本次 BCrypt 摘要，严禁落库或记日志）
     * @param buyerNote     可选买家备注
     * @param payOptionCode 选中的支付方式编码
     * @return 创建成功的商城订单实体
     */
    @Transactional
    public StoreOrder createWebOrder(Long productId,
                                     int quantity,
                                     String rawEmail,
                                     String queryPassword,
                                     String buyerNote,
                                     String payOptionCode) {
        String normalizedEmail = validateAndNormalizeEmail(rawEmail);
        validateQueryPassword(queryPassword);
        String trimmedNote = normalizeBuyerNote(buyerNote);

        if (payOptionCode == null || payOptionCode.isBlank()) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_PAY_OPTION_REQUIRED);
        }

        TgUser webBuyer = tgUserService.upsertWebGuestByEmail(normalizedEmail);
        StoreOrder order;
        String option = payOptionCode.trim();

        if (OrderConstants.PAY_OPTION_TEST_STUB.equalsIgnoreCase(option)) {
            if (!settingService.isTestModeEnabled()) {
                throw new IllegalStateException(MessageConstants.ERR_TEST_MODE_DISABLED);
            }
            PaymentMethod testBaseChannel = resolveTestStubBaseChannel();
            order = orderService.createProductOrder(webBuyer.getId(), productId, quantity, testBaseChannel);
            order = paymentStubService.markAsTestOrder(order.getId());
        } else if (option.toUpperCase(Locale.ROOT).startsWith(OrderConstants.PAY_OPTION_USDT_PREFIX)) {
            String netCode = option.substring(OrderConstants.PAY_OPTION_USDT_PREFIX.length()).trim();
            UsdtNetwork network = UsdtNetwork.fromCode(netCode);
            order = orderService.createProductOrder(webBuyer.getId(), productId, quantity, PaymentMethod.USDT, network);
        } else if (OrderConstants.PAY_OPTION_THIRD_PARTY.equalsIgnoreCase(option)) {
            order = orderService.createProductOrder(webBuyer.getId(), productId, quantity, PaymentMethod.THIRD_PARTY);
        } else if (OrderConstants.PAY_OPTION_MANUAL.equalsIgnoreCase(option)) {
            order = orderService.createProductOrder(webBuyer.getId(), productId, quantity, PaymentMethod.MANUAL);
        } else {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_PAY_OPTION_REQUIRED);
        }

        if (!trimmedNote.isEmpty()) {
            order.setAdminRemark(MessageConstants.REMARK_WEB_BUYER_NOTE_PREFIX + trimmedNote);
            order = storeOrderRepository.save(order);
        }

        // 将查询密码以 BCrypt 哈希持久化至一对一扩展表，供后续跨设备游客查单验证
        WebOrderMeta meta = new WebOrderMeta();
        meta.setOrderId(order.getId());
        meta.setOrderNo(order.getOrderNo());
        meta.setEmail(normalizedEmail);
        meta.setPasswordHash(passwordEncoder.encode(queryPassword));
        meta.setBuyerNote(trimmedNote.isEmpty() ? null : trimmedNote);
        meta.setCreatedAt(LocalDateTime.now());
        webOrderMetaRepository.save(meta);

        return order;
    }

    /**
     * 游客订单查询：校验联系邮箱与订单查询密码，并内置按客户端 IP + 邮箱的防爆破限流锁定。
     *
     * @param rawEmail      下单邮箱
     * @param queryPassword 订单查询密码
     * @param orderNoFilter 可选订单号精确过滤
     * @param clientIp      客户端真实 IP
     * @return 验证通过的历史订单摘要列表
     */
    public List<GuestOrderSummary> lookupGuestOrders(String rawEmail,
                                                     String queryPassword,
                                                     String orderNoFilter,
                                                     String clientIp) {
        String normalizedEmail = validateAndNormalizeEmail(rawEmail);
        if (queryPassword == null || queryPassword.isBlank()) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_ORDER_VERIFY_FAILED);
        }
        String lockKey = SecurityConstants.ORDER_LOOKUP_LOCK_KEY_PREFIX + normalizedEmail;
        if (loginAttemptService.isLocked(clientIp, lockKey)) {
            throw new IllegalStateException(MessageConstants.ERR_WEB_LOOKUP_LOCKED);
        }

        String normalizedOrderNo = (orderNoFilter == null || orderNoFilter.isBlank())
                ? null : orderNoFilter.trim();

        List<WebOrderMeta> candidates = webOrderMetaRepository.findByEmailOrderByCreatedAtDesc(normalizedEmail);
        if (normalizedOrderNo != null) {
            candidates = candidates.stream()
                    .filter(m -> m.getOrderNo().equalsIgnoreCase(normalizedOrderNo))
                    .toList();
        }

        if (candidates.isEmpty()) {
            // 若指定了订单号却未命中该邮箱，记一次失败并提示核对，防止枚举订单归属
            if (normalizedOrderNo != null) {
                loginAttemptService.recordFailure(clientIp, lockKey);
                throw new IllegalArgumentException(MessageConstants.ERR_WEB_ORDER_VERIFY_FAILED);
            }
            return List.of();
        }

        List<GuestOrderSummary> matched = new ArrayList<>();
        for (WebOrderMeta meta : candidates) {
            if (passwordEncoder.matches(queryPassword, meta.getPasswordHash())) {
                storeOrderRepository.findById(meta.getOrderId()).ifPresent(order ->
                        matched.add(new GuestOrderSummary(order, meta)));
                if (matched.size() >= OrderConstants.WEB_LOOKUP_RESULT_LIMIT) {
                    break;
                }
            }
        }

        if (matched.isEmpty()) {
            loginAttemptService.recordFailure(clientIp, lockKey);
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_ORDER_VERIFY_FAILED);
        }

        loginAttemptService.recordSuccess(clientIp, lockKey);
        return matched;
    }

    /**
     * 验证单个 Web 订单的邮箱与查询密码是否匹配（用于新设备直接打开订单链接时的密码解锁）。
     *
     * @param orderNo       订单编号
     * @param rawEmail      下单邮箱
     * @param queryPassword 订单查询密码
     * @param clientIp      客户端真实 IP
     * @return 验证通过的订单实体
     */
    public StoreOrder verifySingleOrderAccess(String orderNo,
                                              String rawEmail,
                                              String queryPassword,
                                              String clientIp) {
        String normalizedEmail = validateAndNormalizeEmail(rawEmail);
        if (queryPassword == null || queryPassword.isBlank()) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_ORDER_VERIFY_FAILED);
        }
        String lockKey = SecurityConstants.ORDER_LOOKUP_LOCK_KEY_PREFIX + normalizedEmail;
        if (loginAttemptService.isLocked(clientIp, lockKey)) {
            throw new IllegalStateException(MessageConstants.ERR_WEB_LOOKUP_LOCKED);
        }

        WebOrderMeta meta = webOrderMetaRepository.findByOrderNo(orderNo)
                .orElseThrow(() -> new IllegalArgumentException(MessageConstants.ERR_WEB_ORDER_VERIFY_FAILED));

        if (!meta.getEmail().equalsIgnoreCase(normalizedEmail)
                || !passwordEncoder.matches(queryPassword, meta.getPasswordHash())) {
            loginAttemptService.recordFailure(clientIp, lockKey);
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_ORDER_VERIFY_FAILED);
        }

        loginAttemptService.recordSuccess(clientIp, lockKey);
        return orderService.getOrder(meta.getOrderId());
    }

    /**
     * Web 买家为待支付订单提交付款凭证或链上 TxHash。
     *
     * @param orderNo 订单编号
     * @param proof   付款凭证文本
     * @return 更新后的订单
     */
    @Transactional
    public StoreOrder submitWebOrderProof(String orderNo, String proof) {
        StoreOrder order = orderService.getByOrderNo(orderNo);
        return orderService.submitPaymentProof(order.getOrderNo(), order.getTgUserId(), proof);
    }

    /**
     * Web 买家主动取消待支付订单并释放库存。
     *
     * @param orderNo 订单编号
     * @return 取消后的订单
     */
    @Transactional
    public StoreOrder cancelWebOrder(String orderNo) {
        StoreOrder order = orderService.getByOrderNo(orderNo);
        return orderService.cancelOrderByUser(order.getOrderNo(), order.getTgUserId());
    }

    /**
     * 测试模式下触发 Web 测试订单的一键挡板模拟到账。
     *
     * @param orderNo 订单编号
     * @return 模拟结果
     */
    public PaymentStubService.StubResult simulateWebTestOrder(String orderNo) {
        StoreOrder order = orderService.getByOrderNo(orderNo);
        return paymentStubService.simulate(order.getOrderNo(), order.getPaymentMethod(), StubScenario.SUCCESS);
    }

    /**
     * 按订单主键查询可选的 Web 订单扩展凭证信息（供管理后台详情页展示买家邮箱与备注）。
     *
     * @param orderId 订单主键 ID
     * @return Web 订单扩展凭证或空
     */
    public Optional<WebOrderMeta> findOrderMeta(Long orderId) {
        if (orderId == null) {
            return Optional.empty();
        }
        return webOrderMetaRepository.findById(orderId);
    }

    /**
     * 批量加载订单列表对应的 Web 扩展凭证映射（供管理后台列表展示来源渠道与邮箱）。
     *
     * @param orders 订单列表
     * @return 订单 ID -> WebOrderMeta 映射
     */
    public Map<Long, WebOrderMeta> getOrderMetaMap(List<StoreOrder> orders) {
        if (orders == null || orders.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = orders.stream().map(StoreOrder::getId).toList();
        Map<Long, WebOrderMeta> map = new HashMap<>();
        for (WebOrderMeta meta : webOrderMetaRepository.findAllById(ids)) {
            map.put(meta.getOrderId(), meta);
        }
        return map;
    }

    /**
     * 解析订单所使用的 USDT 收款网络。
     *
     * @param order 订单实体
     * @return USDT 网络枚举
     */
    public UsdtNetwork resolveOrderUsdtNetwork(StoreOrder order) {
        String payCurrency = order.getPayCurrency();
        if (payCurrency != null && payCurrency.startsWith(OrderConstants.PAY_CURRENCY_USDT_PREFIX)) {
            return UsdtNetwork.fromCode(payCurrency.substring(OrderConstants.PAY_CURRENCY_USDT_PREFIX.length()));
        }
        return UsdtNetwork.fromCode(settingService.get(SettingKeyConstants.PAY_USDT_NETWORK,
                SettingKeyConstants.DEFAULT_USDT_NETWORK));
    }

    /**
     * 解析订单对应的 USDT 收款钱包地址（未配置时返回友好提示文案）。
     *
     * @param order 订单实体
     * @return 收款地址或未配置提示
     */
    public String resolveOrderUsdtAddress(StoreOrder order) {
        String addr = paymentGatewayService.usdtAddressFor(resolveOrderUsdtNetwork(order));
        return (addr == null || addr.isBlank()) ? MessageConstants.TG_USDT_ADDRESS_UNSET : addr;
    }

    /**
     * 将购买数量裁剪在商品最小/最大限购及实时库存允许范围内。
     *
     * @param product        商品实体
     * @param availableStock 实时可用库存
     * @param requestedQty   请求数量
     * @return 合法购买数量
     */
    public int clampQuantity(Product product, int availableStock, Integer requestedQty) {
        int min = product.getMinQuantity() == null ? 1 : Math.max(1, product.getMinQuantity());
        int maxAllowed = product.getMaxQuantity() == null
                ? OrderConstants.DEFAULT_MAX_QUANTITY
                : Math.max(min, product.getMaxQuantity());
        if (availableStock > 0) {
            maxAllowed = Math.max(min, Math.min(maxAllowed, availableStock));
        }
        int q = (requestedQty == null) ? min : requestedQty;
        return Math.max(min, Math.min(maxAllowed, q));
    }

    private Map<Long, Category> getEnabledCategoryMap() {
        Map<Long, Category> map = new LinkedHashMap<>();
        for (Category cat : productService.listEnabledCategories()) {
            map.put(cat.getId(), cat);
        }
        return map;
    }

    private Set<UsdtNetwork> resolveAvailableUsdtNetworks() {
        Set<UsdtNetwork> networks = new LinkedHashSet<>();
        if (!settingService.getRaw(SettingKeyConstants.PAY_USDT_ADDRESS_POLYGON).isBlank()) {
            networks.add(UsdtNetwork.POLYGON);
        }
        if (!settingService.getRaw(SettingKeyConstants.PAY_USDT_ADDRESS_BEP20).isBlank()) {
            networks.add(UsdtNetwork.BEP20);
        }
        if (!settingService.getRaw(SettingKeyConstants.PAY_USDT_ADDRESS_TON).isBlank()) {
            networks.add(UsdtNetwork.TON);
        }
        if (!settingService.getRaw(SettingKeyConstants.PAY_USDT_ADDRESS).isBlank()) {
            UsdtNetwork defNet = UsdtNetwork.fromCode(
                    settingService.get(SettingKeyConstants.PAY_USDT_NETWORK, SettingKeyConstants.DEFAULT_USDT_NETWORK));
            networks.add(defNet);
        }
        if (networks.isEmpty()) {
            networks.add(UsdtNetwork.fromCode(
                    settingService.get(SettingKeyConstants.PAY_USDT_NETWORK, SettingKeyConstants.DEFAULT_USDT_NETWORK)));
        }
        return networks;
    }

    private PaymentMethod resolveTestStubBaseChannel() {
        if (settingService.isPaymentMethodEnabled(PaymentMethod.USDT, false)) {
            return PaymentMethod.USDT;
        }
        if (settingService.isPaymentMethodEnabled(PaymentMethod.MANUAL, false)) {
            return PaymentMethod.MANUAL;
        }
        if (settingService.isPaymentMethodEnabled(PaymentMethod.THIRD_PARTY, false)) {
            return PaymentMethod.THIRD_PARTY;
        }
        throw new IllegalStateException(MessageConstants.ERR_PAYMENT_METHOD_DISABLED);
    }

    private String validateAndNormalizeEmail(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_EMAIL_INVALID);
        }
        String normalized = rawEmail.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() > OrderConstants.WEB_EMAIL_MAX_LENGTH
                || !EMAIL_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_EMAIL_INVALID);
        }
        return normalized;
    }

    private void validateQueryPassword(String queryPassword) {
        if (queryPassword == null) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_QUERY_PASSWORD_INVALID);
        }
        int len = queryPassword.trim().length();
        if (len < SecurityConstants.MIN_ORDER_QUERY_PASSWORD_LENGTH
                || len > SecurityConstants.MAX_ORDER_QUERY_PASSWORD_LENGTH) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_QUERY_PASSWORD_INVALID);
        }
    }

    private String normalizeBuyerNote(String buyerNote) {
        if (buyerNote == null || buyerNote.isBlank()) {
            return SettingKeyConstants.EMPTY;
        }
        String trimmed = buyerNote.trim();
        if (trimmed.length() > OrderConstants.WEB_BUYER_NOTE_MAX_LENGTH) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_BUYER_NOTE_TOO_LONG);
        }
        return trimmed;
    }

    private ProductCardView toProductCardView(Product product,
                                              Category category,
                                              ProductDetail detail,
                                              int availableStock) {
        boolean inStock = availableStock > 0;
        String stockLevel;
        String stockLabel;
        if (!inStock) {
            stockLevel = ShopViewConstants.STOCK_LEVEL_OUT;
            stockLabel = ShopViewConstants.STOCK_LABEL_OUT;
        } else if (availableStock <= OrderConstants.LOW_STOCK_THRESHOLD) {
            stockLevel = ShopViewConstants.STOCK_LEVEL_LOW;
            stockLabel = String.format(ShopViewConstants.STOCK_LABEL_LOW_FMT, availableStock);
        } else {
            stockLevel = ShopViewConstants.STOCK_LEVEL_PLENTY;
            stockLabel = ShopViewConstants.STOCK_LABEL_PLENTY;
        }

        String deliveryBadge = switch (product.getDeliveryType()) {
            case AUTO_CARD -> ShopViewConstants.BADGE_DELIVERY_AUTO;
            case SUPPLIER -> ShopViewConstants.BADGE_DELIVERY_SUPPLIER;
            default -> ShopViewConstants.BADGE_DELIVERY_MANUAL;
        };

        int finishIdx = Math.floorMod(
                (category.getId().intValue() * 31 + product.getId().intValue()),
                ShopViewConstants.CARD_FINISH_CLASSES.size());
        String finishClass = ShopViewConstants.CARD_FINISH_CLASSES.get(finishIdx);
        String finishLabel = ShopViewConstants.CARD_FINISH_LABELS.get(finishIdx);

        String catName = category.getName() == null ? SettingKeyConstants.EMPTY : category.getName().trim();
        String cardBrand = catName.toUpperCase(Locale.ROOT);
        String cardMonogram = extractMonogram(catName);
        String cardHeadline = buildCardHeadline(product.getName(), catName);
        String cardSubtitle = buildCardSubtitle(product, detail);
        String cardSerial = ShopViewConstants.CARD_SERIAL_MASK_PREFIX
                + String.format(ShopViewConstants.CARD_SERIAL_NUMBER_FMT, product.getId() % 10000);

        String highlightText = buildHighlightText(product, detail);

        BigDecimal scaledPrice = product.getPrice().setScale(2, RoundingMode.HALF_UP);
        String plain = scaledPrice.toPlainString();
        int dotIdx = plain.indexOf('.');
        String intPart = dotIdx > 0 ? plain.substring(0, dotIdx) : plain;
        String decPart = dotIdx > 0 ? plain.substring(dotIdx) : SettingKeyConstants.EMPTY;

        int maxBuyable = inStock
                ? clampQuantity(product, availableStock, product.getMaxQuantity())
                : product.getMinQuantity();

        return new ProductCardView(
                product,
                category,
                detail,
                availableStock,
                inStock,
                stockLevel,
                stockLabel,
                deliveryBadge,
                highlightText,
                finishClass,
                finishLabel,
                cardBrand,
                cardMonogram,
                cardHeadline,
                cardSubtitle,
                cardSerial,
                intPart,
                decPart,
                maxBuyable
        );
    }

    private String extractMonogram(String text) {
        if (text == null || text.isBlank()) {
            return ShopViewConstants.DEFAULT_CARD_MONOGRAM;
        }
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (Character.isLetterOrDigit(ch)) {
                return String.valueOf(Character.toUpperCase(ch));
            }
        }
        return ShopViewConstants.DEFAULT_CARD_MONOGRAM;
    }

    private String buildCardHeadline(String productName, String categoryName) {
        if (productName == null || productName.isBlank()) {
            return categoryName;
        }
        String cleaned = productName.trim();
        // 若商品名前缀刚好重复分类名（忽略空格与大小写），提炼后面的核心型号词展示在卡面正中
        if (categoryName != null && !categoryName.isBlank()
                && cleaned.length() > categoryName.length() + 1
                && cleaned.toLowerCase(Locale.ROOT).startsWith(categoryName.toLowerCase(Locale.ROOT))) {
            String rest = cleaned.substring(categoryName.length()).trim();
            if (!rest.isEmpty()) {
                cleaned = rest;
            }
        }
        if (cleaned.length() > ShopViewConstants.CARD_HEADLINE_MAX_LEN) {
            return cleaned.substring(0, ShopViewConstants.CARD_HEADLINE_MAX_LEN) + ShopViewConstants.ELLIPSIS;
        }
        return cleaned;
    }

    private String buildCardSubtitle(Product product, ProductDetail detail) {
        if (detail != null) {
            List<String> parts = new ArrayList<>();
            if (detail.getForm() != null) {
                parts.add(detail.getForm().getLabel());
            }
            if (detail.getDuration() != null && !detail.getDuration().isBlank()) {
                parts.add(detail.getDuration());
            }
            if (detail.getWarranty() != null && !detail.getWarranty().isBlank()) {
                parts.add(detail.getWarranty());
            }
            if (!parts.isEmpty()) {
                return String.join(ShopViewConstants.MIDDLE_DOT_SEP, parts).toUpperCase(Locale.ROOT);
            }
        }
        return product.getDeliveryType() == DeliveryType.AUTO_CARD
                ? ShopViewConstants.CARD_SUBTITLE_AUTO
                : ShopViewConstants.CARD_SUBTITLE_MANUAL;
    }

    private String buildHighlightText(Product product, ProductDetail detail) {
        List<String> parts = new ArrayList<>();
        if (detail != null) {
            if (detail.getForm() != null) {
                parts.add(detail.getForm().getLabel());
            }
            if (detail.getDuration() != null && !detail.getDuration().isBlank()) {
                parts.add(detail.getDuration());
            }
            if (detail.getWarranty() != null && !detail.getWarranty().isBlank()) {
                parts.add(detail.getWarranty());
            }
        }
        if (!parts.isEmpty()) {
            return String.join(ShopViewConstants.MIDDLE_DOT_SEP, parts);
        }
        String desc = product.getDescription();
        if (desc != null && !desc.isBlank()) {
            String firstLine = desc.split(OrderConstants.LINE_SPLIT_REGEX)[0].trim();
            if (firstLine.length() > ShopViewConstants.HIGHLIGHT_TEXT_MAX_LEN) {
                return firstLine.substring(0, ShopViewConstants.HIGHLIGHT_TEXT_MAX_LEN) + ShopViewConstants.ELLIPSIS;
            }
            return firstLine;
        }
        return product.getDeliveryType().getLabel();
    }

    /**
     * 前台商品流金金属卡视图对象。
     */
    public record ProductCardView(
            Product product,
            Category category,
            ProductDetail detail,
            int availableStock,
            boolean inStock,
            String stockLevel,
            String stockLabel,
            String deliveryBadge,
            String highlightText,
            String finishClass,
            String finishLabel,
            String cardBrand,
            String cardMonogram,
            String cardHeadline,
            String cardSubtitle,
            String cardSerial,
            String priceIntPart,
            String priceDecPart,
            int maxBuyableQuantity
    ) {
    }

    /**
     * 首页 Hero 右侧 5 张扇形金属展示卡视图对象。
     */
    public record HeroCardView(
            Long productId,
            String icon,
            String brand,
            String monogram,
            String title,
            String subtitle,
            String serial,
            String finishClass,
            String finishLabel
    ) {
    }

    /**
     * 购物车条目视图对象。
     */
    public record CartItemView(
            ProductCardView card,
            int quantity,
            BigDecimal lineTotal
    ) {
    }

    /**
     * 结算页可选支付方式视图对象。
     */
    public record WebPayOption(
            String code,
            String title,
            String subtitle,
            String badge
    ) {
    }

    /**
     * 游客查单命中记录摘要对象。
     */
    public record GuestOrderSummary(
            StoreOrder order,
            WebOrderMeta meta
    ) {
    }
}
