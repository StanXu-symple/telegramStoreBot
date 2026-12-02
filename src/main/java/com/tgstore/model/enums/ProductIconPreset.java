package com.tgstore.model.enums;

import java.util.List;
import java.util.Locale;

/**
 * 商品可选预设图标枚举。
 * <p>采用跨平台原生 Emoji 图标，同时兼容离线管理后台界面与 Telegram 机器人内联按钮/消息展示；
 * 按数字商品常见类目划分为 5 大分组，后台既支持点选预设，也允许管理员自行输入任意 Emoji。</p>
 */
public enum ProductIconPreset {

    // ==================== 常用通用 ====================

    /** 通用商品默认图标 */
    PACKAGE("📦", "通用商品", ProductIconPreset.GROUP_GENERAL),
    /** 分类目录默认图标 */
    FOLDER("📁", "分类目录", ProductIconPreset.GROUP_GENERAL),
    /** 专题合集分类图标 */
    CARD_INDEX("🗂️", "专题合集", ProductIconPreset.GROUP_GENERAL),
    /** 综合商城/购物袋图标 */
    SHOPPING_BAGS("🛍️", "综合商城", ProductIconPreset.GROUP_GENERAL),
    /** 礼品卡与兑换礼盒 */
    GIFT("🎁", "礼品卡券", ProductIconPreset.GROUP_GENERAL),
    /** 优惠折扣与特价标 */
    TAG("🏷️", "折扣特惠", ProductIconPreset.GROUP_GENERAL),
    /** 自动秒发与极速到账 */
    BOLT("⚡", "极速秒发", ProductIconPreset.GROUP_GENERAL),
    /** 热销爆款商品 */
    FIRE("🔥", "热门爆款", ProductIconPreset.GROUP_GENERAL),
    /** 高阶会员与尊享套餐 */
    GEM("💎", "尊享高阶", ProductIconPreset.GROUP_GENERAL),
    /** 精选推荐商品 */
    STAR("🌟", "精选推荐", ProductIconPreset.GROUP_GENERAL),
    /** 优惠券/兑换票券 */
    TICKET("🎫", "兑换券码", ProductIconPreset.GROUP_GENERAL),

    // ==================== AI 与软件 ====================

    /** AI 大模型与对话订阅 */
    ROBOT("🤖", "AI 模型", ProductIconPreset.GROUP_AI_SOFTWARE),
    /** 智能助理与思考工具 */
    BRAIN("🧠", "智能助手", ProductIconPreset.GROUP_AI_SOFTWARE),
    /** 生成式创意与增强能力 */
    SPARKLES("✨", "创意生成", ProductIconPreset.GROUP_AI_SOFTWARE),
    /** 桌面软件与效率办公 */
    LAPTOP("💻", "软件办公", ProductIconPreset.GROUP_AI_SOFTWARE),
    /** 开发者与工程工具 */
    TOOLS("🛠️", "开发工具", ProductIconPreset.GROUP_AI_SOFTWARE),
    /** 笔记、文档与知识库 */
    MEMO("📝", "笔记文档", ProductIconPreset.GROUP_AI_SOFTWARE),
    /** 图像设计与创意绘图 */
    PALETTE("🎨", "设计绘图", ProductIconPreset.GROUP_AI_SOFTWARE),
    /** 数据分析与商业报表 */
    CHART("📊", "数据分析", ProductIconPreset.GROUP_AI_SOFTWARE),

    // ==================== 影音与阅读 ====================

    /** 影视流媒体会员 */
    CLAPPER("🎬", "影视会员", ProductIconPreset.GROUP_MEDIA),
    /** 电视/视频平台订阅 */
    TV("📺", "视频订阅", ProductIconPreset.GROUP_MEDIA),
    /** 音乐流媒体会员 */
    MUSIC("🎵", "音乐会员", ProductIconPreset.GROUP_MEDIA),
    /** 音频、播客与有声书 */
    HEADPHONES("🎧", "音频播客", ProductIconPreset.GROUP_MEDIA),
    /** 电子书、学习与课程 */
    BOOKS("📚", "阅读课程", ProductIconPreset.GROUP_MEDIA),
    /** 报刊与付费资讯 */
    NEWSPAPER("📰", "资讯订阅", ProductIconPreset.GROUP_MEDIA),

