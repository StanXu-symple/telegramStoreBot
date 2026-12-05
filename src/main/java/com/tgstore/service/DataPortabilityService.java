package com.tgstore.service;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.SchemaMigrationConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.Announcement;
import com.tgstore.model.entity.CardKey;
import com.tgstore.model.entity.Category;
import com.tgstore.model.entity.Product;
import com.tgstore.model.entity.ProductDetail;
import com.tgstore.model.enums.AnnouncementType;
import com.tgstore.model.enums.CardDispatchMode;
import com.tgstore.model.enums.CardKeyStatus;
import com.tgstore.model.enums.DeliveryType;
import com.tgstore.model.enums.ProductForm;
import com.tgstore.repository.AnnouncementRepository;
import com.tgstore.repository.CardKeyRepository;
import com.tgstore.repository.CategoryRepository;
import com.tgstore.repository.ProductDetailRepository;
import com.tgstore.repository.ProductRepository;
import jakarta.persistence.EntityManager;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * 管理端数据无损导入导出（迁移与灾备恢复）核心服务。
 * <p>覆盖 {@code /admin/categories}、{@code /admin/products}、{@code /admin/announcements} 三大模块：
 * <ul>
 *   <li>导出为带模块签名与协议版本的 UTF-8 格式化 JSON 文件，完整保留主键 ID、关联分类 ID、图标、
 *       Typora / Markdown 原文、扩展规格（发货形态/时长/保修）、未售可用卡密池及原始创建/更新/推送时间；</li>
 *   <li>导入时绕过 JPA {@code @GeneratedValue(IDENTITY)} 对显式主键的剥离限制，通过 SQLite
 *       {@code INSERT ... ON CONFLICT(id) DO UPDATE} 原封不动保留原始主键 ID，并在事务末尾自动对齐
 *       {@code sqlite_sequence} 自增水位，确保重新部署恢复后继续新增记录绝不发生主键冲突。</li>
 * </ul>
 * </p>
 */
@Service
public class DataPortabilityService {

    private static final DateTimeFormatter ISO_FMT = DateTimeFormatter.ISO_LOCAL_DATE_TIME;
    private static final DateTimeFormatter FILE_TS_FMT =
            DateTimeFormatter.ofPattern(AdminViewConstants.BACKUP_FILENAME_TIME_PATTERN);
    private static final String SORT_FIELD_ID = "id";

    private static final String SQL_UPSERT_CATEGORY = """
            INSERT INTO category (id, name, icon, description, sort_order, enabled, created_at, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                name = excluded.name,
                icon = excluded.icon,
                description = excluded.description,
                sort_order = excluded.sort_order,
                enabled = excluded.enabled,
                created_at = excluded.created_at,
                updated_at = excluded.updated_at
            """;

    private static final String SQL_UPSERT_PRODUCT = """
            INSERT INTO product (
                id, category_id, name, short_name, icon, description, price, delivery_type,
                manual_stock, min_quantity, max_quantity, sort_order, enabled, created_at, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                category_id = excluded.category_id,
                name = excluded.name,
                short_name = excluded.short_name,
                icon = excluded.icon,
                description = excluded.description,
                price = excluded.price,
                delivery_type = excluded.delivery_type,
                manual_stock = excluded.manual_stock,
                min_quantity = excluded.min_quantity,
                max_quantity = excluded.max_quantity,
                sort_order = excluded.sort_order,
                enabled = excluded.enabled,
                created_at = excluded.created_at,
                updated_at = excluded.updated_at
            """;

    private static final String SQL_UPSERT_PRODUCT_DETAIL = """
            INSERT INTO product_detail (
                product_id, form, warranty, duration, card_dispatch_mode, delivery_message, created_at, updated_at
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(product_id) DO UPDATE SET
                form = excluded.form,
                warranty = excluded.warranty,
                duration = excluded.duration,
                card_dispatch_mode = excluded.card_dispatch_mode,
                delivery_message = excluded.delivery_message,
                created_at = excluded.created_at,
                updated_at = excluded.updated_at
            """;

    private static final String SQL_DELETE_PRODUCT_DETAIL =
            "DELETE FROM product_detail WHERE product_id = ?";

    private static final String SQL_UPSERT_ANNOUNCEMENT = """
            INSERT INTO announcement (id, type, title, content, enabled, created_at, published_at)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
                type = excluded.type,
                title = excluded.title,
                content = excluded.content,
                enabled = excluded.enabled,
                created_at = excluded.created_at,
                published_at = excluded.published_at
            """;

