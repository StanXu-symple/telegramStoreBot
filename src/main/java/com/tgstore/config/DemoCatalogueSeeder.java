package com.tgstore.config;

import com.tgstore.model.entity.Announcement;
import com.tgstore.model.entity.Category;
import com.tgstore.model.entity.Product;
import com.tgstore.model.enums.AnnouncementType;
import com.tgstore.model.enums.DeliveryType;
import com.tgstore.model.enums.ProductForm;
import com.tgstore.model.enums.ProductIconPreset;
import com.tgstore.repository.AnnouncementRepository;
import com.tgstore.repository.ProductRepository;
import com.tgstore.service.ProductService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
* Jk Digital 对等演示目录种子数据（OPT-IN，仅演示用）。
*
* <p>默认关闭：只有当环境变量 {@code SEED_DEMO_CATALOGUE=true} 时才会在启动时
* 写入演示分类与商品，生产环境缺省不做任何事；管理后台也可通过
* 「一键导入测试数据」按钮随时按需导入（同一批数据，同一幂等逻辑）。</p>
*
* <p>数据来源：Jk Digital 商品池，见 jk-digital-full-data-2026-12-02.md
* （官网 jkdigital.store 27 个分类、397 个商品，2026-12-02 实测）。
* 本种子是精选子集：覆盖全部 27 个分类，每类 2–3 个代表性商品，共 57 个。
* 其中两档价格取自 Jk 机器人广播实测价——ChatGPT Plus K12 $10.99
* （官网同名商品标 $15.59，价格不一致，以机器人广播价为准）、Muse AI 1B
* Tokens $0.20（闪购价；官网当前最低 $0.26，闪购价已过期）——其余价格均取自
* 官网标价，并在商品描述中明确标注为“官网价，未经机器人广播确认”，
* 上线前必须在管理后台改为真实价格与真实库存。</p>
*
* <p>幂等规则（按商品名）：已存在同名商品时跳过该商品，绝不重复创建；
* 因此重复导入、目录非空时导入都安全，只补缺失的商品。所有演示卡密内容均以
* {@code TEST-STUB-} 开头，不是真实可用的账号 / CDK / Key，下单测试后请在
* 后台删除。关闭开关不会删除已播种的演示数据；如需清理，请在管理后台
* 删除演示商品与公告。</p>
*
* <p>等级说明：Jk 实测等级为 Bronze → Silver → VIP，全聊天记录无 Gold 的
* 文字证据；本种子不创建任何等级数据。</p>
*/
@Component
public class DemoCatalogueSeeder {

private static final Logger log = LoggerFactory.getLogger(DemoCatalogueSeeder.class);

/** 开启演示目录播种的环境变量名。 */
public static final String ENV_SEED_DEMO_CATALOGUE = "SEED_DEMO_CATALOGUE";

/** 演示卡密内容前缀：任何以此前缀开头的内容都不是真实可用的账号 / CDK / Key。 */
public static final String STUB_CARD_PREFIX = "TEST-STUB-";

/** 演示公告标题（用于幂等判断：同标题公告已存在时不再重复创建）。 */
public static final String DEMO_ANNOUNCEMENT_TITLE = "[DEMO] 演示目录已上架（测试数据，非真实库存）";

/** Jk 风格上新演示公告标题（幂等键）。 */
public static final String DEMO_SHOP_UPDATE_TITLE = "[DEMO/测试数据] Shop update：最近 12 小时上新（Jk 风格测试公告）";

/** 闪购演示公告标题（幂等键）。 */
public static final String DEMO_FLASH_SALE_TITLE = "[DEMO/测试数据] 闪购：Muse AI 1B Tokens $0.20（测试数据）";

/**
* 官网价标注：价格取自 jkdigital.store 标价（2026-12-02 实测），
* 未经 Jk 机器人广播确认；上线前请改为真实价格。
*/
public static final String WEBSITE_PRICE_NOTE = "[官网价] 价格取自 jkdigital.store（2026-12-02 实测），未经机器人广播确认。";

private final ProductService productService;
private final ProductRepository productRepository;
private final AnnouncementRepository announcementRepository;
private final boolean enabled;

public DemoCatalogueSeeder(ProductService productService,
ProductRepository productRepository,
AnnouncementRepository announcementRepository,
@Value("${SEED_DEMO_CATALOGUE:false}") boolean enabled) {
this.productService = productService;
this.productRepository = productRepository;
this.announcementRepository = announcementRepository;
this.enabled = enabled;
}

public boolean isEnabled() {
return enabled;
}

/**
* 启动时调用的入口：开关关闭时只记一条日志，不做任何写入。
*/
@Transactional
public void seedIfEnabled() {
if (!enabled) {
log.info("Demo catalogue seeding is disabled ({} is not 'true'); skipping.", ENV_SEED_DEMO_CATALOGUE);
return;
}
seed();
}

/**
* 播种演示目录（按商品名幂等：同名商品已存在时跳过，只补缺失的商品）。
*
* @return 本次新建的商品数量
*/
@Transactional
public int seed() {
return seedDetailed().created();
}

/**
* 播种演示目录并报告新建与跳过数（供管理后台「一键导入测试数据」展示）。
*
* @return 本次新建与跳过的商品数量
*/
@Transactional
public SeedResult seedDetailed() {
int created = 0;
int skipped = 0;
for (DemoProduct spec: CATALOGUE) {
if (productRepository.findByName(spec.name()).isPresent()) {
skipped++;
continue;
}
Category category = findOrCreateCategory(spec.categoryName(), spec.categorySort());
String suggestedIcon = ProductIconPreset.suggestIcon(spec.categoryName(), spec.name());
Product product = productService.saveProduct(
null, category.getId(), spec.name(), suggestedIcon, spec.description(),
spec.price(), spec.deliveryType(), spec.stock(), 1, 10, spec.sortOrder(), true);
productService.saveProductDetail(product.getId(), spec.form(), spec.warranty(), spec.duration());
if (spec.deliveryType() == DeliveryType.AUTO_CARD) {
StringBuilder stubCards = new StringBuilder();
for (int i = 1; i <= spec.stock(); i++) {
if (i > 1) {
stubCards.append('\n');
}
stubCards.append(STUB_CARD_PREFIX).append(product.getId()).append('-')
.append(String.format("%03d", i));
}
int imported = productService.importCards(product.getId(), stubCards.toString());
log.info("Demo product '{}' seeded with {} TEST-STUB card key(s).", spec.name(), imported);
}
created++;
}
seedAnnouncements();
log.info("Demo catalogue seeded: {} demo product(s) created, {} skipped (already exist).",
created, skipped);
return new SeedResult(created, skipped);
}

private Category findOrCreateCategory(String name, int sortOrder) {
for (Category category: productService.listAllCategories()) {
if (name.equals(category.getName())) {
return category;
}
}
return productService.saveCategory(
null, name, ProductIconPreset.suggestCategoryIcon(name), "演示目录分类（Jk Digital 商品池）", sortOrder, true);
}

private void seedAnnouncements() {
seedAnnouncement(DEMO_ANNOUNCEMENT_TITLE, AnnouncementType.NEW,
"演示目录已上架：覆盖 Jk Digital 全部 27 个分类的 57 个演示商品（USD 官网价/广播价）。"
+ "所有卡密均为 TEST-STUB 测试数据，不是真实可用的账号 / CDK / Key；"
+ "上线前请在管理后台改为真实价格、真实库存并删除演示公告。");
seedAnnouncement(DEMO_SHOP_UPDATE_TITLE, AnnouncementType.NEW,
"📊 Shop update: what changed in the last 12 hours\n\n"
+ "🆕 New in the shop\n"
+ "• (🌍Best) Chat GPT Plus ApplePay 1 month warranty 20D\n"
+ "• 200M Credit API Codex 5 Days - full warranty\n"
+ "• Grok Plus 30-day warranty 24h\n"
+ "• ⭐ Lovable Blank Account - No Creds\n"
+ "• 🔥 Adobe FULL Apps 14 Days full warranty\n"
+ "• 📝 Notion Business Code 3 months full warranty\n\n"
+ "✅ Back in stock\n"
+ "• Gemini AI Plus 6M (No Card Needed)\n"
+ "• Muse AI Account —30 Billion Tokens\n\n"
+ "以上为 Jk 风格测试公告，照录 2026-12-02 频道 Shop update 的部分条目，"
+ "仅用于验证公告展示与广播流程，不是真实上新。");
seedAnnouncement(DEMO_FLASH_SALE_TITLE, AnnouncementType.FLASH_SALE,
"🔥 MUSE AI FLASH SALE IS LIVE! 🔥\n"
+ "🚀 1 BILLION TOKENS AVAILABLE NOW!\n"
+ "✅ 1 Billion Tokens / ✅ 1-Day Warranty / ✅ Price 0.20$\n\n"
+ "照录 Jk 2026-11-27 闪购广播文案（Muse AI 1B Tokens $0.20 一日保修），"
+ "仅用于验证闪购公告展示，闪购价已过期，不是真实售价。");
}

private void seedAnnouncement(String title, AnnouncementType type, String content) {
boolean exists = announcementRepository.findAllByOrderByCreatedAtDesc().stream()
.anyMatch(a -> title.equals(a.getTitle()));
if (exists) {
return;
}
Announcement announcement = new Announcement();
announcement.setType(type);
announcement.setTitle(title);
announcement.setContent(content);
announcement.setEnabled(true);
announcement.setCreatedAt(LocalDateTime.now());
announcementRepository.save(announcement);
}

/**
* 播种结果：本次新建与跳过（已存在）的商品数量。
*/
public record SeedResult(int created, int skipped) {
}

/**
* 演示商品规格：分类、名称、USD 价格、发货方式、发货形态、保修、时长、描述、库存。
* <p>价格说明：ChatGPT Plus K12 $10.99 与 Muse AI 1B Tokens $0.20 取自 Jk 机器人
* 广播实测价；其余均为官网标价（描述中标注“官网价”）。</p>
*/
private record DemoProduct(String categoryName, int categorySort, String name, BigDecimal price,
DeliveryType deliveryType, ProductForm form, String warranty,
String duration, String description, int stock, int sortOrder) {
}

private static final List<DemoProduct> CATALOGUE = List.of(
// 1. Chat GPT — 机器人广播价 K12 $10.99（官网同名 $15.59，以广播价为准）
new DemoProduct("Chat GPT", 1, "ChatGPT Plus K12（2 年）", new BigDecimal("10.99"),
DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "Full warranty", "2 年",
"Jk 机器人广播实测价 $10.99（2026-11-29 降价广播，仅剩 2 件；官网同名商品标 $15.59，价格不一致，以机器人广播价为准）。"
+ "ChatGPT Plus 账号（K12 2 年），供应商代发，含邮箱 + 密码 + 2FA。",
2, 1),
new DemoProduct("Chat GPT", 1, "ChatGPT Plus 1M FW Shared（共享）", new BigDecimal("3.25"),
DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "No warranty", "1 个月",
WEBSITE_PRICE_NOTE + " ChatGPT Plus 共享账号 1 个月，portal 登录。",
3, 2),
new DemoProduct("Chat GPT", 1, "ChatGPT Go CDK 1m", new BigDecimal("7.32"),
DeliveryType.AUTO_CARD, ProductForm.CDK, "Full warranty", "1 个月",
WEBSITE_PRICE_NOTE + " ChatGPT Go 兑换码 1 个月，full warranty（ban 除外），卡密自动发货，演示卡密为 TEST-STUB 测试数据。",
10, 3),
// 2. Youtube Services
new DemoProduct("Youtube Services", 2, "1K Youtube Views", new BigDecimal("1.95"),
DeliveryType.SUPPLIER, ProductForm.SLOT, "Full warranty", "按次",
WEBSITE_PRICE_NOTE + " YouTube 1000 播放量，供应商代发。",
10, 1),
new DemoProduct("Youtube Services", 2, "1k YouTube Subscribers", new BigDecimal("65.00"),
DeliveryType.SUPPLIER, ProductForm.SLOT, "Full warranty", "按次",
WEBSITE_PRICE_NOTE + " YouTube 1000 订阅者，供应商代发。",
5, 2),
// 3. Google Flow
new DemoProduct("Google Flow", 3, "Google Flow Ultra 45000 Credits 1M", new BigDecimal("9.22"),
DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "Full warranty", "1 个月",
WEBSITE_PRICE_NOTE + " Google Flow Ultra 45000 credits 1 个月，full warranty，手动发货（portal + 扩展方式交付）。",
5, 1),
new DemoProduct("Google Flow", 3, "SLOT ULTRA X20 Random Flow Credit 1 month", new BigDecimal("12.87"),
DeliveryType.SUPPLIER, ProductForm.SLOT, "No warranty", "1 个月",
WEBSITE_PRICE_NOTE + " Google Flow Ultra 家庭共享位 1 个月，随机 0–25k credits，无保修。",
1, 2),
// 4. Mail Box Emails
new DemoProduct("Mail Box Emails", 4, "Emails Outlook/Hotmail", new BigDecimal("0.20"),
DeliveryType.AUTO_CARD, ProductForm.ACCOUNT, "No warranty", "长期",
WEBSITE_PRICE_NOTE + " Outlook/Hotmail 邮箱账号（Mail|Pass|Token，含 OTP 阅读链接），演示卡密为 TEST-STUB 测试数据。",
10, 1),
new DemoProduct("Mail Box Emails", 4, "Apple ID 2FA Gmail", new BigDecimal("3.13"),
DeliveryType.AUTO_CARD, ProductForm.ACCOUNT, "24H warranty", "长期",
WEBSITE_PRICE_NOTE + " Apple ID 2FA Gmail（默认美国区，24 小时保修），演示卡密为 TEST-STUB 测试数据。",
5, 2),
// 5. Figma
new DemoProduct("Figma", 5, "Figma Pro Edu 2yrs", new BigDecimal("3.67"),
DeliveryType.AUTO_CARD, ProductForm.ACCOUNT, "Full warranty", "2 年",
WEBSITE_PRICE_NOTE + " Figma Pro 教育版 2 年（Mail|Pass|Mail token），演示卡密为 TEST-STUB 测试数据。",
8, 1),
new DemoProduct("Figma", 5, "Figma Pro 1 year with 1 month warranty", new BigDecimal("6.49"),
DeliveryType.AUTO_CARD, ProductForm.ACCOUNT, "1 month warranty", "1 年",
WEBSITE_PRICE_NOTE + " Figma Pro 教育版 1 年，每月 3000 AI credits，30 天保修，演示卡密为 TEST-STUB 测试数据。",
5, 2),
// 6. Gemini
new DemoProduct("Gemini", 6, "Gemini AI Plus 12M", new BigDecimal("1.30"),
DeliveryType.SUPPLIER, ProductForm.LINK, "Full warranty", "12 个月",
WEBSITE_PRICE_NOTE + " Gemini AI Plus 12 个月兑换链接，需有效支付方式激活。",
10, 1),
new DemoProduct("Gemini", 6, "Gemini Plus 6m Links (No Card Required)", new BigDecimal("1.50"),
DeliveryType.SUPPLIER, ProductForm.LINK, "12H warranty", "6 个月",
WEBSITE_PRICE_NOTE + " Gemini Plus 6 个月兑换链接，免卡，12 小时 hold 保修。",
10, 2),
new DemoProduct("Gemini", 6, "Gemini AI Plus 6M (No Card Needed)", new BigDecimal("2.61"),
DeliveryType.SUPPLIER, ProductForm.LINK, "24H warranty", "6 个月",
WEBSITE_PRICE_NOTE + " Gemini AI Plus 6 个月兑换链接，免卡，24 小时保修。",
10, 3),
// 7. Capcut
new DemoProduct("Capcut", 7, "Capcut 7Days 1200 Credits", new BigDecimal("0.85"),
DeliveryType.AUTO_CARD, ProductForm.ACCOUNT, "Full warranty", "7 天",
WEBSITE_PRICE_NOTE + " CapCut Pro 7 天 1200 credits（Mail|Pass），演示卡密为 TEST-STUB 测试数据。",
4, 1),
new DemoProduct("Capcut", 7, "Capcut Pro 1 Month", new BigDecimal("2.64"),
DeliveryType.AUTO_CARD, ProductForm.ACCOUNT, "Full warranty", "1 个月",
WEBSITE_PRICE_NOTE + " CapCut Pro 个人账号 1 个月（29–30 天），演示卡密为 TEST-STUB 测试数据。",
10, 2),
// 8. Codex Api
new DemoProduct("Codex Api", 8, "API 10M Token Codex (1Day)", new BigDecimal("0.98"),
DeliveryType.AUTO_CARD, ProductForm.CDK, "Full warranty", "1 天",
WEBSITE_PRICE_NOTE + " Codex API 10M Token 1 天，CDK 兑换，演示卡密为 TEST-STUB 测试数据。",
10, 1),
new DemoProduct("Codex Api", 8, "VIP 3.10M Credit API Codex 1 Day", new BigDecimal("2.17"),
DeliveryType.AUTO_CARD, ProductForm.KEY, "Full warranty", "1 天",
WEBSITE_PRICE_NOTE + " Codex API 10M Credit 1 天，full warranty，Key 形态卡密自动发货，演示卡密为 TEST-STUB 测试数据。",
10, 2),
// 9. Cursor & Grok
new DemoProduct("Cursor & Grok", 9, "Grok API 10M Credit 3-day", new BigDecimal("2.74"),
DeliveryType.AUTO_CARD, ProductForm.CDK, "Full warranty", "3 天",
WEBSITE_PRICE_NOTE + " Grok API 10M Credit 3 天（grok-4.5/4.6/4.7），CDK 兑换为 Key，演示卡密为 TEST-STUB 测试数据。",
10, 1),
new DemoProduct("Cursor & Grok", 9, "API Cursor Pro 2600 Credit 1 Month", new BigDecimal("13.10"),
DeliveryType.AUTO_CARD, ProductForm.KEY, "Full warranty", "1 个月",
WEBSITE_PRICE_NOTE + " Cursor Pro API 2600 credits 1 个月，full warranty，演示卡密为 TEST-STUB 测试数据。",
3, 2),
// 10. Claude API
new DemoProduct("Claude API", 10, "API 10M Token Claude 1Day Warranty", new BigDecimal("1.04"),
DeliveryType.AUTO_CARD, ProductForm.CDK, "1-Day warranty", "1 天",
WEBSITE_PRICE_NOTE + " Claude API 10M Token 1 天，CDK 兑换（opus-4.6/4.7/4.8/5, sonnet-5），演示卡密为 TEST-STUB 测试数据。",
5, 1),
new DemoProduct("Claude API", 10, "100$ API Claude Credits 30D", new BigDecimal("2.22"),
DeliveryType.AUTO_CARD, ProductForm.KEY, "Full warranty", "30 天",
WEBSITE_PRICE_NOTE + " Claude API $100 额度 30 天，Key 形态卡密自动发货，演示卡密为 TEST-STUB 测试数据。",
4, 2),
// 11. Lovable
new DemoProduct("Lovable", 11, "Lovable Blank Account - No Creds", new BigDecimal("0.33"),
DeliveryType.AUTO_CARD, ProductForm.ACCOUNT, "No warranty", "长期",
WEBSITE_PRICE_NOTE + " Lovable 空白老号，无 credits（Mail:Pass:MailReaderURL），无保修，演示卡密为 TEST-STUB 测试数据。",
10, 1),
new DemoProduct("Lovable", 11, "Lovable Pro 30D warranty 10D", new BigDecimal("11.95"),
DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "10-Day warranty", "1 个月",
WEBSITE_PRICE_NOTE + " Lovable Pro 1 个月，105 credits（每日+5），30 天保修 10 天。注意：官网抓取时该商品已缺货，价格仅供参考。",
5, 2),
// 12. Muse Ai — 闪购广播价 $0.20（官网当前最低 $0.26，闪购价已过期）
new DemoProduct("Muse Ai", 12, "Muse AI Tokens（1B）", new BigDecimal("0.20"),
DeliveryType.AUTO_CARD, ProductForm.KEY, "1-Day warranty", "按量计费",
"Jk 闪购广播实测价 $0.20（2026-11-27 闪购：1B Tokens 一日保修；官网当前最低 $0.26，闪购价已过期）。"
+ "Muse AI 1B Tokens，1 天保修，演示卡密为 TEST-STUB 测试数据。",
10, 1),
new DemoProduct("Muse Ai", 12, "Muse AI Account —5 Billion Tokens", new BigDecimal("0.85"),
DeliveryType.AUTO_CARD, ProductForm.ACCOUNT, "No warranty", "按量计费",
WEBSITE_PRICE_NOTE + " Muse AI 账号 5B Tokens，演示卡密为 TEST-STUB 测试数据。",
10, 2),
new DemoProduct("Muse Ai", 12, "CDK MUSE TOKEN ON MAIL 1B", new BigDecimal("0.46"),
DeliveryType.AUTO_CARD, ProductForm.CDK, "Full warranty", "按量计费",
WEBSITE_PRICE_NOTE + " Muse AI 1B Token 兑换码（CDK，激活到自己账号），演示卡密为 TEST-STUB 测试数据。",
10, 3),
// 13. MS Office
new DemoProduct("MS Office", 13, "Microsoft Office 365 Plus 1 year", new BigDecimal("0.52"),
DeliveryType.AUTO_CARD, ProductForm.ACCOUNT, "1 month warranty", "1 年",
WEBSITE_PRICE_NOTE + " Microsoft Office 365 Plus 1 年（1 个月保证 + 11 个月赠送，5 台设备，Mail|Pass），演示卡密为 TEST-STUB 测试数据。",
10, 1),
new DemoProduct("MS Office", 13, "Microsoft Office 365 Plus 12M", new BigDecimal("0.65"),
DeliveryType.AUTO_CARD, ProductForm.ACCOUNT, "Full warranty", "12 个月",
WEBSITE_PRICE_NOTE + " Microsoft Office 365 Plus 12 个月，5 台设备，演示卡密为 TEST-STUB 测试数据。",
10, 2),
// 14. n8n — 该分类官网只标价未渲染商品卡片，价格未经卡片确认
new DemoProduct("n8n", 14, "n8n", new BigDecimal("9.10"),
DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "Full warranty", "长期",
WEBSITE_PRICE_NOTE + " n8n 自托管工作流（部署在店主自己的 EC2，unlimited workflows/executions，邮件邀请交付）。"
+ "注意：官网分类页未渲染出该商品卡片，价格取自分类别标价。",
1, 1),
// 15. Adobe
new DemoProduct("Adobe", 15, "Adobe Express Premium 12M Coupons", new BigDecimal("0.39"),
DeliveryType.AUTO_CARD, ProductForm.CDK, "Full warranty", "12 个月",
WEBSITE_PRICE_NOTE + " Adobe Express Premium 12 个月优惠券（无需支付方式），演示卡密为 TEST-STUB 测试数据。",
10, 1),
new DemoProduct("Adobe", 15, "Adobe All Apps 7 Days full warranty", new BigDecimal("6.48"),
DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "Full warranty", "7 天",
WEBSITE_PRICE_NOTE + " Adobe 全应用 7 天（团队添加，2 台设备），供应商代发。",
10, 2),
// 16. Elevenlabs
new DemoProduct("Elevenlabs", 16, "ElevenLabs Redeem 131K Credit", new BigDecimal("3.74"),
DeliveryType.AUTO_CARD, ProductForm.CDK, "Full warranty", "按量计费",
WEBSITE_PRICE_NOTE + " ElevenLabs 131K credits 兑换码，演示卡密为 TEST-STUB 测试数据。",
10, 1),
new DemoProduct("Elevenlabs", 16, "ElevenLabs Redeem 300K Credit", new BigDecimal("7.95"),
DeliveryType.AUTO_CARD, ProductForm.CDK, "Full warranty", "按量计费",
WEBSITE_PRICE_NOTE + " ElevenLabs 300K credits 兑换码，演示卡密为 TEST-STUB 测试数据。",
10, 2),
// 17. Courses & Education
new DemoProduct("Courses & Education", 17, "Udemy Personal Plan 1M", new BigDecimal("1.50"),
DeliveryType.AUTO_CARD, ProductForm.ACCOUNT, "Full warranty", "1 个月",
WEBSITE_PRICE_NOTE + " Udemy 个人计划 1 个月，全邮箱访问，演示卡密为 TEST-STUB 测试数据。",
10, 1),
new DemoProduct("Courses & Education", 17, "Coursera Premium 12 Months", new BigDecimal("2.74"),
DeliveryType.AUTO_CARD, ProductForm.ACCOUNT, "2-Day warranty", "12 个月",
WEBSITE_PRICE_NOTE + " Coursera Premium 12 个月（Org+，2 天保修，Mail|Pass|2FA），演示卡密为 TEST-STUB 测试数据。",
5, 2),
// 18. Duolingo
new DemoProduct("Duolingo", 18, "Duolingo Super 12M Coupons", new BigDecimal("0.39"),
DeliveryType.AUTO_CARD, ProductForm.CDK, "1-Day warranty", "12 个月",
WEBSITE_PRICE_NOTE + " Duolingo Super 12 个月优惠券（激活链接，地区不对需印度 VPN），演示卡密为 TEST-STUB 测试数据。",
10, 1),
new DemoProduct("Duolingo", 18, "Duolingo Super 3 Months full warranty", new BigDecimal("7.12"),
DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "Full warranty", "3 个月",
WEBSITE_PRICE_NOTE + " Duolingo Super 3 个月（官方账号升级），供应商代发。",
10, 2),
// 19. JetBrains
new DemoProduct("JetBrains", 19, "JetBrains Edu Pack 12m", new BigDecimal("3.27"),
DeliveryType.AUTO_CARD, ProductForm.ACCOUNT, "Full warranty", "12 个月",
WEBSITE_PRICE_NOTE + " JetBrains 学生包 1 年（18 个产品，过期约 2027-08），演示卡密为 TEST-STUB 测试数据。",
8, 1),
new DemoProduct("JetBrains", 19, "JetBrains Edu Pack 12M", new BigDecimal("3.59"),
DeliveryType.AUTO_CARD, ProductForm.ACCOUNT, "Full warranty", "12 个月",
WEBSITE_PRICE_NOTE + " JetBrains 学生包 1 年（另一变体），演示卡密为 TEST-STUB 测试数据。",
8, 2),
// 20. Notion
new DemoProduct("Notion", 20, "Notion Business 3M Coupon", new BigDecimal("0.72"),
DeliveryType.AUTO_CARD, ProductForm.CDK, "Full warranty", "3 个月",
WEBSITE_PRICE_NOTE + " Notion Business 3 个月官方 Coupon（自己账号上用），演示卡密为 TEST-STUB 测试数据。",
10, 1),
new DemoProduct("Notion", 20, "Notion Plus 12M", new BigDecimal("1.17"),
DeliveryType.AUTO_CARD, ProductForm.ACCOUNT, "Full warranty", "12 个月",
WEBSITE_PRICE_NOTE + " Notion Plus 教育版 12 个月（Mail/Hotmail|Pass，可改邮箱），演示卡密为 TEST-STUB 测试数据。",
10, 2),
// 21. Streaming
new DemoProduct("Streaming", 21, "Amazon Prime Video 1M", new BigDecimal("0.65"),
DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "Full warranty", "1 个月",
WEBSITE_PRICE_NOTE + " Amazon Prime Video 私人账号 1 个月，供应商代发。",
10, 1),
new DemoProduct("Streaming", 21, "Netflix 4K Premium 1 month Full Warranty [Slot]", new BigDecimal("3.77"),
DeliveryType.SUPPLIER, ProductForm.SLOT, "Full warranty", "1 个月",
WEBSITE_PRICE_NOTE + " Netflix 4K Premium 专属位 1 个月（25–30 天，Mail|Pass|Profile|PIN|OTP Link），供应商代发。",
10, 2),
// 22. VPN
new DemoProduct("VPN", 22, "Premium Rotating Proxy 2GB", new BigDecimal("0.52"),
DeliveryType.AUTO_CARD, ProductForm.KEY, "Full warranty", "按量计费",
WEBSITE_PRICE_NOTE + " 高级轮换代理 2GB（HTTP/SOCKS5，600 线程，支持国家定向），演示卡密为 TEST-STUB 测试数据。",
10, 1),
new DemoProduct("VPN", 22, "Surfshark VPN 2M (CDK)", new BigDecimal("0.72"),
DeliveryType.AUTO_CARD, ProductForm.CDK, "Full warranty", "2 个月",
WEBSITE_PRICE_NOTE + " Surfshark VPN 2 个月兑换码（任意设备），演示卡密为 TEST-STUB 测试数据。",
3, 2),
new DemoProduct("VPN", 22, "Nord VPN 3M Accounts", new BigDecimal("4.23"),
DeliveryType.AUTO_CARD, ProductForm.ACCOUNT, "Full warranty", "3 个月",
WEBSITE_PRICE_NOTE + " NordVPN 账号 3 个月（高速），演示卡密为 TEST-STUB 测试数据。",
10, 3),
// 23. iLovePdf
new DemoProduct("iLovePdf", 23, "iLovePdf Premium 1 Yr", new BigDecimal("0.85"),
DeliveryType.AUTO_CARD, ProductForm.ACCOUNT, "Full warranty", "1 年",
WEBSITE_PRICE_NOTE + " iLovePdf Premium 1 年（Mail:Pass，2000 AI Credits），演示卡密为 TEST-STUB 测试数据。",
10, 1),
new DemoProduct("iLovePdf", 23, "iLovePdf Premium 1Yr", new BigDecimal("0.98"),
DeliveryType.AUTO_CARD, ProductForm.ACCOUNT, "Full warranty", "1 年",
WEBSITE_PRICE_NOTE + " iLovePdf Premium 1 年（Mail|Pass|2FA，2000 AI Credits），演示卡密为 TEST-STUB 测试数据。",
10, 2),
// 24. KLING
new DemoProduct("KLING", 24, "Kling Standard 700-1000 Credits 1M", new BigDecimal("5.87"),
DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "Full warranty", "1 个月",
WEBSITE_PRICE_NOTE + " Kling Standard 700–1000 credits 1 个月，供应商代发。",
8, 1),
new DemoProduct("KLING", 24, "Kling Standard 1000-1300 credit 30 days", new BigDecimal("15.21"),
DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "Full warranty", "30 天",
WEBSITE_PRICE_NOTE + " Kling Standard 1000–1300 credits 30 天（预提供账号，30 分钟内发货），供应商代发。",
2, 2),
// 25. Music
new DemoProduct("Music", 25, "Apple Music Premium Individual (up to 6 months)", new BigDecimal("0.26"),
DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "Full warranty", "最长 6 个月",
WEBSITE_PRICE_NOTE + " Apple Music Premium 个人订阅，最长 6 个月（仅印度区 Apple ID），供应商代发。",
10, 1),
new DemoProduct("Music", 25, "Spotify premium 1M FW", new BigDecimal("2.24"),
DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "Full warranty", "1 个月",
WEBSITE_PRICE_NOTE + " Spotify Premium 1 个月（首月勿改名字/头像，禁改邮箱），供应商代发。",
10, 2),
// 26. Phone Numbers
new DemoProduct("Phone Numbers", 26, "[CDK] Rent Codex/GPT OTP Number for 30 Days", new BigDecimal("0.65"),
DeliveryType.AUTO_CARD, ProductForm.CDK, "24H warranty", "30 天",
WEBSITE_PRICE_NOTE + " 租号收 OTP（Codex/GPT）30 天，每链接 1 个码，号只用一次，演示卡密为 TEST-STUB 测试数据。",
10, 1),
new DemoProduct("Phone Numbers", 26, "[CDK] Rent Telegram OTP Number 30 Days", new BigDecimal("1.50"),
DeliveryType.AUTO_CARD, ProductForm.CDK, "24H warranty", "30 天",
WEBSITE_PRICE_NOTE + " 租号收 OTP（Telegram）30 天，24 小时保修，演示卡密为 TEST-STUB 测试数据。",
10, 2),
// 27. Higgsfield Ai
new DemoProduct("Higgsfield Ai", 27, "Higgsfield Genjutsu 30-day limit", new BigDecimal("1.56"),
DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "24H warranty", "30 天",
WEBSITE_PRICE_NOTE + " Higgsfield Genjutsu 30 天额度（免费套餐，720p 30s/条，约 20 分钟渲染），供应商代发。",
10, 1),
new DemoProduct("Higgsfield Ai", 27, "Higgsfield Genjutsu 30-day limit (480-720p)", new BigDecimal("2.66"),
DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "24H warranty", "30 天",
WEBSITE_PRICE_NOTE + " Higgsfield Genjutsu 30 天额度（另一变体，480–720p），供应商代发。",
10, 2)
);
}