    // ==================== 游戏与充值 ====================

    /** 综合游戏账号与点卡 */
    GAMEPAD("🎮", "游戏点卡", ProductIconPreset.GROUP_GAMING),
    /** 主机与街机游戏 */
    JOYSTICK("🕹️", "主机游戏", ProductIconPreset.GROUP_GAMING),
    /** 电竞赛事与高阶权益 */
    TROPHY("🏆", "电竞特权", ProductIconPreset.GROUP_GAMING),
    /** 游戏礼包与随机盲盒 */
    DICE("🎲", "道具礼包", ProductIconPreset.GROUP_GAMING),
    /** 游戏货币与虚拟点数 */
    COIN("🪙", "游戏代币", ProductIconPreset.GROUP_GAMING),

    // ==================== 账号与网络 ====================

    /** 激活码、License 与 Key */
    KEY("🔑", "激活密钥", ProductIconPreset.GROUP_ACCOUNT_NET),
    /** 独享成品账号与安全登录 */
    LOCK_KEY("🔐", "独享账号", ProductIconPreset.GROUP_ACCOUNT_NET),
    /** 全球网络、代理与节点 */
    GLOBE("🌐", "网络代理", ProductIconPreset.GROUP_ACCOUNT_NET),
    /** 安全防护与隐私服务 */
    SHIELD("🛡️", "安全隐私", ProductIconPreset.GROUP_ACCOUNT_NET),
    /** 云存储、网盘与云服务器 */
    CLOUD("☁️", "云盘服务", ProductIconPreset.GROUP_ACCOUNT_NET),
    /** 移动端 App 与应用商店 */
    MOBILE("📱", "移动应用", ProductIconPreset.GROUP_ACCOUNT_NET),
    /** 企业或隐私邮箱服务 */
    EMAIL("📧", "邮箱服务", ProductIconPreset.GROUP_ACCOUNT_NET),
    /** 皇冠 VIP 尊贵会员 */
    CROWN("👑", "VIP 会员", ProductIconPreset.GROUP_ACCOUNT_NET),
    /** 账号升级与加速代充 */
    ROCKET("🚀", "升级加速", ProductIconPreset.GROUP_ACCOUNT_NET);

    /** 商品未设置自定义图标时的兜底默认图标 */
    public static final String DEFAULT_ICON = "📦";

    /** 商品分类未设置自定义图标时的兜底默认图标 */
    public static final String DEFAULT_CATEGORY_ICON = "📁";

    /** 图标分组名：常用通用 */
    public static final String GROUP_GENERAL = "常用通用";

    /** 图标分组名：AI 与软件 */
    public static final String GROUP_AI_SOFTWARE = "AI与软件";

    /** 图标分组名：影音阅读 */
    public static final String GROUP_MEDIA = "影音阅读";

    /** 图标分组名：游戏充值 */
    public static final String GROUP_GAMING = "游戏充值";

    /** 图标分组名：账号与网络 */
    public static final String GROUP_ACCOUNT_NET = "账号与网络";

    private static final List<String> GROUPS = List.of(
            GROUP_GENERAL,
            GROUP_AI_SOFTWARE,
            GROUP_MEDIA,
            GROUP_GAMING,
            GROUP_ACCOUNT_NET
    );

    private final String symbol;
    private final String label;
    private final String group;

    ProductIconPreset(String symbol, String label, String group) {
        this.symbol = symbol;
        this.label = label;
        this.group = group;
    }

    /**
     * 获取图标 Emoji 字符。
     */
    public String getSymbol() {
        return symbol;
    }

    /**
     * 获取图标中文说明标签。
     */
    public String getLabel() {
        return label;
    }

    /**
     * 获取图标所属展示分组。
     */
    public String getGroup() {
        return group;
    }

