package com.tgstore.service;

import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.constant.TestStubConstants;
import com.tgstore.model.entity.CardKey;
import com.tgstore.model.entity.Product;
import com.tgstore.model.entity.ProductDetail;
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.entity.TgUser;
import com.tgstore.model.enums.BalanceLogType;
import com.tgstore.model.enums.CardDispatchMode;
import com.tgstore.model.enums.CardKeyStatus;
import com.tgstore.model.enums.DeliveryType;
import com.tgstore.model.enums.OrderStatus;
import com.tgstore.model.enums.OrderType;
import com.tgstore.model.enums.PaymentMethod;
import com.tgstore.model.enums.UsdtNetwork;
import com.tgstore.model.enums.UserStatus;
import com.tgstore.repository.CardKeyRepository;
import com.tgstore.repository.ProductDetailRepository;
import com.tgstore.repository.ProductRepository;
import com.tgstore.repository.StoreOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 商城订单全生命周期核心服务。
 * <p>涵盖商品下单、余额充值下单、库存预占/释放、凭证提交、收款确认、自动/人工发货、取消、退款及超时关闭。</p>
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private static final DateTimeFormatter ORDER_NO_TIME = DateTimeFormatter.ofPattern(OrderConstants.ORDER_NO_TIME_PATTERN);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StoreOrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final ProductDetailRepository productDetailRepository;
    private final CardKeyRepository cardKeyRepository;
    private final TgUserService tgUserService;
    private final SystemSettingService settingService;
    private final PaymentGatewayService paymentGatewayService;
    private final TelegramNotifier telegramNotifier;

    public OrderService(StoreOrderRepository orderRepository,
                        ProductRepository productRepository,
                        ProductDetailRepository productDetailRepository,
                        CardKeyRepository cardKeyRepository,
                        TgUserService tgUserService,
                        SystemSettingService settingService,
                        PaymentGatewayService paymentGatewayService,
                        TelegramNotifier telegramNotifier) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.productDetailRepository = productDetailRepository;
        this.cardKeyRepository = cardKeyRepository;
        this.tgUserService = tgUserService;
        this.settingService = settingService;
        this.paymentGatewayService = paymentGatewayService;
        this.telegramNotifier = telegramNotifier;
    }

    /**
     * 按主键 ID 查询订单。
     *
     * @param id 订单主键 ID
     * @return 订单实体
     */
    public StoreOrder getOrder(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(MessageConstants.ERR_ORDER_NOT_FOUND + id));
    }

    /**
     * 按订单编号查询订单。
     *
     * @param orderNo 唯一订单号
     * @return 订单实体
     */
    public StoreOrder getByOrderNo(String orderNo) {
        return orderRepository.findByOrderNo(orderNo)
                .orElseThrow(() -> new IllegalArgumentException(MessageConstants.ERR_ORDER_NOT_FOUND + orderNo));
    }

    /**
     * 查询全部订单或按状态筛选订单（按创建时间倒序）。
     *
     * @param status 可选状态过滤条件
     * @return 订单列表
     */
    public List<StoreOrder> listAllOrders(OrderStatus status) {
        if (status != null) {
            return orderRepository.findByStatusOrderByCreatedAtDesc(status);
        }
        return orderRepository.findAllByOrderByCreatedAtDesc();
    }

    /**
     * 查询指定用户的最近订单。
     *
     * @param tgUserId 用户主键 ID
     * @param limit    最大条数
     * @return 订单列表
     */
    public List<StoreOrder> listUserOrders(Long tgUserId, int limit) {
        return orderRepository.findByTgUserIdOrderByCreatedAtDesc(tgUserId, PageRequest.of(0, limit));
    }

    /**
     * 按订单类型（普通商品单 / 余额充值单）查询指定用户的历史订单。
     *
     * @param tgUserId  用户主键 ID
     * @param orderType 订单类型枚举
     * @param limit     最大返回条数
     * @return 订单列表
     */
    public List<StoreOrder> listUserOrdersByType(Long tgUserId, OrderType orderType, int limit) {
        return orderRepository.findByTgUserIdAndOrderTypeOrderByCreatedAtDesc(tgUserId, orderType, PageRequest.of(0, limit));
    }

    /**
     * 创建商品购买订单并原子预占库存；若选择站内余额支付则立即扣款并触发发货。
     * USDT 支付使用旧版默认网络（兼容历史调用）。
     *
     * @param tgUserId      用户主键 ID
     * @param productId     商品 ID
     * @param quantity      购买数量
     * @param paymentMethod 支付方式
     * @return 创建后的订单实体
     */
    @Transactional
    public StoreOrder createProductOrder(Long tgUserId, Long productId, int quantity, PaymentMethod paymentMethod) {
        return createProductOrder(tgUserId, productId, quantity, paymentMethod, null);
    }

    /**
     * 创建商品购买订单并原子预占库存；若选择站内余额支付则立即扣款并触发发货。
     * USDT 支付时按指定网络生成精确付款金额（换算金额 + 0.0001 后缀），15 分钟过期。
     *
     * @param tgUserId      用户主键 ID
     * @param productId     商品 ID
     * @param quantity      购买数量
     * @param paymentMethod 支付方式
     * @param usdtNetwork   USDT 收款网络（非 USDT 支付时忽略，为空则使用配置默认网络）
     * @return 创建后的订单实体
     */
    @Transactional
    public StoreOrder createProductOrder(Long tgUserId, Long productId, int quantity, PaymentMethod paymentMethod,
                                         UsdtNetwork usdtNetwork) {
        TgUser user = tgUserService.getById(tgUserId);
        if (user.getStatus() == UserStatus.BANNED) {
            throw new IllegalStateException(MessageConstants.ERR_USER_BANNED_ORDER);
        }
        if (!settingService.isPaymentMethodEnabled(paymentMethod, false)) {
            throw new IllegalStateException(MessageConstants.ERR_PAYMENT_METHOD_DISABLED);
        }

        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException(MessageConstants.ERR_PRODUCT_NOT_EXIST));
        if (!Boolean.TRUE.equals(product.getEnabled())) {
            throw new IllegalStateException(MessageConstants.ERR_PRODUCT_DISABLED);
        }
        if (quantity < product.getMinQuantity() || quantity > product.getMaxQuantity()) {
            throw new IllegalArgumentException(String.format(
                    MessageConstants.ERR_QTY_RANGE_FMT, product.getMinQuantity(), product.getMaxQuantity()));
        }

        BigDecimal totalAmount = product.getPrice()
                .multiply(BigDecimal.valueOf(quantity))
                .setScale(2, RoundingMode.HALF_UP);

        if (paymentMethod == PaymentMethod.BALANCE && user.getBalance().compareTo(totalAmount) < 0) {
            throw new IllegalStateException(String.format(
                    MessageConstants.ERR_PAY_BALANCE_INSUFFICIENT_FMT,
                    user.getBalance().toPlainString(), totalAmount.toPlainString()));
        }

        LocalDateTime now = LocalDateTime.now();
        int expireMinutes = orderExpireMinutes(paymentMethod);

        ProductDetail productDetail = productDetailRepository.findById(product.getId()).orElse(null);

        StoreOrder order = new StoreOrder();
        order.setOrderNo(generateOrderNo(OrderConstants.PREFIX_PRODUCT_ORDER));
        order.setOrderType(OrderType.PRODUCT);
        order.setTgUserId(user.getId());
        order.setProductId(product.getId());
        order.setProductName(product.getName());
        order.setUnitPrice(product.getPrice());
        order.setQuantity(quantity);
        order.setTotalAmount(totalAmount);
        order.setPaymentMethod(paymentMethod);
        order.setDeliveryType(product.getDeliveryType());
        // 下单瞬间固化商品「发货设置」中的发货留言快照，避免后续修改商品留言影响历史订单售后口径
        if (productDetail != null && productDetail.getDeliveryMessage() != null
                && !productDetail.getDeliveryMessage().isBlank()) {
            order.setDeliveryMessage(productDetail.getDeliveryMessage());
        }
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setExpiresAt(now.plusMinutes(expireMinutes));
        order.setCreatedAt(now);
        order.setUpdatedAt(now);

        configurePaymentPricing(order, paymentMethod, totalAmount, usdtNetwork);

        // 先持久化以获取订单主键，用于卡密预占绑定
        order = orderRepository.save(order);

        // 原子预占库存，并严格遵循商品「发货设置」配置的出卡顺序（旧卡先发 / 随机发卡 / 新卡先发）
        if (product.getDeliveryType() == DeliveryType.AUTO_CARD) {
            CardDispatchMode dispatchMode = productDetail != null
                    ? productDetail.getEffectiveCardDispatchMode()
                    : CardDispatchMode.FIFO;
            List<CardKey> availableCards = selectAvailableCards(product.getId(), quantity, dispatchMode);
            if (availableCards.size() < quantity) {
                throw new IllegalStateException(MessageConstants.ERR_STOCK_INSUFFICIENT_PREFIX + availableCards.size());
            }
            for (CardKey card : availableCards) {
                card.setStatus(CardKeyStatus.RESERVED);
                card.setOrderId(order.getId());
                cardKeyRepository.save(card);
            }
        } else {
            int currentStock = product.getManualStock() == null ? 0 : product.getManualStock();
            if (currentStock < quantity) {
                throw new IllegalStateException(MessageConstants.ERR_STOCK_INSUFFICIENT_PREFIX + currentStock);
            }
            product.setManualStock(currentStock - quantity);
            product.setUpdatedAt(now);
            productRepository.save(product);
        }

        if (paymentMethod == PaymentMethod.THIRD_PARTY) {
            order.setPaymentUrl(paymentGatewayService.buildThirdPartyPayUrl(order));
            order = orderRepository.save(order);
        } else if (paymentMethod == PaymentMethod.BALANCE) {
            tgUserService.changeBalance(user.getId(), totalAmount.negate(), BalanceLogType.ORDER_PAY,
                    order.getOrderNo(), MessageConstants.REMARK_BUY_PRODUCT_PREFIX + product.getName());
            order = markPaidAndDeliverInternal(order, OrderConstants.PREFIX_BALANCE_TRADE + order.getOrderNo(),
                    MessageConstants.REMARK_BALANCE_AUTO_PAY, false);
        }

        return order;
    }

    /**
     * 创建站内余额充值订单（USDT 支付使用旧版默认网络，兼容历史调用）。
     *
     * @param tgUserId      用户主键 ID
     * @param amount        充值金额
     * @param paymentMethod 充值支付方式（不允许使用站内余额）
     * @return 创建后的充值订单
     */
    @Transactional
    public StoreOrder createRechargeOrder(Long tgUserId, BigDecimal amount, PaymentMethod paymentMethod) {
        return createRechargeOrder(tgUserId, amount, paymentMethod, null);
    }

    /**
     * 创建站内余额充值订单。
     * 充值金额上下限由管理后台配置（默认 $0 ~ $500），最多 2 位小数；
     * USDT 支付时按指定网络生成精确付款金额，15 分钟过期。
     *
     * @param tgUserId      用户主键 ID
     * @param amount        充值金额
     * @param paymentMethod 充值支付方式（不允许使用站内余额）
     * @param usdtNetwork   USDT 收款网络（非 USDT 支付时忽略，为空则使用配置默认网络）
     * @return 创建后的充值订单
     */
    @Transactional
    public StoreOrder createRechargeOrder(Long tgUserId, BigDecimal amount, PaymentMethod paymentMethod,
                                          UsdtNetwork usdtNetwork) {
        TgUser user = tgUserService.getById(tgUserId);
        if (user.getStatus() == UserStatus.BANNED) {
            throw new IllegalStateException(MessageConstants.ERR_USER_BANNED_OP);
        }
        if (paymentMethod == PaymentMethod.BALANCE || !settingService.isPaymentMethodEnabled(paymentMethod, true)) {
            throw new IllegalStateException(MessageConstants.ERR_RECHARGE_METHOD_DISABLED);
        }
        BigDecimal minAmount = settingService.getBigDecimal(SettingKeyConstants.RECHARGE_MIN_AMOUNT,
                OrderConstants.DEFAULT_RECHARGE_MIN_AMOUNT);
        BigDecimal maxAmount = settingService.getBigDecimal(SettingKeyConstants.RECHARGE_MAX_AMOUNT,
                OrderConstants.DEFAULT_RECHARGE_MAX_AMOUNT);
        if (amount == null || amount.compareTo(minAmount) < 0 || amount.compareTo(maxAmount) > 0
                || amount.scale() > OrderConstants.RECHARGE_AMOUNT_SCALE) {
            throw new IllegalArgumentException(String.format(MessageConstants.ERR_RECHARGE_AMOUNT_RANGE_FMT,
                    minAmount.toPlainString(), maxAmount.toPlainString()));
        }

        BigDecimal normalized = amount.setScale(2, RoundingMode.HALF_UP);
        LocalDateTime now = LocalDateTime.now();
        int expireMinutes = orderExpireMinutes(paymentMethod);

        StoreOrder order = new StoreOrder();
        order.setOrderNo(generateOrderNo(OrderConstants.PREFIX_RECHARGE_ORDER));
        order.setOrderType(OrderType.RECHARGE);
        order.setTgUserId(user.getId());
        order.setProductName(MessageConstants.ORDER_NAME_RECHARGE);
        order.setUnitPrice(normalized);
        order.setQuantity(1);
        order.setTotalAmount(normalized);
        order.setPaymentMethod(paymentMethod);
        order.setDeliveryType(DeliveryType.BALANCE_TOPUP);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setExpiresAt(now.plusMinutes(expireMinutes));
        order.setCreatedAt(now);
        order.setUpdatedAt(now);

        configurePaymentPricing(order, paymentMethod, normalized, usdtNetwork);
        order = orderRepository.save(order);

        if (paymentMethod == PaymentMethod.THIRD_PARTY) {
            order.setPaymentUrl(paymentGatewayService.buildThirdPartyPayUrl(order));
            order = orderRepository.save(order);
        }
        return order;
    }

    /**
     * 用户提交人工转账或链上转账付款凭证，订单转入待审核状态。
     *
     * @param orderNo  订单号
     * @param tgUserId 提交用户主键 ID
     * @param proof    付款凭证内容
     * @return 更新后的订单实体
     */
    @Transactional
    public StoreOrder submitPaymentProof(String orderNo, Long tgUserId, String proof) {
        StoreOrder order = getByOrderNo(orderNo);
        if (!order.getTgUserId().equals(tgUserId)) {
            throw new IllegalStateException(MessageConstants.ERR_ORDER_NO_PERMISSION);
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT && order.getStatus() != OrderStatus.PENDING_REVIEW) {
            throw new IllegalStateException(MessageConstants.ERR_ORDER_PROOF_STATUS_PREFIX + order.getStatus().getLabel());
        }
        if (proof == null || proof.isBlank()) {
            throw new IllegalArgumentException(MessageConstants.ERR_PAYMENT_PROOF_REQUIRED);
        }
        order.setPaymentProof(proof.trim());
        order.setStatus(OrderStatus.PENDING_REVIEW);
        order.setUpdatedAt(LocalDateTime.now());
        return orderRepository.save(order);
    }

    /**
     * 幂等确认订单已收款，并自动触发余额入账、自动发卡密或进入待人工发货队列。
     *
     * @param orderNo     订单号
     * @param tradeNo     外部交易流水号 / TxHash
     * @param adminRemark 备注说明
     * @return 更新后的订单实体
     */
    @Transactional
    public StoreOrder confirmPayment(String orderNo, String tradeNo, String adminRemark) {
        StoreOrder order = getByOrderNo(orderNo);
        // 幂等保护：避免第三方支付回调重复推送导致重复入账或重复发货
        if (order.getStatus() == OrderStatus.COMPLETED || order.getStatus() == OrderStatus.PAID_WAITING_DELIVERY) {
            return order;
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT && order.getStatus() != OrderStatus.PENDING_REVIEW) {
            throw new IllegalStateException(MessageConstants.ERR_ORDER_CONFIRM_STATUS_PREFIX + order.getStatus().getLabel());
        }
        return markPaidAndDeliverInternal(order, tradeNo, adminRemark, true);
    }

    /**
     * 按主键 ID 确认收款。
     *
     * @param orderId     订单 ID
     * @param tradeNo     外部流水号
     * @param adminRemark 管理员备注
     * @return 更新后的订单实体
     */
    @Transactional
    public StoreOrder confirmPaymentById(Long orderId, String tradeNo, String adminRemark) {
        StoreOrder order = getOrder(orderId);
        return confirmPayment(order.getOrderNo(), tradeNo, adminRemark);
    }

    /**
     * 管理员对「已支付待发货」订单执行人工发货并推送 Telegram 通知。
     *
     * @param orderId         订单 ID
     * @param deliveryContent 发货内容
     * @param adminRemark     管理员备注
     * @return 完成后的订单实体
     */
    @Transactional
    public StoreOrder deliverManualOrder(Long orderId, String deliveryContent, String adminRemark) {
        StoreOrder order = getOrder(orderId);
        if (order.getStatus() != OrderStatus.PAID_WAITING_DELIVERY) {
            throw new IllegalStateException(MessageConstants.ERR_ORDER_DELIVER_STATUS_INVALID);
        }
        if (deliveryContent == null || deliveryContent.isBlank()) {
            throw new IllegalArgumentException(MessageConstants.ERR_DELIVERY_CONTENT_REQUIRED);
        }
        LocalDateTime now = LocalDateTime.now();
        order.setDeliveryContent(deliveryContent.trim());
        if (adminRemark != null && !adminRemark.isBlank()) {
            order.setAdminRemark(adminRemark.trim());
        }
        order.setStatus(OrderStatus.COMPLETED);
        order.setDeliveredAt(now);
        order.setUpdatedAt(now);
        order = orderRepository.save(order);

        TgUser user = tgUserService.getById(order.getTgUserId());
        // 供应商代发商品的发货通知明确写出供应商已完成订单
        String title = order.getDeliveryType() == DeliveryType.SUPPLIER
                ? "<b>✅ " + MessageConstants.TG_SUPPLIER_DELIVERED + "</b>"
                : "<b>✅ 订单已发货</b>";
        String msg = title + "\n\n"
                + "订单号：<code>" + TelegramTextUtil.escapeHtml(order.getOrderNo()) + "</code>\n"
                + "商品：" + TelegramTextUtil.escapeHtml(order.getProductName()) + " × " + order.getQuantity() + "\n\n"
                + "<b>发货内容：</b>\n<pre>" + TelegramTextUtil.escapeHtml(order.getDeliveryContent()) + "</pre>";
        telegramNotifier.notifyUser(user.getTelegramId(), msg);
        return order;
    }

    /**
     * 取消未支付或待审核订单，并自动释放预占卡密或人工库存。
     *
     * @param orderId    订单 ID
     * @param reason     取消原因
     * @param notifyUser 是否通过机器人推送取消通知
     * @return 取消后的订单实体
     */
    @Transactional
    public StoreOrder cancelOrder(Long orderId, String reason, boolean notifyUser) {
        StoreOrder order = getOrder(orderId);
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT && order.getStatus() != OrderStatus.PENDING_REVIEW) {
            throw new IllegalStateException(MessageConstants.ERR_ORDER_CANCEL_STATUS_PREFIX + order.getStatus().getLabel());
        }
        releaseOrderStock(order);
        order.setStatus(OrderStatus.CANCELLED);
        if (reason != null && !reason.isBlank()) {
            order.setAdminRemark(reason.trim());
        }
        order.setUpdatedAt(LocalDateTime.now());
        order = orderRepository.save(order);

        if (notifyUser) {
            TgUser user = tgUserService.getById(order.getTgUserId());
            String msg = "<b>❌ 订单已取消</b>\n\n"
                    + "订单号：<code>" + TelegramTextUtil.escapeHtml(order.getOrderNo()) + "</code>\n"
                    + "商品：" + TelegramTextUtil.escapeHtml(order.getProductName())
                    + (reason != null && !reason.isBlank() ? "\n原因：" + TelegramTextUtil.escapeHtml(reason) : SettingKeyConstants.EMPTY);
            telegramNotifier.notifyUser(user.getTelegramId(), msg);
        }
        return order;
    }

    /**
     * 用户主动取消自己名下的待支付订单。
     *
     * @param orderNo  订单号
     * @param tgUserId 用户主键 ID
     * @return 取消后的订单实体
     */
    @Transactional
    public StoreOrder cancelOrderByUser(String orderNo, Long tgUserId) {
        StoreOrder order = getByOrderNo(orderNo);
        if (!order.getTgUserId().equals(tgUserId)) {
            throw new IllegalStateException(MessageConstants.ERR_ORDER_NO_CANCEL_PERMISSION);
        }
        return cancelOrder(order.getId(), MessageConstants.REMARK_USER_CANCELLED, false);
    }

    /**
     * 对已支付或已完成的商品订单执行退款至站内余额。
     *
     * @param orderId 订单 ID
     * @param reason  退款说明
     * @return 退款后的订单实体
     */
    @Transactional
    public StoreOrder refundOrder(Long orderId, String reason) {
        StoreOrder order = getOrder(orderId);
        if (order.getOrderType() != OrderType.PRODUCT) {
            throw new IllegalStateException(MessageConstants.ERR_RECHARGE_REFUND_UNSUPPORTED);
        }
        if (order.getStatus() != OrderStatus.PAID_WAITING_DELIVERY && order.getStatus() != OrderStatus.COMPLETED) {
            throw new IllegalStateException(MessageConstants.ERR_ORDER_REFUND_STATUS_INVALID);
        }
        // 未发货的人工/供应商代发商品退款时同步回补人工库存
        if (order.getStatus() == OrderStatus.PAID_WAITING_DELIVERY
                && (order.getDeliveryType() == DeliveryType.MANUAL || order.getDeliveryType() == DeliveryType.SUPPLIER)) {
            releaseOrderStock(order);
        }
        TgUser user = tgUserService.changeBalance(
                order.getTgUserId(),
                order.getTotalAmount(),
                BalanceLogType.REFUND,
                order.getOrderNo(),
                MessageConstants.REMARK_ORDER_REFUND_PREFIX
                        + (reason == null || reason.isBlank() ? order.getOrderNo() : reason.trim())
        );
        order.setStatus(OrderStatus.REFUNDED);
        order.setAdminRemark(reason == null ? MessageConstants.REMARK_ADMIN_REFUND : reason.trim());
        order.setUpdatedAt(LocalDateTime.now());
        order = orderRepository.save(order);

        String currency = settingService.get(SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY);
        String msg = "<b>💸 订单已退款至站内余额</b>\n\n"
                + "订单号：<code>" + TelegramTextUtil.escapeHtml(order.getOrderNo()) + "</code>\n"
                + "退款金额：" + order.getTotalAmount().toPlainString() + " " + TelegramTextUtil.escapeHtml(currency) + "\n"
                + "当前余额：" + user.getBalance().toPlainString() + " " + TelegramTextUtil.escapeHtml(currency);
        telegramNotifier.notifyUser(user.getTelegramId(), msg);
        return order;
    }

    /**
     * 将一笔待支付订单标记过期关闭，并释放预占库存。
     * <p>供定时巡检与挡板支付「订单已过期」模拟场景共用：挡板场景先调本方法把订单
     * 置为过期，再投递真实回调，验证过期订单无法被确认收款。</p>
     *
     * @param orderId 订单主键 ID
     * @return 过期关闭后的订单
     */
    @Transactional
    public StoreOrder expireOrder(Long orderId) {
        StoreOrder order = getOrder(orderId);
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw new IllegalStateException(
                    MessageConstants.ERR_ORDER_EXPIRE_STATUS_PREFIX + order.getStatus().getLabel());
        }
        releaseOrderStock(order);
        order.setStatus(OrderStatus.EXPIRED);
        order.setUpdatedAt(LocalDateTime.now());
        return orderRepository.save(order);
    }

    /**
     * 定时巡检超时未支付订单，自动关闭并释放预占库存。
     */
    @Scheduled(fixedDelay = OrderConstants.EXPIRE_SCAN_FIXED_DELAY_MS)
    @Transactional
    public void expirePendingOrders() {
        List<StoreOrder> overdue = orderRepository.findByStatusAndExpiresAtBefore(
                OrderStatus.PENDING_PAYMENT, LocalDateTime.now());
        for (StoreOrder order : overdue) {
            try {
                expireOrder(order.getId());

                TgUser user = tgUserService.getById(order.getTgUserId());
                String msg = "<b>⏰ 订单已超时关闭</b>\n\n"
                        + "订单号：<code>" + TelegramTextUtil.escapeHtml(order.getOrderNo()) + "</code>\n"
                        + "商品：" + TelegramTextUtil.escapeHtml(order.getProductName()) + "\n"
                        + "如需购买请重新下单。";
                telegramNotifier.notifyUser(user.getTelegramId(), msg);
            } catch (Exception e) {
                log.error("自动关闭超时订单失败: {}", order.getOrderNo(), e);
            }
        }
    }

    private StoreOrder markPaidAndDeliverInternal(StoreOrder order, String tradeNo, String adminRemark, boolean sendNotification) {
        LocalDateTime now = LocalDateTime.now();
        order.setPaidAt(now);
        if (tradeNo != null && !tradeNo.isBlank()) {
            order.setPaymentTradeNo(tradeNo.trim());
        }
        if (adminRemark != null && !adminRemark.isBlank()) {
            order.setAdminRemark(adminRemark.trim());
        }

        TgUser user = tgUserService.getById(order.getTgUserId());
        String currency = settingService.get(SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY);

        if (order.getOrderType() == OrderType.RECHARGE) {
            // 挡板测试订单：假钱不入账——跳过真实余额变更，仅标记完成并写明测试充值，
            // 避免模拟到账污染用户真实余额
            if (order.isTestOrder()) {
                order.setStatus(OrderStatus.COMPLETED);
                order.setDeliveredAt(now);
                order.setDeliveryContent(MessageConstants.DELIVERY_TEST_RECHARGE_NOTE);
                order.setUpdatedAt(now);
                order = orderRepository.save(order);

                if (sendNotification) {
                    String msg = "<b>✅ 测试充值已完成（挡板模拟）</b>\n\n"
                            + "订单号：<code>" + TelegramTextUtil.escapeHtml(order.getOrderNo()) + "</code>\n"
                            + "充值金额：" + order.getTotalAmount().toPlainString() + " " + TelegramTextUtil.escapeHtml(currency) + "\n"
                            + "未实际入账：本次为测试模式模拟到账，余额不变。";
                    telegramNotifier.notifyUser(user.getTelegramId(), msg);
                }
                return order;
            }
            TgUser updatedUser = tgUserService.changeBalance(
                    user.getId(),
                    order.getTotalAmount(),
                    BalanceLogType.RECHARGE,
                    order.getOrderNo(),
                    MessageConstants.REMARK_RECHARGE_CREDITED
            );
            order.setStatus(OrderStatus.COMPLETED);
            order.setDeliveredAt(now);
            order.setDeliveryContent(MessageConstants.DELIVERY_RECHARGE_PREFIX
                    + order.getTotalAmount().toPlainString() + " " + currency);
            order.setUpdatedAt(now);
            order = orderRepository.save(order);

            if (sendNotification) {
                String msg = "<b>✅ 余额充值已到账</b>\n\n"
                        + "订单号：<code>" + TelegramTextUtil.escapeHtml(order.getOrderNo()) + "</code>\n"
                        + "充值金额：" + order.getTotalAmount().toPlainString() + " " + TelegramTextUtil.escapeHtml(currency) + "\n"
                        + "当前余额：" + updatedUser.getBalance().toPlainString() + " " + TelegramTextUtil.escapeHtml(currency);
                telegramNotifier.notifyUser(user.getTelegramId(), msg);
            }
            return order;
        }

        if (order.getDeliveryType() == DeliveryType.AUTO_CARD) {
            // 挡板测试订单：只发 TEST-STUB 卡密，不消耗真实卡密池——先释放下单时预占的
            // 真实卡密回可用池，再按数量生成 TEST-STUB-… 桩卡密作为发货内容
            if (order.isTestOrder()) {
                releaseOrderStock(order);
                StringBuilder stubKeys = new StringBuilder();
                for (int i = 1; i <= order.getQuantity(); i++) {
                    if (stubKeys.length() > 0) {
                        stubKeys.append(OrderConstants.NEWLINE);
                    }
                    stubKeys.append(TestStubConstants.STUB_CARD_KEY_PREFIX)
                            .append(order.getOrderNo()).append("-").append(i);
                }
                String stubOutput = stubKeys.toString();
                order.setDeliveryContent(stubOutput);
                order.setStatus(OrderStatus.COMPLETED);
                order.setDeliveredAt(now);
                order.setUpdatedAt(now);
                order = orderRepository.save(order);

                if (sendNotification) {
                    String msg = "<b>✅ 测试支付成功，自动发货完成（挡板模拟）</b>\n\n"
                            + "订单号：<code>" + TelegramTextUtil.escapeHtml(order.getOrderNo()) + "</code>\n"
                            + "商品：" + TelegramTextUtil.escapeHtml(order.getProductName()) + " × " + order.getQuantity() + "\n\n"
                            + "<b>您的测试卡密：</b>\n<pre>" + TelegramTextUtil.escapeHtml(stubOutput) + "</pre>"
                            + formatTelegramDeliveryMessageSuffix(order)
                            + "\n本次为测试模式模拟到账，未产生真实资金，未消耗真实卡密。";
                    telegramNotifier.notifyUser(user.getTelegramId(), msg);
                }
                return order;
            }
            List<CardKey> reservedCards = cardKeyRepository.findByOrderId(order.getId());
            if (reservedCards.size() < order.getQuantity()) {
                int needed = order.getQuantity() - reservedCards.size();
                CardDispatchMode dispatchMode = order.getProductId() != null
                        ? productDetailRepository.findById(order.getProductId())
                                .map(ProductDetail::getEffectiveCardDispatchMode)
                                .orElse(CardDispatchMode.FIFO)
                        : CardDispatchMode.FIFO;
                List<CardKey> extra = selectAvailableCards(order.getProductId(), needed, dispatchMode);
                reservedCards.addAll(extra);
            }
            // 若卡密池不足则平滑降级为待人工发货，避免丢单
            if (reservedCards.size() < order.getQuantity()) {
                order.setStatus(OrderStatus.PAID_WAITING_DELIVERY);
                order.setUpdatedAt(now);
                order = orderRepository.save(order);
                if (sendNotification) {
                    telegramNotifier.notifyUser(user.getTelegramId(),
                            "<b>✅ 支付成功</b>\n订单 <code>" + TelegramTextUtil.escapeHtml(order.getOrderNo())
                                    + "</code> 已确认收款，当前卡密正在补货中，管理员将尽快为您人工发货。");
                }
                return order;
            }

            for (CardKey card : reservedCards) {
                card.setStatus(CardKeyStatus.SOLD);
                card.setOrderId(order.getId());
                card.setSoldAt(now);
                cardKeyRepository.save(card);
            }
            String cardOutput = reservedCards.stream()
                    .map(CardKey::getCardContent)
                    .collect(Collectors.joining(OrderConstants.NEWLINE));
            order.setDeliveryContent(cardOutput);
            order.setStatus(OrderStatus.COMPLETED);
            order.setDeliveredAt(now);
            order.setUpdatedAt(now);
            order = orderRepository.save(order);

            if (sendNotification) {
                String msg = "<b>✅ 支付成功，自动发货完成</b>\n\n"
                        + "订单号：<code>" + TelegramTextUtil.escapeHtml(order.getOrderNo()) + "</code>\n"
                        + "商品：" + TelegramTextUtil.escapeHtml(order.getProductName()) + " × " + order.getQuantity() + "\n\n"
                        + "<b>您的卡密：</b>\n<pre>" + TelegramTextUtil.escapeHtml(cardOutput) + "</pre>"
                        + formatTelegramDeliveryMessageSuffix(order);
                telegramNotifier.notifyUser(user.getTelegramId(), msg);
            }
            return order;
        }

        // 人工/供应商代发商品：确认收款后进入待发货队列，供应商代发提示由供应商处理
        order.setStatus(OrderStatus.PAID_WAITING_DELIVERY);
        order.setUpdatedAt(now);
        order = orderRepository.save(order);

        if (sendNotification) {
            String waitingText = order.getDeliveryType() == DeliveryType.SUPPLIER
                    ? MessageConstants.TG_SUPPLIER_PENDING + "，请稍候。"
                    : "管理员确认后将第一时间通过机器人发送发货内容。";
            String msg = "<b>✅ 支付成功，等待发货</b>\n\n"
                    + "订单号：<code>" + TelegramTextUtil.escapeHtml(order.getOrderNo()) + "</code>\n"
                    + "商品：" + TelegramTextUtil.escapeHtml(order.getProductName()) + " × " + order.getQuantity() + "\n"
                    + waitingText;
            telegramNotifier.notifyUser(user.getTelegramId(), msg);
        }
        return order;
    }

    /**
     * 检查指定 TxHash 是否已被另一订单使用。
     * <p>payment_trade_no 仅在确认收款时写入，因此只要存在持有该 TxHash 的其他订单，
     * 即视为该笔链上转账已被消费，禁止用同一 TxHash 确认第二单（见 H3）。
     * 同一订单的重复回调（excludeOrderNo 与持有订单相同）不在此限，由 confirmPayment
     * 的幂等保护处理。</p>
     *
     * @param txHash         链上交易哈希
     * @param excludeOrderNo 排除的订单号（同一订单的重放回调放行，可为空）
     * @return 该 TxHash 是否已被其他订单使用
     */
    public boolean isTxHashAlreadyUsed(String txHash, String excludeOrderNo) {
        if (txHash == null || txHash.isBlank()) {
            return false;
        }
        Optional<StoreOrder> found = orderRepository.findByPaymentTradeNo(txHash.trim());
        if (found.isEmpty()) {
            return false;
        }
        return excludeOrderNo == null || !excludeOrderNo.equals(found.get().getOrderNo());
    }

    /**
     * 按（网络，精确金额）匹配待支付 USDT 订单并确认收款。
     * <p>监听方收到链上转账后调用本方法：同一网络下精确金额唯一，因此命中即为该单；
     * 若同金额出现多单（理论上不应发生），取最早创建的一单。未命中时返回空，
     * 不产生任何状态变更。原 TxHash 回调方式仍保留作兼容。
     * TxHash 必填：缺失或已被其他订单使用时拒绝确认（见 H3）。</p>
     *
     * @param network 收款网络
     * @param amount  链上到账精确金额
     * @param txHash  链上交易哈希（必填，用于去重）
     * @return 匹配并确认的订单，未匹配返回空
     */
    @Transactional
    public Optional<StoreOrder> confirmPaymentByExactAmount(UsdtNetwork network, BigDecimal amount, String txHash) {
        if (network == null || amount == null) {
            return Optional.empty();
        }
        if (txHash == null || txHash.isBlank()) {
            throw new IllegalArgumentException(MessageConstants.ERR_TX_HASH_REQUIRED);
        }
        if (isTxHashAlreadyUsed(txHash, null)) {
            throw new IllegalStateException(MessageConstants.ERR_TX_HASH_REUSED);
        }
        String payCurrency = OrderConstants.PAY_CURRENCY_USDT_PREFIX + network.getCode();
        List<StoreOrder> candidates = orderRepository.findByStatusAndPayCurrencyAndPayAmount(
                OrderStatus.PENDING_PAYMENT, payCurrency, amount.setScale(4, RoundingMode.HALF_UP));
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        // 同金额多单时取最早创建的一单
        candidates.sort((a, b) -> a.getCreatedAt().compareTo(b.getCreatedAt()));
        StoreOrder order = candidates.get(0);
        return Optional.of(confirmPayment(order.getOrderNo(), txHash, MessageConstants.REMARK_USDT_EXACT_MATCH));
    }

    private void releaseOrderStock(StoreOrder order) {
        if (order.getOrderType() != OrderType.PRODUCT || order.getProductId() == null) {
            return;
        }
        if (order.getDeliveryType() == DeliveryType.AUTO_CARD) {
            List<CardKey> reserved = cardKeyRepository.findByOrderId(order.getId());
            for (CardKey card : reserved) {
                if (card.getStatus() == CardKeyStatus.RESERVED) {
                    card.setStatus(CardKeyStatus.AVAILABLE);
                    card.setOrderId(null);
                    cardKeyRepository.save(card);
                }
            }
        } else if (order.getDeliveryType() == DeliveryType.MANUAL || order.getDeliveryType() == DeliveryType.SUPPLIER) {
            // 人工发货与供应商代发共用人工库存计数
            productRepository.findById(order.getProductId()).ifPresent(product -> {
                product.setManualStock((product.getManualStock() == null ? 0 : product.getManualStock()) + order.getQuantity());
                product.setUpdatedAt(LocalDateTime.now());
                productRepository.save(product);
            });
        }
    }

    /**
     * 按商品「发货设置」指定的出卡顺序（旧卡先发 / 随机发卡 / 新卡先发）从可用池中提取指定数量卡密。
     * <p>注意：仅从 {@link CardKeyStatus#AVAILABLE} 状态中提取，{@link CardKeyStatus#LOCKED} 锁定卡密不会参与发货。</p>
     */
    private List<CardKey> selectAvailableCards(Long productId, int count, CardDispatchMode dispatchMode) {
        if (productId == null || count <= 0) {
            return List.of();
        }
        CardDispatchMode mode = dispatchMode != null ? dispatchMode : CardDispatchMode.FIFO;
        return switch (mode) {
            case FIFO -> cardKeyRepository.findByProductIdAndStatusOrderByIdAsc(
                    productId, CardKeyStatus.AVAILABLE, PageRequest.of(0, count));
            case LIFO -> cardKeyRepository.findByProductIdAndStatusOrderByIdDesc(
                    productId, CardKeyStatus.AVAILABLE, PageRequest.of(0, count));
            case RANDOM -> {
                List<CardKey> pool = new ArrayList<>(
                        cardKeyRepository.findByProductIdAndStatus(productId, CardKeyStatus.AVAILABLE));
                if (pool.size() <= count) {
                    yield pool;
                }
                Collections.shuffle(pool, RANDOM);
                yield new ArrayList<>(pool.subList(0, count));
            }
        };
    }

    /**
     * 格式化 Telegram 发货通知附带的发货留言区块（做 HTML 转义防护，为空时返回空串）。
     */
    private String formatTelegramDeliveryMessageSuffix(StoreOrder order) {
        if (order.getDeliveryMessage() == null || order.getDeliveryMessage().isBlank()) {
            return SettingKeyConstants.EMPTY;
        }
        return MessageConstants.TG_DELIVERY_MESSAGE_TITLE
                + TelegramTextUtil.escapeHtml(order.getDeliveryMessage());
    }

    /**
     * 计算订单过期时间：USDT 订单使用精确金额专属过期（默认 15 分钟），其余订单使用通用过期。
     *
     * @param paymentMethod 支付方式
     * @return 过期分钟数
     */
    private int orderExpireMinutes(PaymentMethod paymentMethod) {
        if (paymentMethod == PaymentMethod.USDT) {
            return paymentGatewayService.usdtExpireMinutes();
        }
        return Math.max(OrderConstants.MIN_EXPIRE_MINUTES,
                settingService.getInt(SettingKeyConstants.STORE_ORDER_EXPIRE_MINUTES, OrderConstants.DEFAULT_EXPIRE_MINUTES));
    }

    /**
     * 计算订单应付金额与计价币种。
     * USDT 支付使用精确金额（换算金额 + 0.0001 后缀，4 位小数）与网络后缀币种，
     * 其余支付方式按原价与商城基础货币计价。
     *
     * @param order         订单实体
     * @param paymentMethod 支付方式
     * @param totalAmount   订单总价（基础货币）
     * @param usdtNetwork   USDT 收款网络（非 USDT 支付时忽略，为空则使用配置默认网络）
     */
    private void configurePaymentPricing(StoreOrder order, PaymentMethod paymentMethod, BigDecimal totalAmount,
                                         UsdtNetwork usdtNetwork) {
        String storeCurrency = settingService.get(SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY);
        if (paymentMethod == PaymentMethod.USDT) {
            UsdtNetwork network = usdtNetwork != null ? usdtNetwork
                    : UsdtNetwork.fromCode(settingService.get(SettingKeyConstants.PAY_USDT_NETWORK,
                    SettingKeyConstants.DEFAULT_USDT_NETWORK));
            order.setPayAmount(paymentGatewayService.calculateUsdtExactAmount(totalAmount, network));
            order.setPayCurrency(OrderConstants.PAY_CURRENCY_USDT_PREFIX + network.getCode());
        } else {
            order.setPayAmount(totalAmount);
            order.setPayCurrency(storeCurrency);
        }
    }

    private String generateOrderNo(String prefix) {
        String alphabet = OrderConstants.ORDER_NO_RANDOM_ALPHABET;
        StringBuilder suffix = new StringBuilder(OrderConstants.ORDER_NO_RANDOM_SUFFIX_LENGTH);
        for (int i = 0; i < OrderConstants.ORDER_NO_RANDOM_SUFFIX_LENGTH; i++) {
            suffix.append(alphabet.charAt(RANDOM.nextInt(alphabet.length())));
        }
        return prefix + LocalDateTime.now().format(ORDER_NO_TIME) + suffix;
    }
}
