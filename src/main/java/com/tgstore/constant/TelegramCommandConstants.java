package com.tgstore.constant;

/**
 * Telegram 机器人斜杠指令常量类。
 */
public final class TelegramCommandConstants {

    private TelegramCommandConstants() {
    }

    /** 指令前缀符号 */
    public static final String COMMAND_PREFIX = "/";

    /** 群组内 @机器人 指令分隔符号 */
    public static final String BOT_MENTION_SEPARATOR = "@";

    /** 指令与参数空白分隔正则 */
    public static final String WHITESPACE_SPLIT_REGEX = "\\s+";

    /** 启动/主菜单指令 */
    public static final String CMD_START = "/start";

    /** 主菜单别名指令 */
    public static final String CMD_MENU = "/menu";

    /** 浏览商品指令 */
    public static final String CMD_SHOP = "/shop";

    /** 我的订单指令 */
    public static final String CMD_ORDERS = "/orders";

    /** 个人中心指令 */
    public static final String CMD_PROFILE = "/profile";

    /** 余额充值指令 */
    public static final String CMD_RECHARGE = "/recharge";

    /** 帮助与客服指令 */
    public static final String CMD_HELP = "/help";

    /** 取消当前多步输入指令 */
    public static final String CMD_CANCEL = "/cancel";
}
