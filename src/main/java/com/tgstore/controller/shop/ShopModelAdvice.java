package com.tgstore.controller.shop;

import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.constant.ShopViewConstants;
import com.tgstore.constant.TelegramCommandConstants;
import com.tgstore.service.SystemSettingService;
import com.tgstore.service.WebStoreService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.Map;

/**
 * Web 前台商城全局公共 Model 属性切面。
 * <p>为所有前台商城页面统一注入品牌名称、货币代码与货币符号、购物车角标件数、
 * 当前导航路径及客服/机器人公开引导配置。</p>
 */
@ControllerAdvice(assignableTypes = ShopController.class)
public class ShopModelAdvice {

    private final SystemSettingService settingService;
    private final WebStoreService webStoreService;

    public ShopModelAdvice(SystemSettingService settingService, WebStoreService webStoreService) {
        this.settingService = settingService;
        this.webStoreService = webStoreService;
    }

    /**
     * 注入商城展示名称。
     *
     * @return 商城名称
     */
    @ModelAttribute(ShopViewConstants.ATTR_STORE_NAME)
    public String storeName() {
        return settingService.get(SettingKeyConstants.STORE_NAME, SettingKeyConstants.DEFAULT_STORE_NAME);
    }

    /**
     * 注入商城基础货币代码。
     *
     * @return 货币代码
     */
    @ModelAttribute(ShopViewConstants.ATTR_STORE_CURRENCY)
    public String storeCurrency() {
        return settingService.get(SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY);
    }

    /**
     * 注入商城货币符号（如 ¥ 或 $）。
     *
     * @return 货币符号
     */
    @ModelAttribute(ShopViewConstants.ATTR_CURRENCY_SYMBOL)
    public String currencySymbol() {
        String code = settingService.get(SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY);
        return webStoreService.resolveCurrencySymbol(code);
    }

    /**
     * 注入当前请求路径（用于导航栏激活高亮）。
     *
     * @param request HTTP 请求
     * @return 当前 URI
     */
    @ModelAttribute(ShopViewConstants.ATTR_CURRENT_URI)
    public String currentUri(HttpServletRequest request) {
        return request.getRequestURI();
    }

    /**
     * 注入当前浏览器会话购物车内的商品总件数。
     *
     * @param request HTTP 请求
     * @return 购物车件数
     */
    @ModelAttribute(ShopViewConstants.ATTR_CART_COUNT)
    @SuppressWarnings("unchecked")
    public int cartCount(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) {
            return 0;
        }
        Object raw = session.getAttribute(ShopViewConstants.SESSION_CART_MAP);
        if (!(raw instanceof Map<?, ?> map) || map.isEmpty()) {
            return 0;
        }
        int sum = 0;
        for (Object v : map.values()) {
            if (v instanceof Integer qty && qty > 0) {
                sum += qty;
            }
        }
        return sum;
    }

    /**
     * 注入 Telegram 机器人深链地址（当后台已配置机器人用户名时返回）。
     *
     * @return 机器人链接或空串
     */
    @ModelAttribute(ShopViewConstants.ATTR_BOT_LINK)
    public String botLink() {
        String username = settingService.getRaw(SettingKeyConstants.BOT_USERNAME).trim();
        if (username.startsWith(TelegramCommandConstants.BOT_MENTION_SEPARATOR)) {
            username = username.substring(TelegramCommandConstants.BOT_MENTION_SEPARATOR.length());
        }
        return username.isEmpty() ? SettingKeyConstants.EMPTY : (ShopViewConstants.TELEGRAM_ME_PREFIX + username);
    }

    /**
     * 注入客服联系方式说明文案。
     *
     * @return 客服说明
     */
    @ModelAttribute(ShopViewConstants.ATTR_SUPPORT_CONTACT)
    public String supportContact() {
        return settingService.get(SettingKeyConstants.BOT_SUPPORT_CONTACT, SettingKeyConstants.DEFAULT_SUPPORT_CONTACT);
    }

    /**
     * 注入官方公告频道展示名称。
     *
     * @return 公告频道名或空串
     */
    @ModelAttribute(ShopViewConstants.ATTR_ANNOUNCE_CHANNEL)
    public String announceChannel() {
        return settingService.getRaw(SettingKeyConstants.BOT_ANNOUNCE_CHANNEL).trim();
    }

    /**
     * 注入商城帮助指南正文。
     *
     * @return 帮助文案
     */
    @ModelAttribute(ShopViewConstants.ATTR_HELP_MESSAGE)
    public String helpMessage() {
        return settingService.get(SettingKeyConstants.BOT_HELP_MESSAGE, SettingKeyConstants.DEFAULT_HELP_MESSAGE);
    }
}