    private static final String SQL_INSERT_CARD_WITH_ID = """
            INSERT INTO card_key (id, product_id, card_content, note, status, order_id, created_at, sold_at)
            VALUES (?, ?, ?, ?, 'AVAILABLE', NULL, ?, NULL)
            """;

    private static final String SQL_INSERT_CARD_AUTO_ID = """
            INSERT INTO card_key (product_id, card_content, note, status, order_id, created_at, sold_at)
            VALUES (?, ?, ?, 'AVAILABLE', NULL, ?, NULL)
            """;

    private static final String SQL_UPDATE_AVAILABLE_CARD = """
            UPDATE card_key SET product_id = ?, card_content = ?, note = ?, created_at = ?
            WHERE id = ? AND status = 'AVAILABLE'
            """;

    private static final String SQL_SELECT_CARD_BY_ID =
            "SELECT product_id, status, card_content FROM card_key WHERE id = ?";

    private static final String SQL_COUNT_AVAILABLE_CARD_CONTENT =
            "SELECT COUNT(*) FROM card_key WHERE product_id = ? AND status = 'AVAILABLE' AND card_content = ?";

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final ProductDetailRepository productDetailRepository;
    private final CardKeyRepository cardKeyRepository;
    private final AnnouncementRepository announcementRepository;
    private final JdbcTemplate jdbcTemplate;
    private final EntityManager entityManager;
    private final ObjectMapper backupMapper;

