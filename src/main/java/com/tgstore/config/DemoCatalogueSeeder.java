package com.tgstore.config;

import com.tgstore.model.entity.Announcement;
import com.tgstore.model.entity.Category;
import com.tgstore.model.entity.Product;
import com.tgstore.model.enums.AnnouncementType;
import com.tgstore.model.enums.DeliveryType;
import com.tgstore.model.enums.ProductForm;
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
 * 写入演示分类与商品，生产环境缺省不做任何事。即使开启，也只在商品目录
 * 为空时播种一次；目录已有商品时直接跳过（幂等），绝不覆盖已有数据。</p>
 *
 * <p>数据来源：Jk Digital 商品池（见 jk-digital-feature-map.md §4.2–§4.4）。
 * 其中 ChatGPT Plus K12 $10.99 与 Muse AI 1B Tokens $0.20 为 Jk 公告中
 * 验证过的价格，其余价格均为明确标注的演示价，上线前必须在管理后台
 * 改为真实价格与真实库存。所有演示卡密内容均以 {@code TEST-STUB-} 开头，
 * 不是真实可用的账号 / CDK / Key，下单测试后请在后台删除。</p>
 *
 * <p>注意：关闭该开关不会删除已播种的演示数据；如需清理，请在管理后台
 * 删除演示商品与公告。</p>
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

    private static final String DEMO_PRICE_NOTE = "[演示数据] Demo price — 上线前请在管理后台改为真实价格与真实库存。";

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
     * 播种演示目录。目录已有商品时跳过并返回 0（幂等）。
     *
     * @return 本次新建的商品数量；已播种过时返回 0
     */
    @Transactional
    public int seed() {
        long existing = productRepository.count();
        if (existing > 0) {
            log.info("Demo catalogue seeding skipped: catalogue already contains {} product(s).", existing);
            return 0;
        }
        int created = 0;
        for (DemoProduct spec : CATALOGUE) {
            Category category = findOrCreateCategory(spec.categoryName(), spec.categorySort());
            Product product = productService.saveProduct(
                    null, category.getId(), spec.name(), spec.description(),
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
        seedAnnouncement();
        log.info("Demo catalogue seeded: {} demo product(s) created (USD prices; demo data only, not real stock).", created);
        return created;
    }

    private Category findOrCreateCategory(String name, int sortOrder) {
        for (Category category : productService.listAllCategories()) {
            if (name.equals(category.getName())) {
                return category;
            }
        }
        return productService.saveCategory(null, name, "演示目录分类（Jk Digital 商品池）", sortOrder, true);
    }

    private void seedAnnouncement() {
        boolean exists = announcementRepository.findAllByOrderByCreatedAtDesc().stream()
                .anyMatch(a -> DEMO_ANNOUNCEMENT_TITLE.equals(a.getTitle()));
        if (exists) {
            return;
        }
        Announcement announcement = new Announcement();
        announcement.setType(AnnouncementType.NEW);
        announcement.setTitle(DEMO_ANNOUNCEMENT_TITLE);
        announcement.setContent("演示目录已上架：ChatGPT、Gemini、Claude API、Muse AI、VPN、Netflix、Spotify、"
                + "Office 365、Canva 等演示商品（USD 演示价）。所有卡密均为 TEST-STUB 测试数据，"
                + "不是真实可用的账号 / CDK / Key；上线前请在管理后台改为真实价格、真实库存并删除演示公告。");
        announcement.setEnabled(true);
        announcement.setCreatedAt(LocalDateTime.now());
        announcementRepository.save(announcement);
    }

    /**
     * 演示商品规格：分类、名称、USD 价格、发货方式、发货形态、保修、时长、描述、库存。
     * <p>价格说明：ChatGPT Plus K12 $10.99 与 Muse AI 1B Tokens $0.20 取自 Jk 公告实测价；
     * 其余均为演示价（见 {@link #DEMO_PRICE_NOTE}）。</p>
     */
    private record DemoProduct(String categoryName, int categorySort, String name, BigDecimal price,
                               DeliveryType deliveryType, ProductForm form, String warranty,
                               String duration, String description, int stock, int sortOrder) {
    }

    private static final List<DemoProduct> CATALOGUE = List.of(
            // AI 会员
            new DemoProduct("AI 会员", 1, "ChatGPT Plus K12（2 年）", new BigDecimal("10.99"),
                    DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "Full warranty", "2 年",
                    "Jk 实测价 $10.99。ChatGPT Plus 账号（K12 2 年），供应商代发，含邮箱 + 密码 + 2FA。",
                    2, 1),
            new DemoProduct("AI 会员", 1, "ChatGPT Go（1 个月）", new BigDecimal("7.99"),
                    DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "Full warranty", "1 个月",
                    DEMO_PRICE_NOTE + " ChatGPT Go 账号 1 个月，供应商代发，含邮箱 + 密码 + 2FA。",
                    10, 2),
            new DemoProduct("AI 会员", 1, "Gemini Plus（6 个月，免卡兑换）", new BigDecimal("9.99"),
                    DeliveryType.SUPPLIER, ProductForm.LINK, "Full warranty", "6 个月",
                    DEMO_PRICE_NOTE + " Gemini Plus 6 个月兑换链接，无需绑定银行卡，按条链接计库存。",
                    20, 3),
            new DemoProduct("AI 会员", 1, "Gemini Pro 学生版 CDK（12 个月）", new BigDecimal("12.99"),
                    DeliveryType.AUTO_CARD, ProductForm.CDK, "Full warranty", "12 个月",
                    DEMO_PRICE_NOTE + " Gemini Pro 学生版 12 个月 CDK，卡密自动发货，演示卡密为 TEST-STUB 测试数据。",
                    5, 4),
            // AI API 积分
            new DemoProduct("AI API 积分", 2, "Claude API 积分（10M）", new BigDecimal("4.99"),
                    DeliveryType.AUTO_CARD, ProductForm.KEY, "No warranty", "按量计费",
                    DEMO_PRICE_NOTE + " Claude API 积分 10M，Key 形态卡密自动发货，演示卡密为 TEST-STUB 测试数据。",
                    10, 1),
            new DemoProduct("AI API 积分", 2, "Muse AI Tokens（1B）", new BigDecimal("0.20"),
                    DeliveryType.AUTO_CARD, ProductForm.KEY, "1-Day warranty", "按量计费",
                    "Jk 闪购实测价 $0.20。Muse AI 1B Tokens，1 天保修，演示卡密为 TEST-STUB 测试数据。",
                    10, 2),
            // VPN
            new DemoProduct("VPN", 3, "Surfshark VPN 私人账号（2 个月）", new BigDecimal("5.99"),
                    DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "Full warranty", "2 个月",
                    DEMO_PRICE_NOTE + " Surfshark VPN 私人账号 2 个月，供应商代发。",
                    5, 1),
            new DemoProduct("VPN", 3, "NordVPN 账号（3 个月）", new BigDecimal("7.99"),
                    DeliveryType.SUPPLIER, ProductForm.LINK, "Full warranty", "3 个月",
                    DEMO_PRICE_NOTE + " NordVPN 3 个月账号/链接，供应商代发。",
                    5, 2),
            // 影音娱乐
            new DemoProduct("影音娱乐", 4, "Netflix Premium 4K Slot（1 个月）", new BigDecimal("4.99"),
                    DeliveryType.SUPPLIER, ProductForm.SLOT, "Full warranty", "1 个月",
                    DEMO_PRICE_NOTE + " Netflix Premium 4K 专属位 1 个月，Slot 形态，供应商代发。",
                    10, 1),
            new DemoProduct("影音娱乐", 4, "Spotify Premium（1 个月）", new BigDecimal("3.99"),
                    DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "Full warranty", "1 个月",
                    DEMO_PRICE_NOTE + " Spotify Premium 账号 1 个月，供应商代发。",
                    10, 2),
            new DemoProduct("影音娱乐", 4, "YouTube Premium（1 个月）", new BigDecimal("3.49"),
                    DeliveryType.SUPPLIER, ProductForm.SLOT, "Full warranty", "1 个月",
                    DEMO_PRICE_NOTE + " YouTube Premium 专属位 1 个月，Slot 形态，供应商代发。",
                    8, 3),
            new DemoProduct("影音娱乐", 4, "Duolingo Super（1 个月）", new BigDecimal("4.49"),
                    DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "Full warranty", "1 个月",
                    DEMO_PRICE_NOTE + " Duolingo Super 账号 1 个月，供应商代发。",
                    8, 4),
            // 办公设计
            new DemoProduct("办公设计", 5, "Microsoft Office 365（1 年）", new BigDecimal("9.99"),
                    DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "Full warranty", "1 年",
                    DEMO_PRICE_NOTE + " Microsoft Office 365 账号 1 年（Admin / Family），供应商代发。",
                    10, 1),
            new DemoProduct("办公设计", 5, "Canva Pro Edu（3 年）", new BigDecimal("6.99"),
                    DeliveryType.SUPPLIER, ProductForm.SLOT, "Full warranty", "3 年",
                    DEMO_PRICE_NOTE + " Canva Pro Edu 专属位 3 年，Slot 形态，供应商代发。",
                    10, 2),
            new DemoProduct("办公设计", 5, "Adobe 全家桶 Slot（1 个月）", new BigDecimal("8.99"),
                    DeliveryType.SUPPLIER, ProductForm.SLOT, "Full warranty", "1 个月",
                    DEMO_PRICE_NOTE + " Adobe 全家桶专属位 1 个月，Slot 形态，供应商代发。",
                    6, 3),
            new DemoProduct("办公设计", 5, "Cursor Pro（1 个月）", new BigDecimal("9.99"),
                    DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "Full warranty", "1 个月",
                    DEMO_PRICE_NOTE + " Cursor Pro 账号 1 个月，供应商代发。",
                    8, 4),
            new DemoProduct("办公设计", 5, "Notion Plus（1 个月）", new BigDecimal("4.99"),
                    DeliveryType.SUPPLIER, ProductForm.ACCOUNT, "Full warranty", "1 个月",
                    DEMO_PRICE_NOTE + " Notion Plus 账号 1 个月，供应商代发。",
                    8, 5)
    );
}
