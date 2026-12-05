package com.tgstore.telegram;

import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.constant.TelegramCallbackConstants;
import com.tgstore.constant.TelegramCommandConstants;
import com.tgstore.constant.UserActionConstants;
import com.tgstore.model.entity.Announcement;
import com.tgstore.model.entity.Category;
import com.tgstore.model.entity.Product;
import com.tgstore.model.entity.ProductDetail;
import com.tgstore.model.entity.ResellerApiKey;
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.entity.SupportTicket;
import com.tgstore.model.entity.TgUser;
import com.tgstore.model.enums.DeliveryType;
import com.tgstore.model.enums.MembershipLevel;
import com.tgstore.model.enums.OrderStatus;
import com.tgstore.model.enums.PaymentMethod;
import com.tgstore.model.enums.StubScenario;
import com.tgstore.model.enums.SupportChannel;
import com.tgstore.model.enums.TicketStatus;
import com.tgstore.model.enums.UsdtNetwork;
import com.tgstore.model.enums.UserStatus;
import com.tgstore.service.AnnouncementService;
import com.tgstore.service.FavoriteService;
import com.tgstore.service.LanguageService;
import com.tgstore.service.MembershipService;
import com.tgstore.service.OrderService;
import com.tgstore.service.PaymentGatewayService;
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
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Telegram 商城机器人交互核心调度服务。
 * <p>对齐 Jk Digital 的交互形态：纯内联按钮导航，九按钮主菜单 + 个人卡片
 * （会员等级、余额、累计消费、距升级还差、四类订单数、邀请链接）；
 * 指令集为 Jk 实测有效的 /start /shop /orders /wallet /account /language
 * /help /paysupport（/profile、/recharge 保留为别名兼容）。
 * 未知指令与无待处理输入的普通文本按 Jk 行为静默忽略，不回复。</p>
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
    private final PaymentGatewayService paymentGatewayService;
    private final PaymentStubService paymentStubService;
    private final MembershipService membershipService;
    private final LanguageService languageService;
    private final ReferralService referralService;
    private final FavoriteService favoriteService;
    private final TicketService ticketService;
    private final ResellerApiService resellerApiService;
    private final AnnouncementService announcementService;
    private final WebAccountService webAccountService;
    private final SupportContactService supportContactService;

    public TelegramBotUpdateService(TelegramApiClient apiClient,
                                    TgUserService tgUserService,
                                    ProductService productService,
                                    OrderService orderService,
                                    SystemSettingService settingService,
                                    PaymentGatewayService paymentGatewayService,
                                    PaymentStubService paymentStubService,
                                    MembershipService membershipService,
                                    LanguageService languageService,
                                    ReferralService referralService,
                                    FavoriteService favoriteService,
                                    TicketService ticketService,
                                    ResellerApiService resellerApiService,
                                    AnnouncementService announcementService,
                                    WebAccountService webAccountService,
                                    SupportContactService supportContactService) {
        this.apiClient = apiClient;
        this.tgUserService = tgUserService;
        this.productService = productService;
        this.orderService = orderService;
        this.settingService = settingService;
        this.paymentGatewayService = paymentGatewayService;
        this.paymentStubService = paymentStubService;
        this.membershipService = membershipService;
        this.languageService = languageService;
        this.referralService = referralService;
        this.favoriteService = favoriteService;
        this.ticketService = ticketService;
        this.resellerApiService = resellerApiService;
        this.announcementService = announcementService;
        this.webAccountService = webAccountService;
        this.supportContactService = supportContactService;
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
            String cmd = text.split(TelegramCommandConstants.WHITESPACE_SPLIT_REGEX)[0].toLowerCase();
            int atIdx = cmd.indexOf(TelegramCommandConstants.BOT_MENTION_SEPARATOR);
            if (atIdx > 0) {
                cmd = cmd.substring(0, atIdx);
            }
            boolean hadPending = user.getPendingAction() != null && !user.getPendingAction().isBlank();
            tgUserService.clearPendingAction(user.getId());
            switch (cmd) {
                case TelegramCommandConstants.CMD_START -> {
                    if (handleWebBindStartParam(chatId, text, user)) {
                        sendMainMenu(chatId, null, tgUserService.getById(user.getId()));
                    } else {
                        handleInviteParam(text, user);
                        sendWelcome(chatId, user);
                        sendMainMenu(chatId, null, user);
                    }
                }
                case TelegramCommandConstants.CMD_BIND -> handleBindCommand(chatId, text, user);
                case TelegramCommandConstants.CMD_MENU -> sendMainMenu(chatId, null, user);
                case TelegramCommandConstants.CMD_SHOP -> sendCategories(chatId, null, user);
                case TelegramCommandConstants.CMD_ORDERS -> sendUserOrders(chatId, null, user);
                case TelegramCommandConstants.CMD_WALLET -> sendWallet(chatId, null, user);
                case TelegramCommandConstants.CMD_PROFILE, TelegramCommandConstants.CMD_ACCOUNT ->
                        sendProfile(chatId, null, user);
                case TelegramCommandConstants.CMD_RECHARGE -> sendRechargeAmounts(chatId, null, user);
                case TelegramCommandConstants.CMD_LANGUAGE -> sendLanguageChooser(chatId, null, user);
                case TelegramCommandConstants.CMD_HELP -> startTicketFlow(chatId, user);
                case TelegramCommandConstants.CMD_PAYSUPPORT -> sendPaySupport(chatId, user);
                case TelegramCommandConstants.CMD_CANCEL -> {
                    // 仅在确实有进行中的流程时回复；无流程时按 Jk 行为静默忽略
                    if (hadPending) {
                        apiClient.sendMessage(chatId, MessageConstants.TG_CANCELLED_INPUT, mainMenuKeyboard(user));
                    }
                }
                // 未知指令按 Jk 行为静默忽略，不回复
                default -> log.debug("忽略未知指令 '{}'，用户 {}", cmd, user.getTelegramId());
            }
            return;
        }

        if (user.getPendingAction() != null && !user.getPendingAction().isBlank()) {
            handlePendingInput(chatId, user, message);
            return;
        }

        // 无待处理输入的普通文本按 Jk 行为静默忽略，不回复
        log.debug("忽略无待处理输入的普通文本，用户 {}", user.getTelegramId());
    }

    /**
     * 解析 /start 的邀请参数（start=ref_&lt;邀请人 Telegram ID&gt;）并登记邀请关系。
     *
     * @param text /start 命令全文
     * @param user 当前进店用户
     */
    private void handleInviteParam(String text, TgUser user) {
        String[] parts = text.split(TelegramCommandConstants.WHITESPACE_SPLIT_REGEX);
        if (parts.length < 2 || !parts[1].startsWith("ref_")) {
            return;
        }
        try {
            Long referrerTelegramId = Long.parseLong(parts[1].substring("ref_".length()));
            tgUserService.getByTelegramId(referrerTelegramId).ifPresent(referrer ->
                    referralService.recordReferral(user.getId(), referrer.getId()));
        } catch (NumberFormatException e) {
            log.debug("忽略格式错误的邀请参数 '{}'", parts[1]);
        }
    }

    private boolean handleWebBindStartParam(Long chatId, String text, TgUser user) {
        String[] parts = text.split(TelegramCommandConstants.WHITESPACE_SPLIT_REGEX);
        if (parts.length < 2 || !parts[1].startsWith(TelegramCommandConstants.START_PARAM_BIND_PREFIX)) {
            return false;
        }
        String bindCode = parts[1].substring(TelegramCommandConstants.START_PARAM_BIND_PREFIX.length());
        String reply = webAccountService.bindFromTelegram(user, bindCode);
        apiClient.sendMessage(chatId, reply, null);
        return true;
    }

    private void handleBindCommand(Long chatId, String text, TgUser user) {
        String[] parts = text.split(TelegramCommandConstants.WHITESPACE_SPLIT_REGEX);
        String bindCode = parts.length >= 2 ? parts[1] : SettingKeyConstants.EMPTY;
        String reply = webAccountService.bindFromTelegram(user, bindCode);
        apiClient.sendMessage(chatId, reply, mainMenuKeyboard(tgUserService.getById(user.getId())));
    }

    private void handlePendingInput(Long chatId, TgUser user, Message message) {
        String action = user.getPendingAction();
        String payload = user.getPendingPayload();
        String text = message.text() == null ? SettingKeyConstants.EMPTY : message.text().trim();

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
                    apiClient.sendMessage(chatId, "❌ 提交失败：" + esc(e.getMessage()), mainMenuKeyboard(user));
                    tgUserService.clearPendingAction(user.getId());
                }
            }
            case UserActionConstants.CUSTOM_QTY -> {
                try {
                    int qty = Integer.parseInt(text);
                    Long productId = Long.parseLong(payload);
                    tgUserService.clearPendingAction(user.getId());
                    sendPaymentMethodChooser(chatId, null, user, productId, qty);
                } catch (NumberFormatException e) {
                    apiClient.sendMessage(chatId, MessageConstants.TG_INVALID_QTY_RETRY, null);
                } catch (Exception e) {
                    tgUserService.clearPendingAction(user.getId());
                    apiClient.sendMessage(chatId, "❌ " + esc(e.getMessage()), mainMenuKeyboard(user));
                }
            }
            case UserActionConstants.CUSTOM_RECHARGE -> {
                try {
                    BigDecimal amount = new BigDecimal(text);
                    BigDecimal minAmount = settingService.getBigDecimal(SettingKeyConstants.RECHARGE_MIN_AMOUNT,
                            OrderConstants.DEFAULT_RECHARGE_MIN_AMOUNT);
                    BigDecimal maxAmount = settingService.getBigDecimal(SettingKeyConstants.RECHARGE_MAX_AMOUNT,
                            OrderConstants.DEFAULT_RECHARGE_MAX_AMOUNT);
                    if (amount.compareTo(minAmount) < 0 || amount.compareTo(maxAmount) > 0
                            || amount.scale() > OrderConstants.RECHARGE_AMOUNT_SCALE) {
                        apiClient.sendMessage(chatId, String.format(MessageConstants.TG_RECHARGE_RANGE_RETRY_FMT,
                                minAmount.toPlainString(), maxAmount.toPlainString()), null);
                        return;
                    }
                    tgUserService.clearPendingAction(user.getId());
                    sendRechargeMethodChooser(chatId, null, amount);
                } catch (NumberFormatException e) {
                    apiClient.sendMessage(chatId, MessageConstants.TG_INVALID_RECHARGE_RETRY, null);
                }
            }
            // 工单第一步：记录主题，进入第二步
            case UserActionConstants.TICKET_SUBJECT -> {
                if (text.isBlank()) {
                    apiClient.sendMessage(chatId, MessageConstants.TG_TICKET_SUBJECT_REQUIRED, null);
                    return;
                }
                tgUserService.setPendingAction(user.getId(), UserActionConstants.TICKET_DESCRIPTION, text);
                apiClient.sendMessage(chatId, MessageConstants.TG_TICKET_ASK_DESCRIPTION, null);
            }
            // 工单第二步：记录问题描述并创建工单
            case UserActionConstants.TICKET_DESCRIPTION -> {
                if (text.isBlank()) {
                    apiClient.sendMessage(chatId, MessageConstants.TG_TICKET_DESCRIPTION_REQUIRED, null);
                    return;
                }
                try {
                    SupportTicket ticket = ticketService.createTicket(user.getId(), payload, text);
                    tgUserService.clearPendingAction(user.getId());
                    String msg = String.format(MessageConstants.TG_TICKET_CREATED_FMT, esc(ticket.getTicketNo()));
                    apiClient.sendMessage(chatId, msg, ticketDetailKeyboard(ticket));
                } catch (Exception e) {
                    apiClient.sendMessage(chatId, "❌ 工单创建失败：" + esc(e.getMessage()), mainMenuKeyboard(user));
                    tgUserService.clearPendingAction(user.getId());
                }
            }
            // 工单追问：追加用户发言
            case UserActionConstants.TICKET_FOLLOWUP -> {
                if (text.isBlank()) {
                    apiClient.sendMessage(chatId, MessageConstants.TG_TICKET_ASK_FOLLOWUP, null);
                    return;
                }
                SupportTicket ticket = ticketService.getByTicketNo(payload);
                if (ticket == null || !ticket.getTgUserId().equals(user.getId())) {
                    tgUserService.clearPendingAction(user.getId());
                    apiClient.sendMessage(chatId, MessageConstants.TG_TICKET_NOT_FOUND, mainMenuKeyboard(user));
                    return;
                }
                if (ticketService.addUserFollowup(ticket, text)) {
                    tgUserService.clearPendingAction(user.getId());
                    apiClient.sendMessage(chatId, MessageConstants.TG_TICKET_FOLLOWUP_SENT, ticketDetailKeyboard(ticket));
                } else {
                    tgUserService.clearPendingAction(user.getId());
                    apiClient.sendMessage(chatId, MessageConstants.TG_TICKET_CLOSED_MSG, mainMenuKeyboard(user));
                }
            }
            // 新 API 密钥备注名：生成密钥并仅展示一次原文
            case UserActionConstants.API_KEY_NAME -> {
                try {
                    String rawKey = resellerApiService.createApiKey(user.getId(), text);
                    tgUserService.clearPendingAction(user.getId());
                    String msg = String.format(MessageConstants.TG_API_KEY_CREATED_FMT, esc(rawKey));
                    apiClient.sendMessage(chatId, msg, null);
                    sendApiPage(chatId, null, user);
                } catch (Exception e) {
                    apiClient.sendMessage(chatId, "❌ 密钥生成失败：" + esc(e.getMessage()), mainMenuKeyboard(user));
                    tgUserService.clearPendingAction(user.getId());
                }
            }
            default -> {
                tgUserService.clearPendingAction(user.getId());
                sendMainMenu(chatId, null, user);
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
                sendMainMenu(chatId, messageId, user);
            } else if (TelegramCallbackConstants.MENU_CATEGORIES.equals(data)) {
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendCategories(chatId, messageId, user);
            } else if (TelegramCallbackConstants.MENU_PROFILE.equals(data)) {
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendProfile(chatId, messageId, user);
            } else if (TelegramCallbackConstants.MENU_ORDERS.equals(data)) {
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendUserOrders(chatId, messageId, user);
            } else if (TelegramCallbackConstants.MENU_WALLET.equals(data)) {
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendWallet(chatId, messageId, user);
            } else if (TelegramCallbackConstants.MENU_RECHARGE.equals(data)) {
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendRechargeAmounts(chatId, messageId, user);
            } else if (TelegramCallbackConstants.MENU_HELP.equals(data)) {
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendHelp(chatId, messageId, user);
            } else if (TelegramCallbackConstants.MENU_SUPPORT_TG_QR.equals(data)) {
                sendTelegramSupportQrPhoto(cb, chatId);
            } else if (TelegramCallbackConstants.MENU_INVITE.equals(data)) {
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendInvite(chatId, messageId, user);
            } else if (TelegramCallbackConstants.MENU_FAVORITES.equals(data)) {
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendFavorites(chatId, messageId, user);
            } else if (TelegramCallbackConstants.MENU_NEWS.equals(data)) {
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendNews(chatId, messageId, user);
            } else if (TelegramCallbackConstants.MENU_API.equals(data)) {
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendApiPage(chatId, messageId, user);
            } else if (TelegramCallbackConstants.MENU_SETTINGS.equals(data)) {
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendSettings(chatId, messageId, user);
            } else if (TelegramCallbackConstants.MENU_LANGUAGE.equals(data)) {
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendLanguageChooser(chatId, messageId, user);
            } else if (TelegramCallbackConstants.MENU_TICKETS.equals(data)) {
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendTickets(chatId, messageId, user);
            } else if (TelegramCallbackConstants.MENU_TICKET_NEW.equals(data)) {
                apiClient.answerCallbackQuery(cb.id(), null, false);
                startTicketFlow(chatId, user);
            } else if (TelegramCallbackConstants.ACTION_TOGGLE_NOTIFICATIONS.equals(data)) {
                boolean enabled = languageService.toggleNotifications(user.getId());
                apiClient.answerCallbackQuery(cb.id(), enabled
                        ? MessageConstants.TG_NOTIFICATIONS_ON : MessageConstants.TG_NOTIFICATIONS_OFF, false);
                sendSettings(chatId, messageId, user);
            } else if (TelegramCallbackConstants.ACTION_API_KEY_CREATE.equals(data)) {
                tgUserService.setPendingAction(user.getId(), UserActionConstants.API_KEY_NAME, SettingKeyConstants.EMPTY);
                apiClient.answerCallbackQuery(cb.id(), null, false);
                apiClient.sendMessage(chatId, MessageConstants.TG_API_ASK_KEY_NAME, null);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_CATEGORY)) {
                Long catId = Long.parseLong(data.substring(TelegramCallbackConstants.PREFIX_CATEGORY.length()));
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendProductsByCategory(chatId, messageId, catId, user);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_PRODUCT)) {
                Long prodId = Long.parseLong(data.substring(TelegramCallbackConstants.PREFIX_PRODUCT.length()));
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendProductDetail(chatId, messageId, prodId, user);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_FAVORITE_PRODUCT)) {
                Long prodId = Long.parseLong(data.substring(TelegramCallbackConstants.PREFIX_FAVORITE_PRODUCT.length()));
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendProductDetail(chatId, messageId, prodId, user);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_FAVORITE)) {
                Long prodId = Long.parseLong(data.substring(TelegramCallbackConstants.PREFIX_FAVORITE.length()));
                boolean added = favoriteService.toggleFavorite(user.getId(), prodId);
                apiClient.answerCallbackQuery(cb.id(), added
                        ? MessageConstants.TG_TOAST_FAVORITE_ADDED : MessageConstants.TG_TOAST_FAVORITE_REMOVED, false);
                sendProductDetail(chatId, messageId, prodId, user);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_LANGUAGE)) {
                String code = data.substring(TelegramCallbackConstants.PREFIX_LANGUAGE.length());
                if (languageService.setLanguage(user.getId(), code)) {
                    apiClient.answerCallbackQuery(cb.id(), String.format(MessageConstants.TG_LANGUAGE_SET_FMT,
                            languageService.languageDisplayName(code)), false);
                } else {
                    apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TOAST_UNKNOWN_ACTION, true);
                }
                sendLanguageChooser(chatId, messageId, user);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_NEWS)) {
                Long announcementId = Long.parseLong(data.substring(TelegramCallbackConstants.PREFIX_NEWS.length()));
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendNewsDetail(chatId, messageId, announcementId, user);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_API_KEY_REVOKE)) {
                Long keyId = Long.parseLong(data.substring(TelegramCallbackConstants.PREFIX_API_KEY_REVOKE.length()));
                if (resellerApiService.revokeApiKey(user.getId(), keyId)) {
                    apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TOAST_API_KEY_REVOKED, false);
                } else {
                    apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TOAST_UNKNOWN_ACTION, true);
                }
                sendApiPage(chatId, messageId, user);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_TICKET_REPLY)) {
                String ticketNo = data.substring(TelegramCallbackConstants.PREFIX_TICKET_REPLY.length());
                SupportTicket ticket = ticketService.getByTicketNo(ticketNo);
                if (ticket == null || !ticket.getTgUserId().equals(user.getId())) {
                    apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TICKET_NOT_FOUND, true);
                    return;
                }
                tgUserService.setPendingAction(user.getId(), UserActionConstants.TICKET_FOLLOWUP, ticketNo);
                apiClient.answerCallbackQuery(cb.id(), null, false);
                apiClient.sendMessage(chatId, MessageConstants.TG_TICKET_ASK_FOLLOWUP, null);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_TICKET_CLOSE)) {
                String ticketNo = data.substring(TelegramCallbackConstants.PREFIX_TICKET_CLOSE.length());
                SupportTicket ticket = ticketService.getByTicketNo(ticketNo);
                if (ticket == null || !ticket.getTgUserId().equals(user.getId())) {
                    apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TICKET_NOT_FOUND, true);
                    return;
                }
                ticketService.closeTicket(ticket);
                apiClient.answerCallbackQuery(cb.id(), MessageConstants.FLASH_TICKET_CLOSED, false);
                sendTicketDetail(chatId, messageId, ticketNo, user);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_TICKET)) {
                String ticketNo = data.substring(TelegramCallbackConstants.PREFIX_TICKET.length());
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendTicketDetail(chatId, messageId, ticketNo, user);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_USDT_CHOOSE)) {
                String rest = data.substring(TelegramCallbackConstants.PREFIX_USDT_CHOOSE.length());
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendUsdtNetworkChooser(chatId, messageId, rest);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_USDT_NETWORK)) {
                String[] parts = data.split(TelegramCallbackConstants.DELIMITER);
                UsdtNetwork network = UsdtNetwork.fromCode(parts[1]);
                apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TOAST_CREATING_ORDER, false);
                if ("prod".equals(parts[2])) {
                    Long prodId = Long.parseLong(parts[3]);
                    int qty = Integer.parseInt(parts[4]);
                    StoreOrder order = orderService.createProductOrder(user.getId(), prodId, qty,
                            PaymentMethod.USDT, network);
                    sendOrderDetail(chatId, messageId, order);
                } else {
                    BigDecimal amount = new BigDecimal(parts[3]);
                    StoreOrder order = orderService.createRechargeOrder(user.getId(), amount,
                            PaymentMethod.USDT, network);
                    sendOrderDetail(chatId, messageId, order);
                }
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
                // USDT 需先选网络（BEP20 / TON / Polygon），其余方式直接下单
                if (method == PaymentMethod.USDT) {
                    apiClient.answerCallbackQuery(cb.id(), null, false);
                    sendUsdtNetworkChooser(chatId, messageId, "prod:" + prodId + ":" + qty);
                    return;
                }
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
                // USDT 需先选网络，其余方式直接下单
                if (method == PaymentMethod.USDT) {
                    apiClient.answerCallbackQuery(cb.id(), null, false);
                    sendUsdtNetworkChooser(chatId, messageId, "top:" + amount.toPlainString());
                    return;
                }
                apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TOAST_CREATING_RECHARGE, false);
                StoreOrder order = orderService.createRechargeOrder(user.getId(), amount, method);
                sendOrderDetail(chatId, messageId, order);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_TEST_PAY)) {
                String rest = data.substring(TelegramCallbackConstants.PREFIX_TEST_PAY.length());
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendTestChannelChooser(chatId, messageId, rest);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_TEST_CHANNEL)) {
                String[] parts = data.split(TelegramCallbackConstants.DELIMITER);
                PaymentMethod channel = PaymentMethod.valueOf(parts[1]);
                String rest = parts[2] + TelegramCallbackConstants.DELIMITER + parts[3]
                        + (parts.length > 4 ? TelegramCallbackConstants.DELIMITER + parts[4] : SettingKeyConstants.EMPTY);
                apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TOAST_CREATING_ORDER, false);
                StoreOrder order = createTestOrder(user, channel, rest);
                sendOrderDetail(chatId, messageId, order);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_TEST_SIMULATE)) {
                String orderNo = data.substring(TelegramCallbackConstants.PREFIX_TEST_SIMULATE.length());
                StoreOrder order = orderService.getByOrderNo(orderNo);
                if (!order.getTgUserId().equals(user.getId())) {
                    apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TOAST_NO_OP_ORDER, true);
                    return;
                }
                apiClient.answerCallbackQuery(cb.id(), null, false);
                sendTestScenarioChooser(chatId, messageId, order);
            } else if (data.startsWith(TelegramCallbackConstants.PREFIX_TEST_RUN)) {
                String[] parts = data.split(TelegramCallbackConstants.DELIMITER);
                PaymentMethod channel = PaymentMethod.valueOf(parts[1]);
                StubScenario scenario = StubScenario.fromCode(parts[2]);
                String orderNo = parts[3];
                StoreOrder order = orderService.getByOrderNo(orderNo);
                if (!order.getTgUserId().equals(user.getId())) {
                    apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_TOAST_NO_OP_ORDER, true);
                    return;
                }
                PaymentStubService.StubResult result = paymentStubService.simulate(orderNo, channel, scenario);
                apiClient.answerCallbackQuery(cb.id(),
                        MessageConstants.TG_TOAST_STUB_RESULT_PREFIX + result.message(), false);
                sendOrderDetail(chatId, messageId, orderService.getByOrderNo(orderNo));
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

    /**
     * 发送 /start 欢迎语（{name} 与 {support} 占位替换，机器人端仅暴露已启用的 Telegram 客服账号）。
     *
     * @param chatId 会话 ID
     * @param user   当前用户
     */
    private void sendWelcome(Long chatId, TgUser user) {
        String template = settingService.get(SettingKeyConstants.BOT_WELCOME_MESSAGE,
                SettingKeyConstants.DEFAULT_WELCOME_MESSAGE);
        // 严格遵守机器人侧渠道隔离规则：仅读取 Telegram 渠道联系方式，绝不透出 QQ 或微信
        SupportContactService.TelegramSupportView tgSupport = supportContactService.getTelegramBotSupport();
        String supportText = (tgSupport.active() && !tgSupport.account().isBlank())
                ? tgSupport.account()
                : MessageConstants.TG_SUPPORT_FALLBACK_WORD;
        String text = template.replace("{name}", user.getDisplayName() == null ? SettingKeyConstants.EMPTY : user.getDisplayName())
                .replace("{support}", supportText);
        apiClient.sendMessage(chatId, esc(text), null);
    }

    /**
     * 发送主菜单：个人卡片（会员等级、余额、累计消费、距升级还差、四类订单数、邀请链接）
     * + 九按钮导航（商店、我的订单、钱包、最新动态、邀请赚钱、收藏、帮助、API 权限、设置）。
     *
     * @param chatId        会话 ID
     * @param editMessageId 原地编辑的消息 ID（为空表示发送新消息）
     * @param user          当前用户
     */
    private void sendMainMenu(Long chatId, Long editMessageId, TgUser user) {
        MembershipService.MembershipInfo info = membershipService.membershipInfo(user.getId());
        String currency = currency();
        String text = String.format(MessageConstants.TG_PROFILE_CARD_FMT,
                user.getDisplayName(),
                info.level().getLabel(),
                user.getBalance().toPlainString(), currency,
                info.cumulativeSpend().toPlainString(), currency,
                amountToNextText(info, currency),
                info.totalOrders(), info.pendingPayment(), info.waitingDelivery(), info.completed(),
                inviteLink(user));
        render(chatId, editMessageId, text, mainMenuKeyboard(user));
    }

    private void sendWallet(Long chatId, Long editMessageId, TgUser user) {
        MembershipService.MembershipInfo info = membershipService.membershipInfo(user.getId());
        String currency = currency();
        String text = String.format(MessageConstants.TG_WALLET_FMT,
                user.getBalance().toPlainString(), currency,
                info.level().getLabel(),
                info.cumulativeSpend().toPlainString(), currency,
                amountToNextText(info, currency));
        List<List<InlineKeyboardButton>> rows = List.of(
                List.of(InlineKeyboardButton.callback(MessageConstants.BTN_RECHARGE, TelegramCallbackConstants.MENU_RECHARGE)),
                List.of(InlineKeyboardButton.callback(MessageConstants.BTN_BACK_HOME, TelegramCallbackConstants.MENU_HOME))
        );
        render(chatId, editMessageId, text, new InlineKeyboardMarkup(rows));
    }

    private void sendProfile(Long chatId, Long editMessageId, TgUser user) {
        MembershipService.MembershipInfo info = membershipService.membershipInfo(user.getId());
        String currency = currency();
        StringBuilder sb = new StringBuilder();
        sb.append("<b>👤 个人中心</b>\n\n");
        sb.append("用户：").append(esc(user.getDisplayName())).append("\n");
        sb.append("Telegram ID：<code>").append(user.getTelegramId()).append("</code>\n");
        sb.append("🏅 等级：").append(esc(info.level().getLabel())).append("\n");
        sb.append("当前余额：<b>").append(user.getBalance().toPlainString()).append(" ").append(esc(currency)).append("</b>\n");
        sb.append("🛒 累计消费：").append(info.cumulativeSpend().toPlainString()).append(" ").append(esc(currency)).append("\n");
        sb.append("📈 距升级还差：").append(esc(amountToNextText(info, currency))).append("\n");
        sb.append("📦 订单：全部 ").append(info.totalOrders())
                .append(" · 待付款 ").append(info.pendingPayment())
                .append(" · 待发货 ").append(info.waitingDelivery())
                .append(" · 已完成 ").append(info.completed()).append("\n");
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

    private void sendInvite(Long chatId, Long editMessageId, TgUser user) {
        ReferralService.InviteStats stats = referralService.inviteStats(user.getId());
        String currency = currency();
        String withdrawNote = settingService.get(SettingKeyConstants.INVITE_WITHDRAW_NOTE,
                SettingKeyConstants.DEFAULT_INVITE_WITHDRAW_NOTE);
        String text = String.format(MessageConstants.TG_INVITE_FMT,
                inviteLink(user),
                stats.inviteCount(),
                stats.estimatedCommission().setScale(2, RoundingMode.HALF_UP).toPlainString(), currency,
                withdrawNote);
        List<List<InlineKeyboardButton>> rows = List.of(
                List.of(InlineKeyboardButton.callback(MessageConstants.BTN_BACK_HOME, TelegramCallbackConstants.MENU_HOME))
        );
        render(chatId, editMessageId, text, new InlineKeyboardMarkup(rows));
    }

    private void sendFavorites(Long chatId, Long editMessageId, TgUser user) {
        List<Product> products = favoriteService.listFavoriteProducts(user.getId());
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        if (products.isEmpty()) {
            sb.append(MessageConstants.TG_FAVORITES_EMPTY);
        } else {
            sb.append(MessageConstants.TG_FAVORITES_TITLE).append("\n\n点击商品查看详情：");
            for (Product p : products) {
                rows.add(List.of(InlineKeyboardButton.callback(p.getEffectiveIcon() + " " + p.getName(),
                        TelegramCallbackConstants.PREFIX_FAVORITE_PRODUCT + p.getId())));
            }
        }
        rows.add(List.of(InlineKeyboardButton.callback(MessageConstants.BTN_BACK_HOME, TelegramCallbackConstants.MENU_HOME)));
        render(chatId, editMessageId, sb.toString(), new InlineKeyboardMarkup(rows));
    }

    private void sendNews(Long chatId, Long editMessageId, TgUser user) {
        List<Announcement> announcements = announcementService.listVisibleAnnouncements();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        if (announcements.isEmpty()) {
            sb.append(MessageConstants.TG_NEWS_EMPTY);
        } else {
            sb.append(MessageConstants.TG_NEWS_TITLE).append("\n\n点击查看详情：");
            for (Announcement a : announcements) {
                rows.add(List.of(InlineKeyboardButton.callback(
                        a.getType().getLabel() + " | " + a.getTitle(),
                        TelegramCallbackConstants.PREFIX_NEWS + a.getId())));
            }
        }
        rows.add(List.of(InlineKeyboardButton.callback(MessageConstants.BTN_BACK_HOME, TelegramCallbackConstants.MENU_HOME)));
        render(chatId, editMessageId, sb.toString(), new InlineKeyboardMarkup(rows));
    }

    private void sendNewsDetail(Long chatId, Long editMessageId, Long announcementId, TgUser user) {
        Announcement announcement = announcementService.getById(announcementId);
        if (announcement == null) {
            apiClient.sendMessage(chatId, MessageConstants.TG_NEWS_EMPTY, mainMenuKeyboard(user));
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("📰 <b>").append(esc(announcement.getTitle())).append("</b>\n");
        sb.append(esc(announcement.getType().getLabel())).append(" · ");
        if (announcement.getCreatedAt() != null) {
            sb.append(announcement.getCreatedAt().format(TIME_FMT));
        }
        String renderedContent = TelegramTextUtil.renderMarkdownToTelegramHtml(
                announcement.getContent(), OrderConstants.TG_ANNOUNCEMENT_MAX_LENGTH);
        sb.append("\n\n").append(renderedContent);
        List<List<InlineKeyboardButton>> rows = List.of(
                List.of(InlineKeyboardButton.callback(MessageConstants.BTN_NEWS, TelegramCallbackConstants.MENU_NEWS)),
                List.of(InlineKeyboardButton.callback(MessageConstants.BTN_BACK_HOME, TelegramCallbackConstants.MENU_HOME))
        );
        render(chatId, editMessageId, sb.toString(), new InlineKeyboardMarkup(rows));
    }

    private void sendApiPage(Long chatId, Long editMessageId, TgUser user) {
        List<ResellerApiKey> keys = resellerApiService.listApiKeys(user.getId());
        StringBuilder keysText = new StringBuilder();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        if (keys.isEmpty()) {
            keysText.append(MessageConstants.TG_API_NO_KEYS);
        } else {
            keysText.append("我的密钥：\n");
            for (ResellerApiKey key : keys) {
                keysText.append("• <code>").append(esc(key.getKeyPrefix())).append("…</code> ")
                        .append(key.getName() == null ? "" : esc(key.getName()) + " ")
                        .append(Boolean.TRUE.equals(key.getEnabled()) ? "（启用中）" : "（已停用）")
                        .append("\n");
                if (Boolean.TRUE.equals(key.getEnabled())) {
                    rows.add(List.of(InlineKeyboardButton.callback(
                            MessageConstants.BTN_API_KEY_REVOKE + " " + key.getKeyPrefix(),
                            TelegramCallbackConstants.PREFIX_API_KEY_REVOKE + key.getId())));
                }
            }
        }
        String text = String.format(MessageConstants.TG_API_PAGE_FMT,
                resellerApiService.docsUrl(), keysText.toString());
        rows.add(List.of(InlineKeyboardButton.callback(
                MessageConstants.BTN_API_KEY_CREATE, TelegramCallbackConstants.ACTION_API_KEY_CREATE)));
        rows.add(List.of(InlineKeyboardButton.callback(MessageConstants.BTN_BACK_HOME, TelegramCallbackConstants.MENU_HOME)));
        render(chatId, editMessageId, text, new InlineKeyboardMarkup(rows));
    }

    private void sendSettings(Long chatId, Long editMessageId, TgUser user) {
        String lang = languageService.getLanguage(user.getId());
        boolean notifications = languageService.notificationsEnabled(user.getId());
        String text = String.format(MessageConstants.TG_SETTINGS_FMT,
                languageService.languageDisplayName(lang),
                notifications ? MessageConstants.TG_NOTIFICATIONS_ON : MessageConstants.TG_NOTIFICATIONS_OFF);
        List<List<InlineKeyboardButton>> rows = List.of(
                List.of(InlineKeyboardButton.callback(
                        MessageConstants.BTN_CHANGE_LANGUAGE, TelegramCallbackConstants.MENU_LANGUAGE)),
                List.of(InlineKeyboardButton.callback(
                        MessageConstants.BTN_TOGGLE_NOTIFICATIONS, TelegramCallbackConstants.ACTION_TOGGLE_NOTIFICATIONS)),
                List.of(InlineKeyboardButton.callback(MessageConstants.BTN_BACK_HOME, TelegramCallbackConstants.MENU_HOME))
        );
        render(chatId, editMessageId, text, new InlineKeyboardMarkup(rows));
    }

    private void sendLanguageChooser(Long chatId, Long editMessageId, TgUser user) {
        String current = languageService.getLanguage(user.getId());
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        for (int i = 0; i < LanguageService.SUPPORTED_LANGUAGES.size(); i++) {
            String code = LanguageService.SUPPORTED_LANGUAGES.get(i);
            String name = LanguageService.SUPPORTED_LANGUAGE_NAMES.get(i);
            String label = code.equals(current) ? "✅ " + name : name;
            rows.add(List.of(InlineKeyboardButton.callback(label, TelegramCallbackConstants.PREFIX_LANGUAGE + code)));
        }
        rows.add(List.of(InlineKeyboardButton.callback(MessageConstants.BTN_BACK_HOME, TelegramCallbackConstants.MENU_HOME)));
        render(chatId, editMessageId, MessageConstants.TG_LANGUAGE_TITLE, new InlineKeyboardMarkup(rows));
    }

    /**
     * 发送「帮助与客服」菜单：仅展示已启用的 Telegram 客服账号/直链与二维码按钮，绝不暴露 QQ 或微信。
     */
    private void sendHelp(Long chatId, Long editMessageId, TgUser user) {
        String help = settingService.get(SettingKeyConstants.BOT_HELP_MESSAGE, SettingKeyConstants.DEFAULT_HELP_MESSAGE);
        SupportContactService.TelegramSupportView tgSupport = supportContactService.getTelegramBotSupport();
        StringBuilder sb = new StringBuilder("<b>💬 帮助与客服</b>\n\n").append(esc(help));
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();

        if (tgSupport.active()) {
            sb.append(MessageConstants.TG_SUPPORT_SECTION_TITLE);
            if (!tgSupport.account().isBlank()) {
                sb.append(String.format(MessageConstants.TG_SUPPORT_ACCOUNT_LINE_FMT, esc(tgSupport.account())));
            }
            if (tgSupport.hasQrCode()) {
                sb.append(MessageConstants.TG_SUPPORT_QR_READY_LINE);
            }
            if (!tgSupport.actionUrl().isBlank()) {
                rows.add(List.of(InlineKeyboardButton.link(
                        MessageConstants.BTN_TG_SUPPORT_DIRECT, tgSupport.actionUrl())));
            }
            if (tgSupport.hasQrCode()) {
                rows.add(List.of(InlineKeyboardButton.callback(
                        MessageConstants.BTN_TG_SUPPORT_QRCODE, TelegramCallbackConstants.MENU_SUPPORT_TG_QR)));
            }
        }

        rows.add(List.of(InlineKeyboardButton.callback(
                MessageConstants.BTN_TICKET_NEW, TelegramCallbackConstants.MENU_TICKET_NEW)));
        rows.add(List.of(InlineKeyboardButton.callback(
                MessageConstants.BTN_MY_TICKETS, TelegramCallbackConstants.MENU_TICKETS)));
        rows.add(List.of(InlineKeyboardButton.callback(
                MessageConstants.BTN_BACK_HOME, TelegramCallbackConstants.MENU_HOME)));
        render(chatId, editMessageId, sb.toString(), new InlineKeyboardMarkup(rows));
    }

    /**
     * 响应 /paysupport 指令：在固定支付支持提示后仅附加已启用的 Telegram 客服信息。
     */
    private void sendPaySupport(Long chatId, TgUser user) {
        SupportContactService.TelegramSupportView tgSupport = supportContactService.getTelegramBotSupport();
        StringBuilder sb = new StringBuilder(MessageConstants.TG_PAYSUPPORT_MESSAGE);
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        if (tgSupport.active()) {
            if (!tgSupport.account().isBlank()) {
                sb.append(String.format(MessageConstants.TG_PAYSUPPORT_TG_SUFFIX_FMT, esc(tgSupport.account())));
            } else if (tgSupport.hasQrCode()) {
                sb.append(MessageConstants.TG_PAYSUPPORT_TG_QR_HINT);
            }
            if (!tgSupport.actionUrl().isBlank()) {
                rows.add(List.of(InlineKeyboardButton.link(
                        MessageConstants.BTN_TG_SUPPORT_DIRECT, tgSupport.actionUrl())));
            }
            if (tgSupport.hasQrCode()) {
                rows.add(List.of(InlineKeyboardButton.callback(
                        MessageConstants.BTN_TG_SUPPORT_QRCODE, TelegramCallbackConstants.MENU_SUPPORT_TG_QR)));
            }
        }
        rows.addAll(mainMenuKeyboard(user).inlineKeyboard());
        apiClient.sendMessage(chatId, sb.toString(), new InlineKeyboardMarkup(rows));
    }

    /**
     * 响应「查看 Telegram 客服二维码」按钮回调，将后台上传的 Telegram 二维码图片直接发至当前会话。
     */
    private void sendTelegramSupportQrPhoto(CallbackQuery cb, Long chatId) {
        Optional<SupportContactService.QrCodeBinary> qrOpt =
                supportContactService.loadActiveQrCodeForPublic(SupportChannel.TELEGRAM.getCode());
        if (qrOpt.isEmpty()) {
            apiClient.answerCallbackQuery(cb.id(), MessageConstants.TG_SUPPORT_QR_NOT_CONFIGURED, true);
            return;
        }
        apiClient.answerCallbackQuery(cb.id(), null, false);
        SupportContactService.TelegramSupportView tgSupport = supportContactService.getTelegramBotSupport();
        StringBuilder caption = new StringBuilder(MessageConstants.TG_SUPPORT_QR_CAPTION_TITLE);
        if (!tgSupport.account().isBlank()) {
            caption.append(String.format(MessageConstants.TG_SUPPORT_ACCOUNT_LINE_FMT, esc(tgSupport.account())));
        }
        SupportContactService.QrCodeBinary qr = qrOpt.get();
        apiClient.sendPhoto(chatId, qr.bytes(), qr.filename(), qr.contentType(), caption.toString());
    }

    /** 进入工单提问第一步：询问“这是关于什么的？” */
    private void startTicketFlow(Long chatId, TgUser user) {
        tgUserService.setPendingAction(user.getId(), UserActionConstants.TICKET_SUBJECT, SettingKeyConstants.EMPTY);
        apiClient.sendMessage(chatId, MessageConstants.TG_TICKET_ASK_SUBJECT, null);
    }

    private void sendTickets(Long chatId, Long editMessageId, TgUser user) {
        List<SupportTicket> tickets = ticketService.listOpenTicketsByUser(user.getId());
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        StringBuilder sb = new StringBuilder("<b>🎫 我的工单</b>\n\n");
        if (tickets.isEmpty()) {
            sb.append("暂无未关闭的工单。");
        } else {
            sb.append("点击工单查看详情与客服回复：");
            for (SupportTicket t : tickets) {
                rows.add(List.of(InlineKeyboardButton.callback(
                        t.getTicketNo() + " · " + t.getSubject() + " · " + t.getStatus().getLabel(),
                        TelegramCallbackConstants.PREFIX_TICKET + t.getTicketNo())));
            }
        }
        rows.add(List.of(
                InlineKeyboardButton.callback(MessageConstants.BTN_TICKET_NEW, TelegramCallbackConstants.MENU_TICKET_NEW),
                InlineKeyboardButton.callback(MessageConstants.BTN_BACK_HOME, TelegramCallbackConstants.MENU_HOME)
        ));
        render(chatId, editMessageId, sb.toString(), new InlineKeyboardMarkup(rows));
    }

    private void sendTicketDetail(Long chatId, Long editMessageId, String ticketNo, TgUser user) {
        SupportTicket ticket = ticketService.getByTicketNo(ticketNo);
        if (ticket == null || !ticket.getTgUserId().equals(user.getId())) {
            apiClient.sendMessage(chatId, MessageConstants.TG_TICKET_NOT_FOUND, mainMenuKeyboard(user));
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append("<b>🎫 工单 ").append(esc(ticket.getTicketNo())).append("</b>\n");
        sb.append("主题：").append(esc(ticket.getSubject())).append("\n");
        sb.append("状态：<b>").append(esc(ticket.getStatus().getLabel())).append("</b>\n\n");
        for (var reply : ticketService.listReplies(ticket.getId())) {
            String author = MessageConstants.TICKET_AUTHOR_ADMIN.equals(reply.getAuthorType()) ? "客服" : "我";
            sb.append("<b>").append(author).append("：</b>").append(esc(reply.getContent())).append("\n");
        }
        render(chatId, editMessageId, sb.toString(), ticketDetailKeyboard(ticket));
    }

    private void sendCategories(Long chatId, Long editMessageId, TgUser user) {
        List<Category> categories = productService.listEnabledCategories();
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        StringBuilder sb = new StringBuilder("<b>📂 请选择商品分类</b>\n\n");
        if (categories.isEmpty()) {
            sb.append("暂无上架分类，请稍后再来。");
        } else {
            sb.append("点击下方分类查看商品列表：");
            // 按后台配置的列数（1~3 列）将分类按钮分组排布，奇数余项自动独占末行
            int columns = resolveCategoryColumns();
            for (int i = 0; i < categories.size(); i += columns) {
                int end = Math.min(i + columns, categories.size());
                List<InlineKeyboardButton> row = new ArrayList<>(end - i);
                for (int j = i; j < end; j++) {
                    Category c = categories.get(j);
                    row.add(InlineKeyboardButton.callback(
                            c.getEffectiveIcon() + " " + c.getName(),
                            TelegramCallbackConstants.PREFIX_CATEGORY + c.getId()));
                }
                rows.add(row);
            }
        }
        rows.add(List.of(InlineKeyboardButton.callback(MessageConstants.BTN_BACK_HOME, TelegramCallbackConstants.MENU_HOME)));
        render(chatId, editMessageId, sb.toString(), new InlineKeyboardMarkup(rows));
    }

    /**
     * 读取并安全收敛 Telegram 分类列表每行展示列数（限制在 1~3 列，避免异常配置破坏键盘渲染）。
     *
     * @return 生效的每行分类按钮数量
     */
    private int resolveCategoryColumns() {
        int configured = settingService.getInt(
                SettingKeyConstants.BOT_CATEGORY_COLUMNS,
                SettingKeyConstants.DEFAULT_CATEGORY_COLUMNS);
        return Math.max(SettingKeyConstants.MIN_CATEGORY_COLUMNS,
                Math.min(SettingKeyConstants.MAX_CATEGORY_COLUMNS, configured));
    }

    private void sendProductsByCategory(Long chatId, Long editMessageId, Long categoryId, TgUser user) {
        Category category = productService.getCategory(categoryId);
        List<Product> products = productService.listEnabledProductsByCategory(categoryId);
        String currency = currency();

        StringBuilder sb = new StringBuilder();
        sb.append("<b>").append(esc(category.getEffectiveIcon())).append(" ").append(esc(category.getName())).append("</b>\n");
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
                String label = p.getEffectiveIcon() + " " + p.getName() + " | " + p.getPrice().toPlainString() + " " + currency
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

    private void sendProductDetail(Long chatId, Long editMessageId, Long productId, TgUser user) {
        Product product = productService.getProduct(productId);
        int stock = productService.getAvailableStock(product);
        String currency = currency();
        ProductDetail detail = productService.getProductDetail(productId);

        StringBuilder sb = new StringBuilder();
        sb.append("<b>").append(esc(product.getEffectiveIcon())).append(" ").append(esc(product.getName())).append("</b>\n\n");
        if (product.getDescription() != null && !product.getDescription().isBlank()) {
            String renderedDesc = TelegramTextUtil.renderMarkdownToTelegramHtml(
                    product.getDescription(), OrderConstants.TG_PRODUCT_DESC_MAX_LENGTH);
            if (!renderedDesc.isEmpty()) {
                sb.append(renderedDesc).append("\n\n");
            }
        }
        if (detail != null) {
            if (detail.getForm() != null) {
                sb.append("📋 发货形态：").append(esc(detail.getForm().getLabel())).append("\n");
            }
            if (detail.getDuration() != null && !detail.getDuration().isBlank()) {
                sb.append("⏳ 时长：").append(esc(detail.getDuration())).append("\n");
            }
            if (detail.getWarranty() != null && !detail.getWarranty().isBlank()) {
                sb.append("🛡 保修：").append(esc(detail.getWarranty())).append("\n");
            }
        }
        sb.append("💰 单价：<b>").append(product.getPrice().toPlainString()).append(" ").append(esc(currency)).append("</b>\n");
        sb.append("🚚 发货方式：").append(esc(product.getDeliveryType().getLabel())).append("\n");
        sb.append("📊 当前库存：<b>").append(stock).append("</b>\n");
        // 库存营销文案：低库存提示仅剩件数，售罄明确标注
        if (stock <= 0) {
            sb.append(MessageConstants.TG_OUT_OF_STOCK).append("\n");
        } else if (stock <= OrderConstants.LOW_STOCK_THRESHOLD) {
            sb.append(String.format(MessageConstants.TG_ONLY_LEFT_FMT, stock)).append("\n");
        }
        sb.append("🔢 限购范围：").append(product.getMinQuantity()).append(" ~ ").append(product.getMaxQuantity()).append("\n");

        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        boolean isFavorite = favoriteService.isFavorite(user.getId(), productId);
        rows.add(List.of(InlineKeyboardButton.callback(
                isFavorite ? "⭐ 已收藏" : "⭐ 收藏",
                TelegramCallbackConstants.PREFIX_FAVORITE + productId)));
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

        String currency = currency();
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
                // USDT 需先选网络，再按精确金额下单
                String callback = method == PaymentMethod.USDT
                        ? TelegramCallbackConstants.PREFIX_USDT_CHOOSE + "prod:" + product.getId()
                        + TelegramCallbackConstants.DELIMITER + quantity
                        : TelegramCallbackConstants.PREFIX_PAY + product.getId()
                        + TelegramCallbackConstants.DELIMITER + quantity
                        + TelegramCallbackConstants.DELIMITER + method.name();
                rows.add(List.of(InlineKeyboardButton.callback(label, callback)));
            }
        }
        // 测试模式开启时才展示挡板支付入口；关闭时机器人内无任何测试支付痕迹
        if (paymentStubService.isTestModeEnabled()) {
            rows.add(List.of(InlineKeyboardButton.callback(MessageConstants.BTN_TEST_PAY,
                    TelegramCallbackConstants.PREFIX_TEST_PAY + "prod:" + product.getId()
                            + TelegramCallbackConstants.DELIMITER + quantity)));
        }
        rows.add(List.of(
                InlineKeyboardButton.callback(MessageConstants.BTN_BACK_PRODUCT,
                        TelegramCallbackConstants.PREFIX_PRODUCT + product.getId()),
                InlineKeyboardButton.callback(MessageConstants.BTN_HOME_SHORT, TelegramCallbackConstants.MENU_HOME)
        ));
        render(chatId, editMessageId, sb.toString(), new InlineKeyboardMarkup(rows));
    }

    /**
     * USDT 网络选择页（BEP20 / TON / Polygon 三网）。
     *
     * @param chatId        会话 ID
     * @param editMessageId 原地编辑的消息 ID
     * @param rest          业务上下文：prod:{productId}:{qty} 或 top:{amount}
     */
    private void sendUsdtNetworkChooser(Long chatId, Long editMessageId, String rest) {
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        for (UsdtNetwork network : UsdtNetwork.CHOOSABLE_NETWORKS) {
            rows.add(List.of(InlineKeyboardButton.callback(
                    "🪙 USDT (" + network.getCode() + " / " + network.getChain() + ")",
                    TelegramCallbackConstants.PREFIX_USDT_NETWORK + network.getCode()
                            + TelegramCallbackConstants.DELIMITER + rest)));
        }
        rows.add(List.of(InlineKeyboardButton.callback(MessageConstants.BTN_BACK_HOME, TelegramCallbackConstants.MENU_HOME)));
        render(chatId, editMessageId, MessageConstants.TG_USDT_NETWORK_TITLE, new InlineKeyboardMarkup(rows));
    }

    private void sendOrderDetail(Long chatId, Long editMessageId, StoreOrder order) {
        String currency = currency();
        StringBuilder sb = new StringBuilder();
        sb.append("<b>📄 订单详情</b>\n\n");
        sb.append("订单号：<code>").append(esc(order.getOrderNo())).append("</code>\n");
        sb.append("内容：").append(esc(order.getProductName())).append(" × ").append(order.getQuantity()).append("\n");
        sb.append("订单金额：").append(order.getTotalAmount().toPlainString()).append(" ").append(esc(currency)).append("\n");
        sb.append("支付方式：").append(esc(settingService.getPaymentDisplayName(order.getPaymentMethod()))).append("\n");
        sb.append("订单状态：<b>").append(esc(order.getStatus().getLabel())).append("</b>\n");
        if (order.isTestOrder()) {
            sb.append(MessageConstants.TG_TEST_ORDER_NOTE).append("\n");
        }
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
                    // 按订单实际网络取地址与精确金额（4 位小数尾数用于识别付款）
                    UsdtNetwork network = usdtNetworkOf(order);
                    String address = paymentGatewayService.usdtAddressFor(network);
                    String note = settingService.getRaw(SettingKeyConstants.PAY_USDT_NOTE);
                    sb.append("<b>💎 USDT 收款信息</b>\n");
                    sb.append("网络：<b>").append(esc(network.getCode())).append("</b>\n");
                    sb.append("应付金额：<code>").append(order.getPayAmount().toPlainString()).append("</code> USDT\n");
                    sb.append("收款地址：<code>")
                            .append(esc(address.isBlank() ? MessageConstants.TG_USDT_ADDRESS_UNSET : address))
                            .append("</code>\n");
                    sb.append("⏰ 请在 ").append(paymentGatewayService.usdtExpireMinutes())
                            .append(" 分钟内完成转账，超时订单自动取消。\n");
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
            if (order.getDeliveryType() == DeliveryType.SUPPLIER) {
                sb.append("\n✅ 已确认收款，").append(esc(MessageConstants.TG_SUPPLIER_PENDING)).append("。");
            } else {
                sb.append("\n✅ 已确认收款，当前为人工发货商品，管理员将尽快为您发货。");
            }
        } else if (order.getStatus() == OrderStatus.COMPLETED
                && order.getDeliveryContent() != null && !order.getDeliveryContent().isBlank()) {
            sb.append("\n<b>🎁 发货内容：</b>\n<pre>").append(esc(order.getDeliveryContent())).append("</pre>");
            if (order.getDeliveryMessage() != null && !order.getDeliveryMessage().isBlank()) {
                sb.append(MessageConstants.TG_DELIVERY_MESSAGE_TITLE).append(esc(order.getDeliveryMessage()));
            }
        }

        render(chatId, editMessageId, sb.toString(), orderDetailKeyboard(order));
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
        String currency = currency();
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
        String currency = currency();
        List<PaymentMethod> methods = settingService.getEnabledPaymentMethods(true);
        StringBuilder sb = new StringBuilder();
        sb.append("<b>💰 选择充值支付方式</b>\n\n");
        sb.append("充值金额：<b>").append(amount.toPlainString()).append(" ").append(esc(currency)).append("</b>\n");

        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        for (PaymentMethod method : methods) {
            // USDT 需先选网络，再按精确金额下单
            String callback = method == PaymentMethod.USDT
                    ? TelegramCallbackConstants.PREFIX_USDT_CHOOSE + "top:" + amount.toPlainString()
                    : TelegramCallbackConstants.PREFIX_TOPUP_PAY + amount.toPlainString()
                    + TelegramCallbackConstants.DELIMITER + method.name();
            rows.add(List.of(InlineKeyboardButton.callback(
                    "💳 " + settingService.getPaymentDisplayName(method), callback)));
        }
        // 测试模式开启时才展示挡板支付入口；关闭时机器人内无任何测试支付痕迹
        if (paymentStubService.isTestModeEnabled()) {
            rows.add(List.of(InlineKeyboardButton.callback(MessageConstants.BTN_TEST_PAY,
                    TelegramCallbackConstants.PREFIX_TEST_PAY + "top:" + amount.toPlainString())));
        }
        rows.add(List.of(
                InlineKeyboardButton.callback(MessageConstants.BTN_BACK_RECHARGE, TelegramCallbackConstants.MENU_RECHARGE),
                InlineKeyboardButton.callback(MessageConstants.BTN_HOME_SHORT, TelegramCallbackConstants.MENU_HOME)
        ));
        render(chatId, editMessageId, sb.toString(), new InlineKeyboardMarkup(rows));
    }

    /**
     * 测试支付渠道选择页（挡板，仅测试模式可见）。
     * <p>用户在此选择要模拟的真实支付渠道，随后按该渠道创建订单并打标为测试订单。</p>
     *
     * @param chatId        会话 ID
     * @param editMessageId 原地编辑的消息 ID
     * @param rest          业务上下文：prod:{productId}:{qty} 或 top:{amount}
     */
    private void sendTestChannelChooser(Long chatId, Long editMessageId, String rest) {
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        rows.add(List.of(InlineKeyboardButton.callback(MessageConstants.TG_TEST_CHANNEL_USDT,
                TelegramCallbackConstants.PREFIX_TEST_CHANNEL + PaymentMethod.USDT.name()
                        + TelegramCallbackConstants.DELIMITER + rest)));
        rows.add(List.of(InlineKeyboardButton.callback(MessageConstants.TG_TEST_CHANNEL_GATEWAY,
                TelegramCallbackConstants.PREFIX_TEST_CHANNEL + PaymentMethod.THIRD_PARTY.name()
                        + TelegramCallbackConstants.DELIMITER + rest)));
        rows.add(List.of(InlineKeyboardButton.callback(MessageConstants.TG_TEST_CHANNEL_MANUAL,
                TelegramCallbackConstants.PREFIX_TEST_CHANNEL + PaymentMethod.MANUAL.name()
                        + TelegramCallbackConstants.DELIMITER + rest)));
        rows.add(List.of(
                InlineKeyboardButton.callback(MessageConstants.BTN_HOME_SHORT, TelegramCallbackConstants.MENU_HOME)));
        render(chatId, editMessageId, MessageConstants.TG_TEST_CHANNEL_TITLE, new InlineKeyboardMarkup(rows));
    }

    /**
     * 挡板测试下单：按所选真实渠道创建订单并打标为测试订单。
     * <p>USDT 走后台默认网络（精确金额由下单逻辑生成，模拟时按该金额回调）；
     * 渠道本身的启用开关仍受后台控制（先启用渠道，再模拟到账）。</p>
     *
     * @param user    当前用户
     * @param channel 模拟渠道（USDT / THIRD_PARTY / MANUAL）
     * @param rest    业务上下文：prod:{productId}:{qty} 或 top:{amount}
     * @return 已打标的测试订单
     */
    private StoreOrder createTestOrder(TgUser user, PaymentMethod channel, String rest) {
        String[] parts = rest.split(TelegramCallbackConstants.DELIMITER);
        StoreOrder order;
        if ("prod".equals(parts[0])) {
            Long prodId = Long.parseLong(parts[1]);
            int qty = Integer.parseInt(parts[2]);
            order = orderService.createProductOrder(user.getId(), prodId, qty, channel);
        } else {
            BigDecimal amount = new BigDecimal(parts[1]);
            order = orderService.createRechargeOrder(user.getId(), amount, channel);
        }
        return paymentStubService.markAsTestOrder(order.getId());
    }

    /**
     * 模拟场景选择页（挡板，仅测试订单可见）。
     * <p>按订单支付渠道展示适用的模拟场景：USDT 五种全有，网关无重复 TxHash 场景，
     * 人工仅成功与过期两种。</p>
     *
     * @param chatId        会话 ID
     * @param editMessageId 原地编辑的消息 ID
     * @param order         测试订单
     */
    private void sendTestScenarioChooser(Long chatId, Long editMessageId, StoreOrder order) {
        List<StubScenario> scenarios = switch (order.getPaymentMethod()) {
            case USDT -> List.of(StubScenario.SUCCESS, StubScenario.AMOUNT_MISMATCH, StubScenario.EXPIRED,
                    StubScenario.DUPLICATE_TX_HASH, StubScenario.WRONG_SECRET);
            case THIRD_PARTY -> List.of(StubScenario.SUCCESS, StubScenario.AMOUNT_MISMATCH, StubScenario.EXPIRED,
                    StubScenario.WRONG_SECRET);
            case MANUAL -> List.of(StubScenario.SUCCESS, StubScenario.EXPIRED);
            default -> List.of();
        };
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        for (StubScenario scenario : scenarios) {
            rows.add(List.of(InlineKeyboardButton.callback("🧪 " + scenario.getLabel(),
                    TelegramCallbackConstants.PREFIX_TEST_RUN + order.getPaymentMethod().name()
                            + TelegramCallbackConstants.DELIMITER + scenario.getCode()
                            + TelegramCallbackConstants.DELIMITER + order.getOrderNo())));
        }
        rows.add(List.of(
                InlineKeyboardButton.callback(MessageConstants.BTN_HOME_SHORT, TelegramCallbackConstants.MENU_HOME)));
        String text = String.format(MessageConstants.TG_TEST_SCENARIO_TITLE_FMT,
                esc(order.getOrderNo()), settingService.getPaymentDisplayName(order.getPaymentMethod()),
                order.getPayAmount().toPlainString() + " " + esc(order.getPayCurrency()));
        render(chatId, editMessageId, text, new InlineKeyboardMarkup(rows));
    }

    /**
     * 主菜单九按钮键盘（Jk 布局：商店 / 我的订单+钱包 / 最新动态+邀请赚钱 /
     * 收藏+帮助 / API 权限+设置），按钮文案按用户语言切换（中英文）。
     *
     * @param user 当前用户
     * @return 主菜单键盘
     */
    private InlineKeyboardMarkup mainMenuKeyboard(TgUser user) {
        String lang = languageService.getLanguage(user.getId());
        return new InlineKeyboardMarkup(List.of(
                List.of(InlineKeyboardButton.callback(
                        languageService.t("BTN_SHOP", lang), TelegramCallbackConstants.MENU_CATEGORIES)),
                List.of(
                        InlineKeyboardButton.callback(
                                languageService.t("BTN_MY_ORDERS", lang), TelegramCallbackConstants.MENU_ORDERS),
                        InlineKeyboardButton.callback(
                                languageService.t("BTN_WALLET", lang), TelegramCallbackConstants.MENU_WALLET)
                ),
                List.of(
                        InlineKeyboardButton.callback(
                                languageService.t("BTN_NEWS", lang), TelegramCallbackConstants.MENU_NEWS),
                        InlineKeyboardButton.callback(
                                languageService.t("BTN_INVITE", lang), TelegramCallbackConstants.MENU_INVITE)
                ),
                List.of(
                        InlineKeyboardButton.callback(
                                languageService.t("BTN_FAVORITES", lang), TelegramCallbackConstants.MENU_FAVORITES),
                        InlineKeyboardButton.callback(
                                languageService.t("BTN_HELP_SHORT", lang), TelegramCallbackConstants.MENU_HELP)
                ),
                List.of(
                        InlineKeyboardButton.callback(
                                languageService.t("BTN_API", lang), TelegramCallbackConstants.MENU_API),
                        InlineKeyboardButton.callback(
                                languageService.t("BTN_SETTINGS", lang), TelegramCallbackConstants.MENU_SETTINGS)
                )
        ));
    }

    private InlineKeyboardMarkup orderDetailKeyboard(StoreOrder order) {
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        if (order.getStatus() == OrderStatus.PENDING_PAYMENT) {
            // 测试模式 + 测试订单：展示模拟到账入口（关闭测试模式后按钮消失，回调本身也会拒绝）
            if (paymentStubService.isTestModeEnabled() && order.isTestOrder()) {
                rows.add(List.of(InlineKeyboardButton.callback(
                        MessageConstants.BTN_TEST_SIMULATE,
                        TelegramCallbackConstants.PREFIX_TEST_SIMULATE + order.getOrderNo())));
            }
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

    private InlineKeyboardMarkup ticketDetailKeyboard(SupportTicket ticket) {
        List<List<InlineKeyboardButton>> rows = new ArrayList<>();
        if (ticket.getStatus() != TicketStatus.CLOSED) {
            rows.add(List.of(
                    InlineKeyboardButton.callback(MessageConstants.BTN_TICKET_FOLLOWUP,
                            TelegramCallbackConstants.PREFIX_TICKET_REPLY + ticket.getTicketNo()),
                    InlineKeyboardButton.callback(MessageConstants.BTN_TICKET_CLOSE,
                            TelegramCallbackConstants.PREFIX_TICKET_CLOSE + ticket.getTicketNo())
            ));
        }
        rows.add(List.of(
                InlineKeyboardButton.callback(MessageConstants.BTN_MY_TICKETS, TelegramCallbackConstants.MENU_TICKETS),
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

    /** 取商城基础计价货币 */
    private String currency() {
        return settingService.get(SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY);
    }

    /** 生成用户专属邀请链接；机器人用户名未配置时返回提示文本 */
    private String inviteLink(TgUser user) {
        String botUsername = settingService.getRaw(SettingKeyConstants.BOT_USERNAME);
        if (botUsername.isBlank()) {
            return "未配置机器人用户名，请联系管理员";
        }
        return referralService.buildInviteLink(botUsername, user.getTelegramId());
    }

    /** 距下一等级还差的展示文本；已达最高等级时显示“已达最高等级” */
    private String amountToNextText(MembershipService.MembershipInfo info, String currency) {
        if (info.level() == MembershipLevel.VIP) {
            return MessageConstants.TG_PROFILE_CARD_MAX_LEVEL;
        }
        return info.amountToNext().setScale(2, RoundingMode.HALF_UP).toPlainString() + " " + currency;
    }

    /** 从订单计价币种（如 USDT-BEP20 / USDT-TRC20）解析收款网络 */
    private UsdtNetwork usdtNetworkOf(StoreOrder order) {
        String payCurrency = order.getPayCurrency();
        if (payCurrency != null && payCurrency.startsWith(OrderConstants.PAY_CURRENCY_USDT_PREFIX)) {
            return UsdtNetwork.fromCode(payCurrency.substring(OrderConstants.PAY_CURRENCY_USDT_PREFIX.length()));
        }
        return UsdtNetwork.fromCode(settingService.get(SettingKeyConstants.PAY_USDT_NETWORK,
                SettingKeyConstants.DEFAULT_USDT_NETWORK));
    }

    private String esc(String text) {
        return TelegramTextUtil.escapeHtml(text);
    }
}
