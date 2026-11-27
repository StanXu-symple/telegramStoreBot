package com.tgstore.telegram;

import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.constant.TelegramCallbackConstants;
import com.tgstore.constant.TelegramCommandConstants;
import com.tgstore.constant.UserActionConstants;
import com.tgstore.model.entity.Category;
import com.tgstore.model.entity.Product;
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.entity.TgUser;
import com.tgstore.model.enums.OrderStatus;
import com.tgstore.model.enums.PaymentMethod;
import com.tgstore.model.enums.UserStatus;
import com.tgstore.service.OrderService;
import com.tgstore.service.ProductService;
import com.tgstore.service.SystemSettingService;
import com.tgstore.service.TelegramTextUtil;
import com.tgstore.service.TgUserService;
import com.tgstore.telegram.TelegramDtos.CallbackQuery;
import com.tgstore.telegram.TelegramDtos.InlineKeyboardButton;
import com.tgstore.telegram.TelegramDtos.InlineKeyboardMarkup;
import com.tgstore.telegram.TelegramDtos.Message;
import com.tgstore.telegram.TelegramDtos.TgApiUser;
import com.tgstore.telegram.TelegramDtos.Update;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Telegram 商城机器人交互核心调度服务。
 * <p>负责处理斜杠指令、Inline Keyboard 回调点击以及多步会话文本/截图输入。</p>
 */
@Service
public class TelegramBotUpdateService {

    private static final Logger log = LoggerFactory.getLogger(TelegramBotUpdateService.class);
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern(OrderConstants.DISPLAY_TIME_PATTERN);

    private final TelegramApiClient apiClient;
    private final TgUserService tgUserService;
    private final ProductService productService;
    private final OrderService orderService;
    private final SystemSettingService settingService;

    public TelegramBotUpdateService(TelegramApiClient apiClient,
                                    TgUserService tgUserService,
                                    ProductService productService,
                                    OrderService orderService,
                                    SystemSettingService settingService) {
        this.apiClient = apiClient;
        this.tgUserService = tgUserService;
        this.productService = productService;
        this.orderService = orderService;
        this.settingService = settingService;
    }

    /**
     * 统一分发 Telegram Webhook 推送的 Update 事件。
     *
     * @param update Telegram 更新事件
     */
    public void handleUpdate(Update update) {
        if (update.message() != null) {
            handleMessage(update.message());
        } else if (update.callbackQuery() != null) {
            handleCallback(update.callbackQuery());
        }
    }

    private void handleMessage(Message message) {
        if (message.from() == null || message.chat() == null) {
            return;
        }
        Long chatId = message.chat().id();
        TgUser user = syncUser(message.from());
        if (user.getStatus() == UserStatus.BANNED) {
            apiClient.sendMessage(chatId, MessageConstants.TG_USER_BANNED_MSG, null);
            return;
        }

        String text = message.text() != null ? message.text().trim() : SettingKeyConstants.EMPTY;
        if (text.startsWith(TelegramCommandConstants.COMMAND_PREFIX)) {
            tgUserService.clearPendingAction(user.getId());
            String cmd = text.split(TelegramCommandConstants.WHITESPACE_SPLIT_REGEX)[0].toLowerCase();
            int atIdx = cmd.indexOf(TelegramCommandConstants.BOT_MENTION_SEPARATOR);
            if (atIdx > 0) {
                cmd = cmd.substring(0, atIdx);
            }
            switch (cmd) {
                case TelegramCommandConstants.CMD_START, TelegramCommandConstants.CMD_MENU -> sendMainMenu(chatId, null);
                case TelegramCommandConstants.CMD_SHOP -> sendCategories(chatId, null);
                case TelegramCommandConstants.CMD_ORDERS -> sendUserOrders(chatId, null, user);
                case TelegramCommandConstants.CMD_PROFILE -> sendProfile(chatId, null, user);
                case TelegramCommandConstants.CMD_RECHARGE -> sendRechargeAmounts(chatId, null, user);
                case TelegramCommandConstants.CMD_HELP -> sendHelp(chatId, null);
                case TelegramCommandConstants.CMD_CANCEL ->
                        apiClient.sendMessage(chatId, MessageConstants.TG_CANCELLED_INPUT, mainMenuKeyboard());
                default -> sendMainMenu(chatId, null);
            }
            return;
        }

        if (user.getPendingAction() != null && !user.getPendingAction().isBlank()) {
            handlePendingInput(chatId, user, message);
            return;
        }

        sendMainMenu(chatId, null);
    }

