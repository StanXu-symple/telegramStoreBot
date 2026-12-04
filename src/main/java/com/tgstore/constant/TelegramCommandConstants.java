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

    /** 个人中心指令（Jk 指令集的 /account 为同义指令，两者均保留） */
    public static final String CMD_PROFILE = "/profile";

    /** 账户页指令（与 /profile 同义，Jk 实测有效指令） */
    public static final String CMD_ACCOUNT = "/account";

    /** 钱包指令（余额、会员进度与充值入口，Jk 实测有效指令） */
    public static final String CMD_WALLET = "/wallet";

    /** 余额充值指令（保留为 /wallet 的别名兼容） */
    public static final String CMD_RECHARGE = "/recharge";

    /** 语言切换指令（Jk 实测有效指令） */
    public static final String CMD_LANGUAGE = "/language";

    /** 支付问题支持指令（固定回复支付支持文案，Jk 实测有效指令） */
    public static final String CMD_PAYSUPPORT = "/paysupport";

    /** 帮助与客服指令 */
    public static final String CMD_HELP = "/help";

    /** 取消当前多步输入指令 */
    public static final String CMD_CANCEL = "/cancel";

    /** 绑定 Web 商城账号指令（用法：/bind 绑定码） */
    public static final String CMD_BIND = "/bind";

    /** /start 深链参数前缀：绑定 Web 商城账号（如 /start bind_8A3F9K） */
    public static final String START_PARAM_BIND_PREFIX = "bind_";
}