    /**
     * 返回有序的图标分组名称列表（供管理端图标选择器分组标签渲染）。
     *
     * @return 不可变分组名称列表
     */
    public static List<String> listGroups() {
        return GROUPS;
    }

    /**
     * 根据分类名与商品名推断一个贴合语境的默认推荐图标（主要用于演示目录播种）。
     *
     * @param categoryName 所属分类名称
     * @param productName  商品名称
     * @return 推荐的 Emoji 图标字符
     */
    public static String suggestIcon(String categoryName, String productName) {
        String combined = ((categoryName == null ? "" : categoryName) + " "
                + (productName == null ? "" : productName)).toLowerCase(Locale.ROOT);
        if (combined.contains("chatgpt") || combined.contains("openai") || combined.contains("claude")
                || combined.contains("gemini") || combined.contains("grok") || combined.contains("perplexity")
                || combined.contains("midjourney") || combined.contains("muse") || combined.contains("ai")) {
            return ROBOT.symbol;
        }
        if (combined.contains("netflix") || combined.contains("disney") || combined.contains("youtube")
                || combined.contains("hbo") || combined.contains("prime") || combined.contains("crunchyroll")
                || combined.contains("paramount") || combined.contains("iptv") || combined.contains("movie")) {
            return CLAPPER.symbol;
        }
        if (combined.contains("spotify") || combined.contains("tidal") || combined.contains("apple music")
                || combined.contains("deezer") || combined.contains("music") || combined.contains("soundcloud")) {
            return MUSIC.symbol;
        }
        if (combined.contains("vpn") || combined.contains("proxy") || combined.contains("nord")
                || combined.contains("express") || combined.contains("surfshark") || combined.contains("mullvad")) {
            return GLOBE.symbol;
        }
        if (combined.contains("game") || combined.contains("steam") || combined.contains("xbox")
                || combined.contains("playstation") || combined.contains("nintendo") || combined.contains("roblox")
                || combined.contains("valorant") || combined.contains("minecraft") || combined.contains("discord")) {
            return GAMEPAD.symbol;
        }
        if (combined.contains("adobe") || combined.contains("canva") || combined.contains("figma")
                || combined.contains("capcut") || combined.contains("design") || combined.contains("creative")) {
            return PALETTE.symbol;
        }
        if (combined.contains("cloud") || combined.contains("icloud") || combined.contains("dropbox")
                || combined.contains("google one") || combined.contains("mega") || combined.contains("drive")) {
            return CLOUD.symbol;
        }
        if (combined.contains("gift") || combined.contains("card") || combined.contains("voucher")) {
            return GIFT.symbol;
        }
        if (combined.contains("office") || combined.contains("microsoft") || combined.contains("windows")
                || combined.contains("jetbrains") || combined.contains("github") || combined.contains("cursor")
                || combined.contains("notion") || combined.contains("software")) {
            return LAPTOP.symbol;
        }
        if (combined.contains("duolingo") || combined.contains("coursera") || combined.contains("udemy")
                || combined.contains("scribd") || combined.contains("grammarly") || combined.contains("education")) {
            return BOOKS.symbol;
        }
        if (combined.contains("telegram") || combined.contains("premium") || combined.contains("vip")
                || combined.contains("linkedin") || combined.contains("tinder") || combined.contains("social")) {
            return CROWN.symbol;
        }
        if (combined.contains("key") || combined.contains("cdk") || combined.contains("license")) {
            return KEY.symbol;
        }
        if (combined.contains("mail") || combined.contains("proton")) {
            return EMAIL.symbol;
        }
        return PACKAGE.symbol;
    }

    /**
     * 根据分类名推断一个贴合语境的默认分类图标（未命中特定类目时回退默认分类图标 📁）。
     *
     * @param categoryName 分类名称
     * @return 推荐的分类 Emoji 图标字符
     */
    public static String suggestCategoryIcon(String categoryName) {
        String suggested = suggestIcon(categoryName, null);
        return PACKAGE.symbol.equals(suggested) ? DEFAULT_CATEGORY_ICON : suggested;
    }
}