    private void handlePendingInput(Long chatId, TgUser user, Message message) {
        String action = user.getPendingAction();
        String payload = user.getPendingPayload();

        switch (action) {
            case UserActionConstants.SUBMIT_PROOF -> {
                String proof = extractProofText(message);
                if (proof.isBlank()) {
                    apiClient.sendMessage(chatId, MessageConstants.TG_ASK_PROOF_RETRY, null);
                    return;
                }
                try {
                    StoreOrder order = orderService.submitPaymentProof(payload, user.getId(), proof);
                    tgUserService.clearPendingAction(user.getId());
                    String msg = "<b>✅ 付款凭证已提交</b>\n\n"
                            + "订单号：<code>" + esc(order.getOrderNo()) + "</code>\n"
                            + "凭证内容：" + esc(proof) + "\n"
                            + "当前状态：<b>" + esc(order.getStatus().getLabel()) + "</b>\n\n"
                            + "管理员审核通过后将自动为您处理并发送通知。";
                    apiClient.sendMessage(chatId, msg, orderDetailKeyboard(order));
                } catch (Exception e) {
                    apiClient.sendMessage(chatId, "❌ 提交失败：" + esc(e.getMessage()), mainMenuKeyboard());
                    tgUserService.clearPendingAction(user.getId());
                }
            }
            case UserActionConstants.CUSTOM_QTY -> {
                try {
                    int qty = Integer.parseInt(message.text() == null ? SettingKeyConstants.EMPTY : message.text().trim());
                    Long productId = Long.parseLong(payload);
                    tgUserService.clearPendingAction(user.getId());
                    sendPaymentMethodChooser(chatId, null, user, productId, qty);
                } catch (NumberFormatException e) {
                    apiClient.sendMessage(chatId, MessageConstants.TG_INVALID_QTY_RETRY, null);
                } catch (Exception e) {
                    tgUserService.clearPendingAction(user.getId());
                    apiClient.sendMessage(chatId, "❌ " + esc(e.getMessage()), mainMenuKeyboard());
                }
            }
            case UserActionConstants.CUSTOM_RECHARGE -> {
                try {
                    BigDecimal amount = new BigDecimal(message.text() == null ? SettingKeyConstants.EMPTY : message.text().trim());
                    if (amount.compareTo(BigDecimal.ONE) < 0 || amount.compareTo(OrderConstants.MAX_RECHARGE_AMOUNT) > 0) {
                        apiClient.sendMessage(chatId, MessageConstants.TG_RECHARGE_RANGE_RETRY, null);
                        return;
                    }
                    tgUserService.clearPendingAction(user.getId());
                    sendRechargeMethodChooser(chatId, null, amount);
                } catch (NumberFormatException e) {
                    apiClient.sendMessage(chatId, MessageConstants.TG_INVALID_RECHARGE_RETRY, null);
                }
            }
            default -> {
                tgUserService.clearPendingAction(user.getId());
                sendMainMenu(chatId, null);
            }
        }
    }

    private void handleCallback(CallbackQuery cb) {
        if (cb.from() == null || cb.message() == null || cb.message().chat() == null) {
            return;
        }
        Long chatId = cb.message().chat().id();
        Long messageId = cb.message().messageId();
        TgUser user = syncUser(cb.from());

        if (user.getStatus() == UserStatus.BANNED) {
            apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_USER_BANNED_ALERT, true);
            return;
        }