    public DataPortabilityService(CategoryRepository categoryRepository,
                                  ProductRepository productRepository,
                                  ProductDetailRepository productDetailRepository,
                                  CardKeyRepository cardKeyRepository,
                                  AnnouncementRepository announcementRepository,
                                  JdbcTemplate jdbcTemplate,
                                  EntityManager entityManager,
                                  ObjectMapper objectMapper) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.productDetailRepository = productDetailRepository;
        this.cardKeyRepository = cardKeyRepository;
        this.announcementRepository = announcementRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.entityManager = entityManager;
        this.backupMapper = objectMapper.copy()
                .enable(SerializationFeature.INDENT_OUTPUT)
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }

    /**
     * 生成带当前导出时间戳的标准备份下载文件名。
     *
     * @param prefix 文件名前缀（如 {@code categories-backup-}）
     * @return 完整文件名（如 {@code categories-backup-20261205-183000.json}）
     */
    public String buildBackupFilename(String prefix) {
        return prefix + LocalDateTime.now().format(FILE_TS_FMT) + AdminViewConstants.BACKUP_FILE_JSON_EXT;
    }

    // ==================== 1. 商品分类导出与原主键导入 ====================

    /**
     * 导出全部商品分类为 UTF-8 JSON 字节流（按主键 ID 升序排列，保留全部原始字段与时间戳）。
     *
     * @return JSON 字节数组
     */
    public byte[] exportCategoriesJson() {
        List<Category> all = categoryRepository.findAll(Sort.by(Sort.Direction.ASC, SORT_FIELD_ID));
        List<CategoryBackupItem> items = new ArrayList<>(all.size());
        for (Category c : all) {
            items.add(new CategoryBackupItem(
                    c.getId(),
                    c.getName(),
                    c.getIcon(),
                    c.getDescription(),
                    c.getSortOrder(),
                    c.getEnabled(),
                    formatIso(c.getCreatedAt()),
                    formatIso(c.getUpdatedAt())
            ));
        }
        return writePayloadBytes(AdminViewConstants.BACKUP_MODULE_CATEGORIES, items);
    }

    /**
     * 从上传的备份 JSON 文件无损导入商品分类（沿用原主键 ID，存在同 ID 时原地更新，不破坏外键关联）。
     *
     * @param file 上传的 JSON 备份文件
     * @return 导入统计结果
     */
    @Transactional
    public ImportResult importCategories(MultipartFile file) {
        BackupPayload<CategoryBackupItem> payload = readAndValidatePayload(
                file,
                AdminViewConstants.BACKUP_MODULE_CATEGORIES,
                MessageConstants.MODULE_LABEL_CATEGORIES,
                new TypeReference<>() {
                });
        List<CategoryBackupItem> items = payload.items();
        if (items.isEmpty()) {
            return new ImportResult(0, 0, 0, 0);
        }

        // 先全量校验输入合法性与文件内主键唯一性，避免半途报错留下脏数据
        Set<Long> seenIds = new HashSet<>();
        LocalDateTime fallbackNow = LocalDateTime.now();
        for (CategoryBackupItem item : items) {
            validatePrimaryKey(item == null ? null : item.id(), seenIds);
            if (item.name() == null || item.name().isBlank()) {
                throw new IllegalArgumentException(MessageConstants.ERR_CATEGORY_NAME_REQUIRED);
            }
            if (item.icon() != null && item.icon().trim().length() > AdminViewConstants.MAX_PRODUCT_ICON_LENGTH) {
                throw new IllegalArgumentException(MessageConstants.ERR_CATEGORY_ICON_TOO_LONG);
            }
            parseIsoOrFallback(item.createdAt(), fallbackNow);
            parseIsoOrFallback(item.updatedAt(), fallbackNow);
        }

        Set<Long> existingIds = loadExistingIds(SchemaMigrationConstants.TABLE_CATEGORY);
        int inserted = 0;
        int updated = 0;

        for (CategoryBackupItem item : items) {
            String createdIso = formatIso(parseIsoOrFallback(item.createdAt(), fallbackNow));
            String updatedIso = formatIso(parseIsoOrFallback(item.updatedAt(), fallbackNow));
            String normalizedIcon = (item.icon() == null || item.icon().isBlank()) ? null : item.icon().trim();
            String exactDesc = item.description() == null ? SettingKeyConstants.EMPTY : item.description();
            int sortOrder = item.sortOrder() == null ? 0 : item.sortOrder();
            int enabledInt = Boolean.FALSE.equals(item.enabled()) ? 0 : 1;

            jdbcTemplate.update(SQL_UPSERT_CATEGORY,
                    item.id(),
                    item.name(),
                    normalizedIcon,
                    exactDesc,
                    sortOrder,
                    enabledInt,
                    createdIso,
                    updatedIso);

            if (existingIds.contains(item.id())) {
                updated++;
            } else {
                inserted++;
                existingIds.add(item.id());
            }
        }

        syncSqliteSequence(SchemaMigrationConstants.TABLE_CATEGORY);
        entityManager.clear();
        return new ImportResult(items.size(), inserted, updated, 0);
    }

    // ==================== 2. 商品、扩展规格与可用卡密导出及原主键导入 ====================

    /**
     * 导出全部商品（含一对一扩展规格 {@code product_detail} 与未售可用卡密池 {@code card_key}）为 UTF-8 JSON 字节流。
     *
     * @return JSON 字节数组
     */
    public byte[] exportProductsJson() {
        List<Product> all = productRepository.findAll(Sort.by(Sort.Direction.ASC, SORT_FIELD_ID));
        Map<Long, ProductDetail> detailMap = new HashMap<>();
        for (ProductDetail d : productDetailRepository.findAll()) {
            detailMap.put(d.getProductId(), d);
        }

        List<ProductBackupItem> items = new ArrayList<>(all.size());
        for (Product p : all) {
            ProductDetail d = detailMap.get(p.getId());
            ProductDetailBackupItem detailDto = d == null ? null : new ProductDetailBackupItem(
                    d.getForm() != null ? d.getForm().name() : null,
                    d.getWarranty(),
                    d.getDuration(),
                    d.getEffectiveCardDispatchMode().name(),
                    d.getDeliveryMessage(),
                    formatIso(d.getCreatedAt()),
                    formatIso(d.getUpdatedAt())
            );

            List<CardKeyBackupItem> availableCards = cardKeyRepository.findByProductIdOrderByIdDesc(p.getId())
                    .stream()
                    .filter(ck -> ck.getStatus() == CardKeyStatus.AVAILABLE)
                    .sorted(Comparator.comparing(CardKey::getId))
                    .map(ck -> new CardKeyBackupItem(
                            ck.getId(),
                            ck.getCardContent(),
                            ck.getNote(),
                            formatIso(ck.getCreatedAt())
                    ))
                    .toList();

            items.add(new ProductBackupItem(
                    p.getId(),
                    p.getCategoryId(),
                    p.getName(),
                    p.getShortName(),
                    p.getIcon(),
                    p.getDescription(),
                    p.getPrice(),
                    p.getDeliveryType() != null ? p.getDeliveryType().name() : DeliveryType.AUTO_CARD.name(),
                    p.getManualStock(),
                    p.getMinQuantity(),
                    p.getMaxQuantity(),
                    p.getSortOrder(),
                    p.getEnabled(),
                    formatIso(p.getCreatedAt()),
                    formatIso(p.getUpdatedAt()),
                    detailDto,
                    availableCards
            ));
        }
        return writePayloadBytes(AdminViewConstants.BACKUP_MODULE_PRODUCTS, items);
    }

    /**
     * 从上传的备份 JSON 文件无损导入商品、扩展规格及未售可用卡密（严格校验分类外键并沿用原商品主键 ID）。
     *
     * @param file 上传的 JSON 备份文件
     * @return 导入统计结果
     */
    @Transactional
    public ImportResult importProducts(MultipartFile file) {
        BackupPayload<ProductBackupItem> payload = readAndValidatePayload(
                file,
                AdminViewConstants.BACKUP_MODULE_PRODUCTS,
                MessageConstants.MODULE_LABEL_PRODUCTS,
                new TypeReference<>() {
                });
        List<ProductBackupItem> items = payload.items();
        if (items.isEmpty()) {
            return new ImportResult(0, 0, 0, 0);
        }

        Set<Long> seenProdIds = new HashSet<>();
        Set<Long> seenCardIds = new HashSet<>();
        Set<Long> requiredCategoryIds = new TreeSet<>();
        LocalDateTime fallbackNow = LocalDateTime.now();

        for (ProductBackupItem item : items) {
            validatePrimaryKey(item == null ? null : item.id(), seenProdIds);
            if (item.categoryId() == null || item.categoryId() <= 0) {
                throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_CATEGORY_INVALID);
            }
            requiredCategoryIds.add(item.categoryId());
            if (item.name() == null || item.name().isBlank()) {
                throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_NAME_REQUIRED);
            }
            if (item.shortName() != null && item.shortName().trim().length() > AdminViewConstants.MAX_PRODUCT_SHORT_NAME_LENGTH) {
                throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_SHORT_NAME_TOO_LONG);
            }
            if (item.price() == null || item.price().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_PRICE_INVALID);
            }
            if (item.icon() != null && item.icon().trim().length() > AdminViewConstants.MAX_PRODUCT_ICON_LENGTH) {
                throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_ICON_TOO_LONG);
            }
            if (item.description() != null
                    && item.description().length() > AdminViewConstants.PRODUCT_DESCRIPTION_MAX_LENGTH) {
                throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_DESCRIPTION_TOO_LONG);
            }
            parseProductDeliveryType(item.deliveryType());
            parseIsoOrFallback(item.createdAt(), fallbackNow);
            parseIsoOrFallback(item.updatedAt(), fallbackNow);

            if (item.detail() != null) {
                parseProductForm(item.detail().form());
                parseCardDispatchMode(item.detail().cardDispatchMode());
                if (item.detail().deliveryMessage() != null
                        && item.detail().deliveryMessage().length() > AdminViewConstants.PRODUCT_DELIVERY_MESSAGE_MAX_LENGTH) {
                    throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_DELIVERY_MESSAGE_TOO_LONG);
                }
                parseIsoOrFallback(item.detail().createdAt(), fallbackNow);
                parseIsoOrFallback(item.detail().updatedAt(), fallbackNow);
            }
            if (item.availableCards() != null) {
                for (CardKeyBackupItem card : item.availableCards()) {
                    if (card == null || card.cardContent() == null || card.cardContent().isBlank()) {
                        continue;
                    }
                    if (card.id() != null && card.id() > 0 && !seenCardIds.add(card.id())) {
                        throw new IllegalArgumentException(MessageConstants.ERR_IMPORT_DUPLICATE_ID_PREFIX + card.id());
                    }
                    parseIsoOrFallback(card.createdAt(), fallbackNow);
                }
            }
        }

        // 前置校验外键完整性：若关联的分类 ID 尚未导入，明确提示先导入分类备份文件
        Set<Long> existingCategoryIds = loadExistingIds(SchemaMigrationConstants.TABLE_CATEGORY);
        Set<Long> missingCategoryIds = new TreeSet<>(requiredCategoryIds);
        missingCategoryIds.removeAll(existingCategoryIds);
        if (!missingCategoryIds.isEmpty()) {
            throw new IllegalStateException(String.format(
                    MessageConstants.ERR_IMPORT_MISSING_CATEGORIES_FMT, missingCategoryIds));
        }

        Set<Long> existingProductIds = loadExistingIds(SchemaMigrationConstants.TABLE_PRODUCT);
        int inserted = 0;
        int updated = 0;
        int restoredCards = 0;

        for (ProductBackupItem item : items) {
            DeliveryType deliveryType = parseProductDeliveryType(item.deliveryType());
            String normalizedShortName = (item.shortName() == null || item.shortName().isBlank())
                    ? null : item.shortName().trim();
            String normalizedIcon = (item.icon() == null || item.icon().isBlank()) ? null : item.icon().trim();
            String exactDesc = item.description() == null ? SettingKeyConstants.EMPTY : item.description();
            int manualStock = (item.manualStock() == null || item.manualStock() < 0) ? 0 : item.manualStock();
            int minQty = (item.minQuantity() == null || item.minQuantity() < 1) ? 1 : item.minQuantity();
            int maxQty = (item.maxQuantity() == null || item.maxQuantity() < minQty)
                    ? Math.max(minQty, OrderConstants.DEFAULT_MAX_QUANTITY) : item.maxQuantity();
            int sortOrder = item.sortOrder() == null ? 0 : item.sortOrder();
            int enabledInt = Boolean.FALSE.equals(item.enabled()) ? 0 : 1;
            String createdIso = formatIso(parseIsoOrFallback(item.createdAt(), fallbackNow));
            String updatedIso = formatIso(parseIsoOrFallback(item.updatedAt(), fallbackNow));

            jdbcTemplate.update(SQL_UPSERT_PRODUCT,
                    item.id(),
                    item.categoryId(),
                    item.name(),
                    normalizedShortName,
                    normalizedIcon,
                    exactDesc,
                    item.price(),
                    deliveryType.name(),
                    manualStock,
                    minQty,
                    maxQty,
                    sortOrder,
                    enabledInt,
                    createdIso,
                    updatedIso);

            if (existingProductIds.contains(item.id())) {
                updated++;
            } else {
                inserted++;
                existingProductIds.add(item.id());
            }

            // 原样恢复或清理一对一扩展规格表 product_detail
            if (item.detail() != null) {
                ProductDetailBackupItem d = item.detail();
                ProductForm form = parseProductForm(d.form());
                CardDispatchMode dispatchMode = parseCardDispatchMode(d.cardDispatchMode());
                String detailCreatedIso = formatIso(parseIsoOrFallback(d.createdAt(), fallbackNow));
                String detailUpdatedIso = formatIso(parseIsoOrFallback(d.updatedAt(), fallbackNow));
                jdbcTemplate.update(SQL_UPSERT_PRODUCT_DETAIL,
                        item.id(),
                        form != null ? form.name() : null,
                        d.warranty(),
                        d.duration(),
                        dispatchMode.name(),
                        d.deliveryMessage(),
                        detailCreatedIso,
                        detailUpdatedIso);
            } else {
                jdbcTemplate.update(SQL_DELETE_PRODUCT_DETAIL, item.id());
            }

            // 原样恢复未售可用卡密（既保留空库恢复时的原始卡密 ID，又防止重复导入产生双倍库存或篡改已售订单卡密）
            if (item.availableCards() != null) {
                for (CardKeyBackupItem card : item.availableCards()) {
                    if (card == null || card.cardContent() == null || card.cardContent().isBlank()) {
                        continue;
                    }
                    String cardCreatedIso = formatIso(parseIsoOrFallback(card.createdAt(), fallbackNow));
                    if (restoreSingleAvailableCard(item.id(), card, cardCreatedIso)) {
                        restoredCards++;
                    }
                }
            }
        }

        syncSqliteSequence(SchemaMigrationConstants.TABLE_PRODUCT);
        syncSqliteSequence(SchemaMigrationConstants.TABLE_CARD_KEY);
        entityManager.clear();
        return new ImportResult(items.size(), inserted, updated, restoredCards);
    }

    // ==================== 3. 商城公告导出与原主键导入 ====================

    /**
     * 导出全部商城公告为 UTF-8 JSON 字节流（按主键 ID 升序排列，保留原始创建时间与广播推送时间）。
     *
     * @return JSON 字节数组
     */
    public byte[] exportAnnouncementsJson() {
        List<Announcement> all = announcementRepository.findAll(Sort.by(Sort.Direction.ASC, SORT_FIELD_ID));
        List<AnnouncementBackupItem> items = new ArrayList<>(all.size());
        for (Announcement a : all) {
            items.add(new AnnouncementBackupItem(
                    a.getId(),
                    a.getType() != null ? a.getType().name() : AnnouncementType.GENERAL.name(),
                    a.getTitle(),
                    a.getContent(),
                    a.getEnabled(),
                    formatIso(a.getCreatedAt()),
                    formatIso(a.getPublishedAt())
            ));
        }
        return writePayloadBytes(AdminViewConstants.BACKUP_MODULE_ANNOUNCEMENTS, items);
    }

    /**
     * 从上传的备份 JSON 文件无损导入商城公告（沿用原主键 ID 与推送状态，不主动触发机器人广播）。
     *
     * @param file 上传的 JSON 备份文件
     * @return 导入统计结果
     */
    @Transactional
    public ImportResult importAnnouncements(MultipartFile file) {
        BackupPayload<AnnouncementBackupItem> payload = readAndValidatePayload(
                file,
                AdminViewConstants.BACKUP_MODULE_ANNOUNCEMENTS,
                MessageConstants.MODULE_LABEL_ANNOUNCEMENTS,
                new TypeReference<>() {
                });
        List<AnnouncementBackupItem> items = payload.items();
        if (items.isEmpty()) {
            return new ImportResult(0, 0, 0, 0);
        }

        Set<Long> seenIds = new HashSet<>();
        LocalDateTime fallbackNow = LocalDateTime.now();
        for (AnnouncementBackupItem item : items) {
            validatePrimaryKey(item == null ? null : item.id(), seenIds);
            parseAnnouncementType(item.type());
            if (item.title() == null || item.title().isBlank()
                    || item.content() == null || item.content().isBlank()) {
                throw new IllegalArgumentException(MessageConstants.ERR_ANNOUNCEMENT_REQUIRED);
            }
            if (item.content().length() > AdminViewConstants.ANNOUNCEMENT_CONTENT_MAX_LENGTH) {
                throw new IllegalArgumentException(MessageConstants.ERR_ANNOUNCEMENT_CONTENT_TOO_LONG);
            }
            parseIsoOrFallback(item.createdAt(), fallbackNow);
            if (item.publishedAt() != null && !item.publishedAt().isBlank()) {
                parseIsoStrict(item.publishedAt());
            }
        }

        Set<Long> existingIds = loadExistingIds(SchemaMigrationConstants.TABLE_ANNOUNCEMENT);
        int inserted = 0;
        int updated = 0;

        for (AnnouncementBackupItem item : items) {
            AnnouncementType type = parseAnnouncementType(item.type());
            int enabledInt = Boolean.FALSE.equals(item.enabled()) ? 0 : 1;
            String createdIso = formatIso(parseIsoOrFallback(item.createdAt(), fallbackNow));
            String publishedIso = (item.publishedAt() == null || item.publishedAt().isBlank())
                    ? null
                    : formatIso(parseIsoStrict(item.publishedAt()));

            jdbcTemplate.update(SQL_UPSERT_ANNOUNCEMENT,
                    item.id(),
                    type.name(),
                    item.title(),
                    item.content(),
                    enabledInt,
                    createdIso,
                    publishedIso);

            if (existingIds.contains(item.id())) {
                updated++;
            } else {
                inserted++;
                existingIds.add(item.id());
            }
        }

        syncSqliteSequence(SchemaMigrationConstants.TABLE_ANNOUNCEMENT);
        entityManager.clear();
        return new ImportResult(items.size(), inserted, updated, 0);
    }

    // ==================== 内部校验与 SQLite 序列同步辅助方法 ====================

    private boolean restoreSingleAvailableCard(Long productId, CardKeyBackupItem card, String createdIso) {
        String content = card.cardContent();
        String note = (card.note() == null || card.note().isBlank()) ? null : card.note().trim();
        if (card.id() != null && card.id() > 0) {
            List<ExistingCardRow> existing = jdbcTemplate.query(
                    SQL_SELECT_CARD_BY_ID,
                    (rs, rowNum) -> new ExistingCardRow(
                            rs.getLong(1),
                            rs.getString(2),
                            rs.getString(3)),
                    card.id());
            if (existing.isEmpty()) {
                jdbcTemplate.update(SQL_INSERT_CARD_WITH_ID, card.id(), productId, content, note, createdIso);
                return true;
            }
            ExistingCardRow row = existing.get(0);
            if (CardKeyStatus.AVAILABLE.name().equals(row.status())) {
                jdbcTemplate.update(SQL_UPDATE_AVAILABLE_CARD, productId, content, note, createdIso, card.id());
                return true;
            }
            // 若该卡密在当前活跃库中正属于同商品且已被售出/预占，绝不回滚其已售状态或重复入库
            if (productId.equals(row.productId()) && content.equals(row.cardContent())) {
                return false;
            }
        }

        Integer dupCount = jdbcTemplate.queryForObject(
                SQL_COUNT_AVAILABLE_CARD_CONTENT, Integer.class, productId, content);
        if (dupCount != null && dupCount > 0) {
            return false;
        }
        jdbcTemplate.update(SQL_INSERT_CARD_AUTO_ID, productId, content, note, createdIso);
        return true;
    }

    private <T> byte[] writePayloadBytes(String module, List<T> items) {
        BackupPayload<T> payload = new BackupPayload<>(
                AdminViewConstants.BACKUP_SCHEMA_VERSION,
                module,
                formatIso(LocalDateTime.now()),
                items.size(),
                items
        );
        try {
            return backupMapper.writeValueAsBytes(payload);
        } catch (IOException e) {
            throw new IllegalStateException("导出 JSON 序列化失败", e);
        }
    }

    private <T> BackupPayload<T> readAndValidatePayload(MultipartFile file,
                                                        String expectedModule,
                                                        String expectedLabel,
                                                        TypeReference<BackupPayload<T>> typeRef) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException(MessageConstants.ERR_IMPORT_FILE_EMPTY);
        }
        if (file.getSize() > AdminViewConstants.MAX_IMPORT_FILE_BYTES) {
            throw new IllegalArgumentException(MessageConstants.ERR_IMPORT_FILE_TOO_LARGE);
        }
        BackupPayload<T> payload;
        try {
            payload = backupMapper.readValue(file.getBytes(), typeRef);
        } catch (IOException e) {
            throw new IllegalArgumentException(MessageConstants.ERR_IMPORT_JSON_INVALID);
        }
        if (payload == null || payload.items() == null) {
            throw new IllegalArgumentException(MessageConstants.ERR_IMPORT_JSON_INVALID);
        }
        String actualModule = payload.module() == null ? SettingKeyConstants.EMPTY : payload.module().trim();
        if (!expectedModule.equalsIgnoreCase(actualModule)) {
            throw new IllegalArgumentException(String.format(
                    MessageConstants.ERR_IMPORT_MODULE_MISMATCH_FMT,
                    expectedLabel,
                    actualModule.isEmpty() ? "unknown" : actualModule));
        }
        return payload;
    }

    private void validatePrimaryKey(Long id, Set<Long> seenIds) {
        if (id == null || id <= 0) {
            throw new IllegalArgumentException(MessageConstants.ERR_IMPORT_ID_INVALID);
        }
        if (!seenIds.add(id)) {
            throw new IllegalArgumentException(MessageConstants.ERR_IMPORT_DUPLICATE_ID_PREFIX + id);
        }
    }

    private DeliveryType parseProductDeliveryType(String raw) {
        if (raw == null || raw.isBlank()) {
            return DeliveryType.AUTO_CARD;
        }
        try {
            DeliveryType dt = DeliveryType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
            if (dt == DeliveryType.BALANCE_TOPUP) {
                throw new IllegalArgumentException(MessageConstants.ERR_IMPORT_DELIVERY_TYPE_INVALID_PREFIX + raw);
            }
            return dt;
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(MessageConstants.ERR_IMPORT_DELIVERY_TYPE_INVALID_PREFIX + raw);
        }
    }

    private ProductForm parseProductForm(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return ProductForm.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(MessageConstants.ERR_IMPORT_PRODUCT_FORM_INVALID_PREFIX + raw);
        }
    }

    private CardDispatchMode parseCardDispatchMode(String raw) {
        if (raw == null || raw.isBlank()) {
            return CardDispatchMode.FIFO;
        }
        try {
            return CardDispatchMode.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(MessageConstants.ERR_IMPORT_DISPATCH_MODE_INVALID_PREFIX + raw);
        }
    }

    private AnnouncementType parseAnnouncementType(String raw) {
        if (raw == null || raw.isBlank()) {
            return AnnouncementType.GENERAL;
        }
        try {
            return AnnouncementType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(MessageConstants.ERR_IMPORT_ANNOUNCEMENT_TYPE_INVALID_PREFIX + raw);
        }
    }

    private Set<Long> loadExistingIds(String trustedTableName) {
        List<Long> ids = jdbcTemplate.query(
                "SELECT id FROM " + trustedTableName,
                (rs, rowNum) -> rs.getLong(1));
        return new HashSet<>(ids);
    }

    /**
     * 将 SQLite {@code sqlite_sequence} 表的自增游标对齐至不低于当前表最大主键，
     * 确保显式指定主键导入后，后续通过页面新建的数据不会与已恢复的主键发生碰撞。
     */
    private void syncSqliteSequence(String trustedTableName) {
        Long maxId = jdbcTemplate.queryForObject("SELECT MAX(id) FROM " + trustedTableName, Long.class);
        if (maxId == null || maxId <= 0) {
            return;
        }
        jdbcTemplate.update(
                "UPDATE " + SchemaMigrationConstants.TABLE_SQLITE_SEQUENCE
                        + " SET seq = ? WHERE name = ? AND seq < ?",
                maxId, trustedTableName, maxId);
        Integer exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM " + SchemaMigrationConstants.TABLE_SQLITE_SEQUENCE + " WHERE name = ?",
                Integer.class, trustedTableName);
        if (exists != null && exists == 0) {
            jdbcTemplate.update(
                    "INSERT INTO " + SchemaMigrationConstants.TABLE_SQLITE_SEQUENCE + " (name, seq) VALUES (?, ?)",
                    trustedTableName, maxId);
        }
    }

    private String formatIso(LocalDateTime time) {
        return time == null ? null : time.format(ISO_FMT);
    }

    private LocalDateTime parseIsoOrFallback(String raw, LocalDateTime fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        return parseIsoStrict(raw);
    }

    private LocalDateTime parseIsoStrict(String raw) {
        try {
            return LocalDateTime.parse(raw.trim().replace(' ', 'T'), ISO_FMT);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(MessageConstants.ERR_IMPORT_JSON_INVALID);
        }
    }

    private record ExistingCardRow(Long productId, String status, String cardContent) {
    }

    // ==================== 备份导入导出 JSON 数据传输记录 ====================

    /**
     * 通用备份文件顶层信封结构。
     *
     * @param schemaVersion 备份结构协议版本号
     * @param module        模块标识（categories / products / announcements）
     * @param exportedAt    导出时间（ISO-8601）
     * @param count         导出条目总数
     * @param items         具体业务条目列表
     * @param <T>           条目类型
     */
    public record BackupPayload<T>(
            int schemaVersion,
            String module,
            String exportedAt,
            int count,
            List<T> items
    ) {
    }

    /**
     * 商品分类备份条目。
     */
    public record CategoryBackupItem(
            Long id,
            String name,
            String icon,
            String description,
            Integer sortOrder,
            Boolean enabled,
            String createdAt,
            String updatedAt
    ) {
    }

    /**
     * 商品一对一扩展规格与发货设置备份条目。
     */
    public record ProductDetailBackupItem(
            String form,
            String warranty,
            String duration,
            String cardDispatchMode,
            String deliveryMessage,
            String createdAt,
            String updatedAt
    ) {
    }

    /**
     * 商品未售可用卡密备份条目。
     */
    public record CardKeyBackupItem(
            Long id,
            String cardContent,
            String note,
            String createdAt
    ) {
    }

    /**
     * 商品完整备份条目（含主表字段、一对一扩展规格及可用卡密池）。
     */
    public record ProductBackupItem(
            Long id,
            Long categoryId,
            String name,
            String shortName,
            String icon,
            String description,
            @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal price,
            String deliveryType,
            Integer manualStock,
            Integer minQuantity,
            Integer maxQuantity,
            Integer sortOrder,
            Boolean enabled,
            String createdAt,
            String updatedAt,
            ProductDetailBackupItem detail,
            List<CardKeyBackupItem> availableCards
    ) {
    }

    /**
     * 商城公告备份条目。
     */
    public record AnnouncementBackupItem(
            Long id,
            String type,
            String title,
            String content,
            Boolean enabled,
            String createdAt,
            String publishedAt
    ) {
    }

    /**
     * 备份导入结果统计摘要。
     *
     * @param totalCount        本次处理的备份条目总数
     * @param insertedCount     新插入的主记录条数
     * @param updatedCount      沿用原主键原地更新的主记录条数
     * @param restoredCardCount 同步恢复的未售可用卡密条数
     */
    public record ImportResult(
            int totalCount,
            int insertedCount,
            int updatedCount,
            int restoredCardCount
    ) {
    }
}