        String data = cb.data() == null ? SettingKeyConstants.EMPTY : cb.data();
        try {
            if (TelegramCallbackConstants.MENU_HOME.equals(data)) {
                tgUserService.clearPendingAction(user.getId());
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendMainMenu(chatId, messageId);
            } else if (TelegramCallbackConstants.MENU_CATEGORIES.equals(data)) {
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendCategories(chatId, messageId);
            } else if (TelegramCallbackConstants.MENU_PROFILE.equals(data)) {
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendProfile(chatId, messageId, user);
            } else if (TelegramCallbackConstants.MENU_ORDERS.equals(data)) {
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendUserOrders(chatId, messageId, user);
            } else if (TelegramCallbackConstants.MENU_RECHARGE.equals(data)) {
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendRechargeAmounts(chatId, messageId, user);
            } else if (TelegramCallbackConstants.MENU_HELP.equals(data)) {
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendHelp(chatId, messageId);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_CATEGORY)) {
                Long catId = Long.parseLong(data.substring(TelegramCallbackConstants.PREFIX_CATEGORY.length()));
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendProductsByCategory(chatId, messageId, catId);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_PRODUCT)) {
                Long prodId = Long.parseLong(data.substring(TelegramCallbackConstants.PREFIX_PRODUCT.length()));
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendProductDetail(chatId, messageId, prodId);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_BUY_QTY)) {
                String[] parts = data.split(TelegramCallbackConstants.DELIMITER);
                Long prodId = Long.parseLong(parts[1]);
                if (TelegramCallbackConstants.OPTION_CUSTOM.equals(parts[2])) {
                    tgUserService.setPendingAction(user.getId(), UserActionConstants.CUSTOM_QTY, String.valueOf(prodId));
                    apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TOAST_INPUT_QTY, false);
                    apiClient.sendMessage(chatId, MessageConstants.TG_ASK_CUSTOM_QTY, null);
                } else {
                    int qty = Integer.parseInt(parts[2]);
                    apiClient.answerCallbackQuery(cb.id(), null, false);
                    sendPaymentMethodChooser(chatId, messageId, user, prodId, qty);
                }
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_PAY)) {
                String[] parts = data.split(TelegramCallbackConstants.DELIMITER);
                Long prodId = Long.parseLong(parts[1]);
                int qty = Integer.parseInt(parts[2]);
                PaymentMethod method = PaymentMethod.valueOf(parts[3]);
                apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TOAST_CREATING_ORDER, false);
                StoreOrder order = orderService.createProductOrder(user.getId(), prodId, qty, method);
                sendOrderDetail(chatId, messageId, order);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_TOPUP_AMOUNT)) {
                String val = data.substring(TelegramCallbackConstants.PREFIX_TOPUP_AMOUNT.length());
                if (TelegramCallbackConstants.OPTION_CUSTOM.equals(val)) {
                    tgUserService.setPendingAction(user.getId(), UserActionConstants.CUSTOM_RECHARGE, SettingKeyConstants.EMPTY);
                    apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TOAST_INPUT_RECHARGE, false);
                    apiClient.sendMessage(chatId, MessageConstants.TG_ASK_CUSTOM_RECHARGE, null);
                } else {
                    apiClient.answerCallbackQuery(cb.id(), null, false);
                    sendRechargeMethodChooser(chatId, messageId, new BigDecimal(val));
                }
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_TOPUP_PAY)) {
                String[] parts = data.split(TelegramCallbackConstants.DELIMITER);
                BigDecimal amount = new BigDecimal(parts[1]);
                PaymentMethod method = PaymentMethod.valueOf(parts[2]);
                apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TOAST_CREATING_RECHARGE, false);
                StoreOrder order = orderService.createRechargeOrder(user.getId(), amount, method);
                sendOrderDetail(chatId, messageId, order);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_ORDER)) {
                String orderNo = data.substring(TelegramCallbackConstants.PREFIX_ORDER.length());
                StoreOrder order = orderService.getByOrderNo(orderNo);
                if (!order.getTgUserId().equals(user.getId())) {
                    apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TOAST_NO_VIEW_ORDER, true);
                    return;
                }
                apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TOAST_REFRESHED, false);
                sendOrderDetail(chatId, messageId, order);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_PROOF)) {
                String orderNo = data.substring(TelegramCallbackConstants.PREFIX_PROOF.length());
                StoreOrder order = orderService.getByOrderNo(orderNo);
                if (!order.getTgUserId().equals(user.getId())) {
                    apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TOAST_NO_OP_ORDER, true);
                    return;
                }
                tgUserService.setPendingAction(user.getId(), UserActionConstants.SUBMIT_PROOF, orderNo);
                apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TOAST_SEND_PROOF, false);
                apiClient.sendMessage(chatId,
                        "请直接回复订单 <code>" + esc(orderNo) + "</code> 的付款凭证（如交易哈希 TxHash、转账单号或付款备注），发送 /cancel 可取消。",
                        null);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_CANCEL)) {
                String orderNo = data.substring(TelegramCallbackConstants.PREFIX_CANCEL.length());
                StoreOrder order = orderService.cancelOrderByUser(orderNo, user.getId());
                apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TOAST_ORDER_CANCELLED, false);
                sendOrderDetail(chatId, messageId, order);
            } else {
                apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TOAST_UNKNOWN_ACTION, false);
            }
        } catch (Exception e) {
            log.warn("处理回调 '{}' 失败，用户 {}: {}", data, user.getTelegramId(), e.getMessage());
            apiClient.answerCallbackQuery(cb.id(), e.getMessage(), true);
        }
    }

    private void sendMainMenu(Long chatId, Long editMessageId) {
        String storeName = settingService.get(SettingKeyConstants.STORE_NAME, SettingKeyConstants.DEFAULT_STORE_NAME);
        String welcome = settingService.get(SettingKeyConstants.BOT_WELCOME_MESSAGE, SettingKeyConstants.DEFAULT_WELCOME_MESSAGE);
        String text = "<b>🛒 " + esc(storeName) + "</b>\n\n" + esc(welcome);
        render(chatId, editMessageId, text, mainMenuKeyboard());
    }

    private void sendCategories(Long chatId, Long editMessageId) {
        List<Category> categories = productService.listEnabledCategories();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        StringBuilder sb = new StringBuilder("<b>📂 请选择商品分类</b>\n\n");
        if (categories.isEmpty()) {
            sb.append("暂无上架分类，请稍后再来。");
        } else {
            sb.append("点击下方分类查看商品列表：");
            for (Category c : categories) {
                rows.add(List.of(InlineKeyboardButton.callback(
                        "📁 " + c.getName(), TelegramCallbackConstants.PREFIX_CATEGORY + c.getId())));
            }
        }
        rows.add(List.of(InlineKeyboardButton.callback(MessageConstants.BTN_BACK_HOME, TelegramCallbackConstants.MENU_HOME)));
        render(chatId, editMessageId, sb.toString(), new InlineKeyboardMarkup(rows));
    }

    private void sendProductsByCategory(Long chatId, Long editMessageId, Long categoryId) {
        Category category = productService.getCategory(categoryId);
        List<Product> products = productService.listEnabledProductsByCategory(categoryId);
        String currency = settingService.get(SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY);

        StringBuilder sb = new StringBuilder();
        sb.append("<b>📁 ").append(esc(category.getName())).append("</b>\n");
        if (category.getDescription() != null && !category.getDescription().isBlank()) {
            sb.append(esc(category.getDescription())).append("\n");
        }
        sb.append("\n");

        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        if (products.isEmpty()) {
            sb.append("该分类下暂无在售商品。");
        } else {
            sb.append("请选择要购买的商品：");
            for (Product p : products) {
                int stock = productService.getAvailableStock(p);
                String label = p.getName() + " | " + p.getPrice().toPlainString() + " " + currency
                        + " (库存:" + stock + ")";
                rows.add(List.of(InlineKeyboardButton.callback(label, TelegramCallbackConstants.PREFIX_PRODUCT + p.getId())));
            }
        }
        rows.add(List.of(
                InlineKeyboardButton.callback(MessageConstants.BTN_BACK_CATEGORIES, TelegramCallbackConstants.MENU_CATEGORIES),
                InlineKeyboardButton.callback(MessageConstants.BTN_HOME_SHORT, TelegramCallbackConstants.MENU_HOME)
        ));
        render(chatId, editMessageId, sb.toString(), new InlineKeyboardMarkup(rows));
    }

    private void sendProductDetail(Long chatId, Long editMessageId, Long productId) {
        Product product = productService.getProduct(productId);
        int stock = productService.getAvailableStock(product);
        String currency = settingService.get(SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY);

        StringBuilder sb = new StringBuilder();
        sb.append("<b>📦 ").append(esc(product.getName())).append("</b>\n\n");
        if (product.getDescription() != null && !product.getDescription().isBlank()) {
            sb.append(esc(product.getDescription())).append("\n\n");
        }
        sb.append("💰 单价：<b>").append(product.getPrice().toPlainString()).append(" ").append(esc(currency)).append("</b>\n");
        sb.append("🚚 发货方式：").append(esc(product.getDeliveryType().getLabel())).append("\n");
        sb.append("📊 当前库存：<b>").append(stock).append("</b>\n");
        sb.append("🔢 限购范围：").append(product.getMinQuantity()).append(" ~ ").append(product.getMaxQuantity()).append("\n");

        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        if (stock <= 0 || !Boolean.TRUE.equals(product.getEnabled())) {
            sb.append("\n⚠️ <i>当前商品缺货或已下架</i>");
        } else {
            sb.append("\n请选择购买数量：");
            List<InlineKeyboardButton> qtyRow = new ArrayList<>();
            for (int q : TelegramCallbackConstants.PRESET_BUY_QUANTITIES) {
                if (q >= product.getMinQuantity() && q <= product.getMaxQuantity() && q <= stock) {
                    qtyRow.add(InlineKeyboardButton.callback(
                            "买 " + q + " 件",
                            TelegramCallbackConstants.PREFIX_BUY_QTY + product.getId() + TelegramCallbackConstants.DELIMITER + q));
                }
            }
            if (!qtyRow.isEmpty()) {
                rows.add(qtyRow);
            }
            rows.add(List.of(InlineKeyboardButton.callback(
                    MessageConstants.BTN_CUSTOM_QTY,
                    TelegramCallbackConstants.PREFIX_BUY_QTY + product.getId()
                            + TelegramCallbackConstants.DELIMITER + TelegramCallbackConstants.OPTION_CUSTOM)));
        }

        rows.add(List.of(
                InlineKeyboardButton.callback(MessageConstants.BTN_BACK_PRODUCTS,
                        TelegramCallbackConstants.PREFIX_CATEGORY + product.getCategoryId()),
                InlineKeyboardButton.callback(MessageConstants.BTN_HOME_SHORT, TelegramCallbackConstants.MENU_HOME)
        ));
        render(chatId, editMessageId, sb.toString(), new InlineKeyboardMarkup(rows));
    }

    private void sendPaymentMethodChooser(Long chatId, Long editMessageId, TgUser user, Long productId, int quantity) {
        Product product = productService.getProduct(productId);
        int stock = productService.getAvailableStock(product);
        if (quantity < product.getMinQuantity() || quantity > product.getMaxQuantity()) {
            throw new IllegalArgumentException(String.format(
                    MessageConstants.ERR_QTY_RANGE_FMT, product.getMinQuantity(), product.getMaxQuantity()));
        }
        if (stock < quantity) {
            throw new IllegalStateException(MessageConstants.ERR_STOCK_INSUFFICIENT_PREFIX + stock);
        }

        String currency = settingService.get(SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY);
        BigDecimal total = product.getPrice().multiply(BigDecimal.valueOf(quantity));
        List<PaymentMethod> methods = settingService.getEnabledPaymentMethods(false);

        StringBuilder sb = new StringBuilder();
        sb.append("<b>🧾 确认订单并选择支付方式</b>\n\n");
        sb.append("商品：").append(esc(product.getName())).append("\n");
        sb.append("数量：").append(quantity).append("\n");
        sb.append("应付总额：<b>").append(total.toPlainString()).append(" ").append(esc(currency)).append("</b>\n");
        sb.append("我的余额：").append(user.getBalance().toPlainString()).append(" ").append(esc(currency)).append("\n");

        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        if (methods.isEmpty()) {
            sb.append("\n⚠️ 商城暂未开启任何支付方式，请联系管理员。");
        } else {
            for (PaymentMethod method : methods) {
                String label = "💳 " + settingService.getPaymentDisplayName(method);
                rows.add(List.of(InlineKeyboardButton.callback(
                        label,
                        TelegramCallbackConstants.PREFIX_PAY + product.getId()
                                + TelegramCallbackConstants.DELIMITER + quantity
                                + TelegramCallbackConstants.DELIMITER + method.name())));
            }
        }
        rows.add(List.of(
                InlineKeyboardButton.callback(MessageConstants.BTN_BACK_PRODUCT,
                        TelegramCallbackConstants.PREFIX_PRODUCT + product.getId()),
                InlineKeyboardButton.callback(MessageConstants.BTN_HOME_SHORT, TelegramCallbackConstants.MENU_HOME)
        ));
        render(chatId, editMessageId, sb.toString(), new InlineKeyboardMarkup(rows));
    }

    private void sendOrderDetail(Long chatId, Long editMessageId, StoreOrder order) {
        String currency = settingService.get(SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY);
        StringBuilder sb = new StringBuilder();
        sb.append("<b>📄 订单详情</b>\n\n");
        sb.append("订单号：<code>").append(esc(order.getOrderNo())).append("</code>\n");
        sb.append("内容：").append(esc(order.getProductName())).append(" × ").append(order.getQuantity()).append("\n");
        sb.append("订单金额：").append(order.getTotalAmount().toPlainString()).append(" ").append(esc(currency)).append("\n");
        sb.append("支付方式：").append(esc(settingService.getPaymentDisplayName(order.getPaymentMethod()))).append("\n");
        sb.append("订单状态：<b>").append(esc(order.getStatus().getLabel())).append("</b>\n");
        if (order.getCreatedAt() != null) {
            sb.append("创建时间：").append(order.getCreatedAt().format(TIME_FMT)).append("\n");
        }

        if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
            if (order.getExpiresAt() != null) {
                sb.append("支付截止：").append(order.getExpiresAt().format(TIME_FMT)).append("\n");
            }
            sb.append("\n");
            switch (order.getPaymentMethod()) {
                case USDT -> {
                    String network = settingService.get(SettingKeyConstants.PAY_USDT_NETWORK, SettingKeyConstants.DEFAULT_USDT_NETWORK);
                    String address = settingService.getRaw(SettingKeyConstants.PAY_USDT_ADDRESS);
                    String note = settingService.getRaw(SettingKeyConstants.PAY_USDT_NOTE);
                    sb.append("<b>💎 USDT 收款信息</b>\n");
                    sb.append("网络：<b>").append(esc(network)).append("</b>\n");
                    sb.append("应付金额：<code>").append(order.getPayAmount().toPlainString()).append("</code> USDT\n");
                    sb.append("收款地址：<code>")
                            .append(esc(address.isBlank() ? MessageConstants.TG_USDT_ADDRESS_UNSET : address))
                            .append("</code>\n");
                    if (!note.isBlank()) {
                        sb.append("\n").append(esc(note));
                    }
                }
                case THIRD_PARTY -> {
                    sb.append("<b>🌐 在线支付</b>\n");
                    if (order.getPaymentUrl() != null && !order.getPaymentUrl().isBlank()) {
                        sb.append("请点击下方「前往在线支付」按钮完成付款，支付成功后系统将自动发货。");
                    } else {
                        sb.append("第三方支付网关地址尚未配置，请联系管理员或改用其他支付方式。");
                    }
                }
                case MANUAL -> {
                    String instructions = settingService.get(
                            SettingKeyConstants.PAY_MANUAL_INSTRUCTIONS, SettingKeyConstants.DEFAULT_MANUAL_INSTRUCTIONS);
                    sb.append("<b>🏦 人工转账说明</b>\n");
                    sb.append(esc(instructions));
                }
                default -> {
                }
            }
        } else if (order.getStatus() == OrderStatus.PENDING_REVIEW) {
            sb.append("\n⏳ 已提交凭证：").append(esc(order.getPaymentProof())).append("\n管理员正在核对中，请耐心等待。");
        } else if (order.getStatus() == OrderStatus.PAID_WAITING_DELIVERY) {
            sb.append("\n✅ 已确认收款，当前为人工发货商品，管理员将尽快为您发货。");
        } else if (order.getStatus() == OrderStatus.COMPLETED
                && order.getDeliveryContent() != null && !order.getDeliveryContent().isBlank()) {
            sb.append("\n<b>🎁 发货内容：</b>\n<pre>").append(esc(order.getDeliveryContent())).append("</pre>");
        }

        render(chatId, editMessageId, sb.toString(), orderDetailKeyboard(order));
    }

    private void sendProfile(Long chatId, Long editMessageId, TgUser user) {
        String currency = settingService.get(SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY);
        StringBuilder sb = new StringBuilder();
        sb.append("<b>👤 个人中心</b>\n\n");
        sb.append("用户：").append(esc(user.getDisplayName())).append("\n");
        sb.append("Telegram ID：<code>").append(user.getTelegramId()).append("</code>\n");
        sb.append("当前余额：<b>").append(user.getBalance().toPlainString()).append(" ").append(esc(currency)).append("</b>\n");
        sb.append("账号状态：").append(esc(user.getStatus().getLabel()));

        List<List<InlineKeyboardButton>> rows = List.of(
                List.of(
                        InlineKeyboardButton.callback(MessageConstants.BTN_RECHARGE, TelegramCallbackConstants.MENU_RECHARGE),
                        InlineKeyboardButton.callback(MessageConstants.BTN_MY_ORDERS, TelegramCallbackConstants.MENU_ORDERS)
                ),
                List.of(InlineKeyboardButton.callback(MessageConstants.BTN_BACK_HOME, TelegramCallbackConstants.MENU_HOME))
        );
        render(chatId, editMessageId, sb.toString(), new InlineKeyboardMarkup(rows));
    }

    private void sendUserOrders(Long chatId, Long editMessageId, TgUser user) {
        List<StoreOrder> orders = orderService.listUserOrders(user.getId(), OrderConstants.USER_RECENT_ORDER_LIMIT);
        StringBuilder sb = new StringBuilder("<b>📦 最近订单</b>\n\n");
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        if (orders.isEmpty()) {
            sb.append("您还没有任何订单记录。");
        } else {
            sb.append("点击订单可查看详情、卡密或继续支付：");
            for (StoreOrder o : orders) {
                String label = o.getOrderNo() + " · " + o.getStatus().getLabel();
                rows.add(List.of(InlineKeyboardButton.callback(
                        label, TelegramCallbackConstants.PREFIX_ORDER + o.getOrderNo())));
            }
        }
        rows.add(List.of(InlineKeyboardButton.callback(MessageConstants.BTN_BACK_HOME, TelegramCallbackConstants.MENU_HOME)));
        render(chatId, editMessageId, sb.toString(), new InlineKeyboardMarkup(rows));
    }

    private void sendRechargeAmounts(Long chatId, Long editMessageId, TgUser user) {
        String currency = settingService.get(SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY);
        List<PaymentMethod> methods = settingService.getEnabledPaymentMethods(true);
        StringBuilder sb = new StringBuilder();
        sb.append("<b>💰 账户余额充值</b>\n\n");
        sb.append("当前余额：<b>").append(user.getBalance().toPlainString()).append(" ").append(esc(currency)).append("</b>\n\n");

        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        if (methods.isEmpty()) {
            sb.append("⚠️ 当前暂无可用的充值支付方式，请联系管理员。");
        } else {
            sb.append("请选择充值金额（").append(esc(currency)).append("）：");
            List<InlineKeyboardButton> row1 = new ArrayList<>();
            for (String amt : TelegramCallbackConstants.PRESET_RECHARGE_AMOUNTS_ROW1) {
                row1.add(InlineKeyboardButton.callback(
                        amt + " " + currency, TelegramCallbackConstants.PREFIX_TOPUP_AMOUNT + amt));
            }
            rows.add(row1);

            List<InlineKeyboardButton> row2 = new ArrayList<>();
            for (String amt : TelegramCallbackConstants.PRESET_RECHARGE_AMOUNTS_ROW2) {
                row2.add(InlineKeyboardButton.callback(
                        amt + " " + currency, TelegramCallbackConstants.PREFIX_TOPUP_AMOUNT + amt));
            }
            row2.add(InlineKeyboardButton.callback(
                    MessageConstants.BTN_CUSTOM_AMOUNT,
                    TelegramCallbackConstants.PREFIX_TOPUP_AMOUNT + TelegramCallbackConstants.OPTION_CUSTOM));
            rows.add(row2);
        }
        rows.add(List.of(InlineKeyboardButton.callback(MessageConstants.BTN_BACK_HOME, TelegramCallbackConstants.MENU_HOME)));
        render(chatId, editMessageId, sb.toString(), new InlineKeyboardMarkup(rows));
    }

    private void sendRechargeMethodChooser(Long chatId, Long editMessageId, BigDecimal amount) {
        String currency = settingService.get(SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY);
        List<PaymentMethod> methods = settingService.getEnabledPaymentMethods(true);
        StringBuilder sb = new StringBuilder();
        sb.append("<b>💰 选择充值支付方式</b>\n\n");
        sb.append("充值金额：<b>").append(amount.toPlainString()).append(" ").append(esc(currency)).append("</b>\n");

        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        for (PaymentMethod method : methods) {
            rows.add(List.of(InlineKeyboardButton.callback(
                    "💳 " + settingService.getPaymentDisplayName(method),
                    TelegramCallbackConstants.PREFIX_TOPUP_PAY + amount.toPlainString()
                            + TelegramCallbackConstants.DELIMITER + method.name())));
        }
        rows.add(List.of(
                InlineKeyboardButton.callback(MessageConstants.BTN_BACK_RECHARGE, TelegramCallbackConstants.MENU_RECHARGE),
                InlineKeyboardButton.callback(MessageConstants.BTN_HOME_SHORT, TelegramCallbackConstants.MENU_HOME)
        ));
        render(chatId, editMessageId, sb.toString(), new InlineKeyboardMarkup(rows));
    }

    private void sendHelp(Long chatId, Long editMessageId) {
        String help = settingService.get(SettingKeyConstants.BOT_HELP_MESSAGE, SettingKeyConstants.DEFAULT_HELP_MESSAGE);
        String support = settingService.get(SettingKeyConstants.BOT_SUPPORT_CONTACT, SettingKeyConstants.EMPTY);
        StringBuilder sb = new StringBuilder("<b>💬 帮助与客服</b>\n\n").append(esc(help));
        if (!support.isBlank()) {
            sb.append("\n\n<b>联系客服：</b>\n").append(esc(support));
        }
        List<List<InlineKeyboardButton>> rows = List.of(
                List.of(InlineKeyboardButton.callback(MessageConstants.BTN_BACK_HOME, TelegramCallbackConstants.MENU_HOME))
        );
        render(chatId, editMessageId, sb.toString(), new InlineKeyboardMarkup(rows));
    }

    private InlineKeyboardMarkup mainMenuKeyboard() {
        return new InlineKeyboardMarkup(List.of(
                List.of(InlineKeyboardButton.callback(MessageConstants.BTN_BROWSE_PRODUCTS, TelegramCallbackConstants.MENU_CATEGORIES)),
                List.of(
                        InlineKeyboardButton.callback(MessageConstants.BTN_PROFILE, TelegramCallbackConstants.MENU_PROFILE),
                        InlineKeyboardButton.callback(MessageConstants.BTN_MY_ORDERS, TelegramCallbackConstants.MENU_ORDERS)
                ),
                List.of(
                        InlineKeyboardButton.callback(MessageConstants.BTN_RECHARGE, TelegramCallbackConstants.MENU_RECHARGE),
                        InlineKeyboardButton.callback(MessageConstants.BTN_HELP, TelegramCallbackConstants.MENU_HELP)
                )
        ));
    }

    private InlineKeyboardMarkup orderDetailKeyboard(StoreOrder order) {
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
            if (order.getPaymentMethod() == PaymentMethod.THIRD_PARTY
                    && order.getPaymentUrl() != null && !order.getPaymentUrl().isBlank()) {
                rows.add(List.of(InlineKeyboardButton.link(MessageConstants.BTN_GO_ONLINE_PAY, order.getPaymentUrl())));
            }
            if (order.getPaymentMethod() == PaymentMethod.USDT || order.getPaymentMethod() == PaymentMethod.MANUAL) {
                rows.add(List.of(InlineKeyboardButton.callback(
                        MessageConstants.BTN_SUBMIT_PROOF,
                        TelegramCallbackConstants.PREFIX_PROOF + order.getOrderNo())));
            }
            rows.add(List.of(
                    InlineKeyboardButton.callback(
                            MessageConstants.BTN_REFRESH_STATUS,
                            TelegramCallbackConstants.PREFIX_ORDER + order.getOrderNo()),
                    InlineKeyboardButton.callback(
                            MessageConstants.BTN_CANCEL_ORDER,
                            TelegramCallbackConstants.PREFIX_CANCEL + order.getOrderNo())
            ));
        } else if (order.getStatus() == OrderStatus.PENDING_REVIEW || order.getStatus() == OrderStatus.PAID_WAITING_DELIVERY) {
            rows.add(List.of(InlineKeyboardButton.callback(
                    MessageConstants.BTN_REFRESH_ORDER,
                    TelegramCallbackConstants.PREFIX_ORDER + order.getOrderNo())));
        }
        rows.add(List.of(
                InlineKeyboardButton.callback(MessageConstants.BTN_MY_ORDERS, TelegramCallbackConstants.MENU_ORDERS),
                InlineKeyboardButton.callback(MessageConstants.BTN_HOME_SHORT, TelegramCallbackConstants.MENU_HOME)
        ));
        return new InlineKeyboardMarkup(rows);
    }

    private void render(Long chatId, Long editMessageId, String htmlText, InlineKeyboardMarkup keyboard) {
        if (editMessageId != null) {
            apiClient.editMessageText(chatId, editMessageId, htmlText, keyboard);
        } else {
            apiClient.sendMessage(chatId, htmlText, keyboard);
        }
    }

    private TgUser syncUser(TgApiUser from) {
        return tgUserService.upsertFromTelegram(from.id(), from.username(), from.firstName(), from.lastName());
    }

    private String extractProofText(Message message) {
        if (message.text() != null && !message.text().isBlank()) {
            return message.text().trim();
        }
        if (message.caption() != null && !message.caption().isBlank()) {
            return MessageConstants.PROOF_IMAGE_CAPTION_PREFIX + message.caption().trim();
        }
        if (message.photo() != null && !message.photo().isEmpty()) {
            return MessageConstants.PROOF_IMAGE_FILE_PREFIX
                    + message.photo().get(message.photo().size() - 1).fileId()
                    + MessageConstants.PROOF_IMAGE_FILE_SUFFIX;
        }
        return SettingKeyConstants.EMPTY;
    }

    private String esc(String text) {
        return TelegramTextUtil.escapeHtml(text);
    }
}
