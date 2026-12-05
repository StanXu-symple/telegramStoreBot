package com.tgstore.service;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.CardKey;
import com.tgstore.model.entity.Category;
import com.tgstore.model.entity.Product;
import com.tgstore.model.entity.ProductDetail;
import com.tgstore.model.enums.CardBatchAction;
import com.tgstore.model.enums.CardDispatchMode;
import com.tgstore.model.enums.CardExportPostAction;
import com.tgstore.model.enums.CardKeyStatus;
import com.tgstore.model.enums.DeliveryType;
import com.tgstore.model.enums.ProductForm;
import com.tgstore.repository.CardKeyRepository;
import com.tgstore.repository.CategoryRepository;
import com.tgstore.repository.ProductDetailRepository;
import com.tgstore.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 商品分类、商品目录与自动发货卡密池管理服务。
 */
@Service
public class ProductService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final CardKeyRepository cardKeyRepository;
    private final ProductDetailRepository productDetailRepository;

    public ProductService(CategoryRepository categoryRepository,
                          ProductRepository productRepository,
                          CardKeyRepository cardKeyRepository,
                          ProductDetailRepository productDetailRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
        this.cardKeyRepository = cardKeyRepository;
        this.productDetailRepository = productDetailRepository;
    }

    /**
     * 查询全部分类（按排序权重升序）。
     *
     * @return 分类列表
     */
    public List<Category> listAllCategories() {
        return categoryRepository.findAllByOrderBySortOrderAscIdAsc();
    }

    /**
     * 按关键词与启用状态组合筛选商品分类（管理后台列表页查询使用）。
     *
     * @param keyword 可选关键词（模糊匹配分类名称与描述，忽略大小写）
     * @param enabled 可选启用状态筛选（为空表示不限）
     * @return 符合条件的分类列表（保持原排序权重升序）
     */
    public List<Category> searchCategories(String keyword, Boolean enabled) {
        String normalized = normalizeKeyword(keyword);
        List<Category> result = new ArrayList<>();
        for (Category category : listAllCategories()) {
            if (enabled != null && Boolean.TRUE.equals(category.getEnabled()) != enabled) {
                continue;
            }
            if (normalized != null
                    && !containsIgnoreCase(category.getName(), normalized)
                    && !containsIgnoreCase(category.getDescription(), normalized)) {
                continue;
            }
            result.add(category);
        }
        return result;
    }

    /**
     * 统计各分类当前关联的商品数量（单次查询聚合，避免分类列表 N+1 查询）。
     *
     * @return 分类 ID -> 关联商品数量映射
     */
    public Map<Long, Long> getCategoryProductCountMap() {
        Map<Long, Long> countMap = new HashMap<>();
        for (Product product : listAllProducts()) {
            if (product.getCategoryId() != null) {
                countMap.merge(product.getCategoryId(), 1L, Long::sum);
            }
        }
        return countMap;
    }

    /**
     * 查询面向机器人端展示的已启用分类。
     *
     * @return 已启用分类列表
     */
    public List<Category> listEnabledCategories() {
        return categoryRepository.findByEnabledTrueOrderBySortOrderAscIdAsc();
    }

    /**
     * 按 ID 查询单个分类。
     *
     * @param id 分类 ID
     * @return 分类实体
     */
    public Category getCategory(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(MessageConstants.ERR_CATEGORY_NOT_FOUND + id));
    }

    /**
     * 新增或更新商品分类（兼容未传图标的调用：新建默认空图标，编辑保留原图标）。
     *
     * @param id          分类 ID（为空表示新增）
     * @param name        分类名称
     * @param description 分类描述
     * @param sortOrder   排序权重
     * @param enabled     是否启用
     * @return 保存后的分类实体
     */
    @Transactional
    public Category saveCategory(Long id, String name, String description, Integer sortOrder, boolean enabled) {
        String preservedIcon = id != null ? getCategory(id).getIcon() : null;
        return saveCategory(id, name, preservedIcon, description, sortOrder, enabled);
    }

    /**
     * 新增或更新商品分类（支持指定多元化分类图标）。
     *
     * @param id          分类 ID（为空表示新增）
     * @param name        分类名称
     * @param icon        分类图标（可选 Emoji，空白表示使用默认图标 📁）
     * @param description 分类描述
     * @param sortOrder   排序权重
     * @param enabled     是否启用
     * @return 保存后的分类实体
     */
    @Transactional
    public Category saveCategory(Long id,
                                 String name,
                                 String icon,
                                 String description,
                                 Integer sortOrder,
                                 boolean enabled) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(MessageConstants.ERR_CATEGORY_NAME_REQUIRED);
        }
        String normalizedIcon = normalizeIcon(icon, MessageConstants.ERR_CATEGORY_ICON_TOO_LONG);
        LocalDateTime now = LocalDateTime.now();
        Category category = id != null ? getCategory(id) : new Category();
        if (category.getCreatedAt() == null) {
            category.setCreatedAt(now);
        }
        category.setName(name.trim());
        category.setIcon(normalizedIcon);
        category.setDescription(description == null ? SettingKeyConstants.EMPTY : description.trim());
        category.setSortOrder(sortOrder == null ? 0 : sortOrder);
        category.setEnabled(enabled);
        category.setUpdatedAt(now);
        return categoryRepository.save(category);
    }

    /**
     * 删除无关联商品的分类。
     *
     * @param id 分类 ID
     */
    @Transactional
    public void deleteCategory(Long id) {
        if (productRepository.countByCategoryId(id) > 0) {
            throw new IllegalStateException(MessageConstants.ERR_CATEGORY_HAS_PRODUCTS);
        }
        categoryRepository.deleteById(id);
    }

    /**
     * 查询全部商品（后台管理使用）。
     *
     * @return 商品列表
     */
    public List<Product> listAllProducts() {
        return productRepository.findAllByOrderBySortOrderAscIdAsc();
    }

    /**
     * 按关键词、分类、发货方式与上架状态组合筛选商品（兼容历史筛选调用）。
     *
     * @param keyword      可选关键词（模糊匹配商品名称、描述及扩展规格中的形态/时长/保修/发货留言）
     * @param categoryId   可选分类 ID（为空表示全部分类）
     * @param deliveryType 可选发货方式（为空表示全部方式）
     * @param enabled      可选上架状态（为空表示全部状态）
     * @return 符合条件的商品列表（保持原排序权重升序）
     */
    public List<Product> searchProducts(String keyword,
                                        Long categoryId,
                                        DeliveryType deliveryType,
                                        Boolean enabled) {
        return searchProducts(keyword, categoryId, deliveryType, null, enabled);
    }

    /**
     * 按关键词、分类、发货方式、自动出卡顺序与上架状态组合筛选商品（管理后台列表页查询使用）。
     *
     * @param keyword          可选关键词（模糊匹配商品名称、描述及扩展规格中的形态/时长/保修/发货留言）
     * @param categoryId       可选分类 ID（为空表示全部分类）
     * @param deliveryType     可选发货方式（为空表示全部方式）
     * @param cardDispatchMode 可选自动出卡顺序（为空表示全部顺序）
     * @param enabled          可选上架状态（为空表示全部状态）
     * @return 符合条件的商品列表（保持原排序权重升序）
     */
    public List<Product> searchProducts(String keyword,
                                        Long categoryId,
                                        DeliveryType deliveryType,
                                        CardDispatchMode cardDispatchMode,
                                        Boolean enabled) {
        List<Product> allProducts = listAllProducts();
        String normalized = normalizeKeyword(keyword);
        // 仅在输入关键词或按出卡顺序筛选时批量预取扩展规格，避免非必要查询
        Map<Long, ProductDetail> detailMap = (normalized != null || cardDispatchMode != null)
                ? getProductDetailMap(allProducts) : Map.of();

        List<Product> result = new ArrayList<>();
        for (Product product : allProducts) {
            if (categoryId != null && !categoryId.equals(product.getCategoryId())) {
                continue;
            }
            if (deliveryType != null && deliveryType != product.getDeliveryType()) {
                continue;
            }
            if (enabled != null && Boolean.TRUE.equals(product.getEnabled()) != enabled) {
                continue;
            }
            ProductDetail detail = detailMap.get(product.getId());
            if (cardDispatchMode != null) {
                CardDispatchMode effectiveMode = detail != null
                        ? detail.getEffectiveCardDispatchMode()
                        : CardDispatchMode.FIFO;
                if (effectiveMode != cardDispatchMode) {
                    continue;
                }
            }
            if (normalized != null && !matchesProductKeyword(product, detail, normalized)) {
                continue;
            }
            result.add(product);
        }
        return result;
    }

    /**
     * 批量加载指定商品集合的扩展信息映射（单次查询，供后台表格展示与弹框回填使用）。
     *
     * @param products 商品列表
     * @return 商品 ID -> 扩展信息映射
     */
    public Map<Long, ProductDetail> getProductDetailMap(List<Product> products) {
        if (products == null || products.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = new ArrayList<>(products.size());
        for (Product product : products) {
            if (product.getId() != null) {
                ids.add(product.getId());
            }
        }
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, ProductDetail> detailMap = new HashMap<>();
        for (ProductDetail detail : productDetailRepository.findAllById(ids)) {
            detailMap.put(detail.getProductId(), detail);
        }
        return detailMap;
    }

    /**
     * 批量提取指定商品集合的无 Markdown 语法纯文本摘要映射（供管理后台商品列表干净预览）。
     *
     * @param products 商品列表
     * @return 商品 ID -> 纯文本摘要映射
     */
    public Map<Long, String> getProductSummaryMap(List<Product> products) {
        if (products == null || products.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> summaryMap = new HashMap<>();
        for (Product product : products) {
            if (product.getId() != null) {
                summaryMap.put(product.getId(), TelegramTextUtil.extractPlainSummary(
                        product.getDescription(), AdminViewConstants.PRODUCT_SUMMARY_MAX_LENGTH));
            }
        }
        return summaryMap;
    }

    /**
     * 查询指定分类下已上架商品（机器人端使用）。
     *
     * @param categoryId 分类 ID
     * @return 在售商品列表
     */
    public List<Product> listEnabledProductsByCategory(Long categoryId) {
        return productRepository.findByCategoryIdAndEnabledTrueOrderBySortOrderAscIdAsc(categoryId);
    }

    /**
     * 按 ID 查询商品。
     *
     * @param id 商品 ID
     * @return 商品实体
     */
    public Product getProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(MessageConstants.ERR_PRODUCT_NOT_FOUND + id));
    }

    /**
     * 新增或更新商品信息（兼容未传简称与图标的调用：新建默认空，编辑保留既有简称与图标）。
     */
    @Transactional
    public Product saveProduct(Long id,
                               Long categoryId,
                               String name,
                               String description,
                               BigDecimal price,
                               DeliveryType deliveryType,
                               Integer manualStock,
                               Integer minQuantity,
                               Integer maxQuantity,
                               Integer sortOrder,
                               boolean enabled) {
        Product existing = id != null ? getProduct(id) : null;
        String preservedShortName = existing != null ? existing.getShortName() : null;
        String preservedIcon = existing != null ? existing.getIcon() : null;
        return saveProduct(id, categoryId, name, preservedShortName, preservedIcon, description, price, deliveryType,
                manualStock, minQuantity, maxQuantity, sortOrder, enabled);
    }

    /**
     * 新增或更新商品信息（兼容未传商品简称的调用：新建默认空，编辑保留既有简称）。
     */
    @Transactional
    public Product saveProduct(Long id,
                               Long categoryId,
                               String name,
                               String icon,
                               String description,
                               BigDecimal price,
                               DeliveryType deliveryType,
                               Integer manualStock,
                               Integer minQuantity,
                               Integer maxQuantity,
                               Integer sortOrder,
                               boolean enabled) {
        String preservedShortName = id != null ? getProduct(id).getShortName() : null;
        return saveProduct(id, categoryId, name, preservedShortName, icon, description, price, deliveryType,
                manualStock, minQuantity, maxQuantity, sortOrder, enabled);
    }

    /**
     * 新增或更新商品信息（支持指定商品简称与多元化商品图标）。
     *
     * @param id           商品 ID（为空表示新增）
     * @param categoryId   所属分类 ID
     * @param name         商品完整名称
     * @param shortName    商品简称（可选，用于前台商城金属卡面主标题展示，空白表示使用商品名称）
     * @param icon         商品图标（可选 Emoji，空白表示使用默认图标 📦）
     * @param description  商品描述
     * @param price        商品单价
     * @param deliveryType 发货方式
     * @param manualStock  人工发货库存
     * @param minQuantity  单次最小购买量
     * @param maxQuantity  单次最大购买量
     * @param sortOrder    排序权重
     * @param enabled      是否上架
     * @return 保存后的商品实体
     */
    @Transactional
    public Product saveProduct(Long id,
                               Long categoryId,
                               String name,
                               String shortName,
                               String icon,
                               String description,
                               BigDecimal price,
                               DeliveryType deliveryType,
                               Integer manualStock,
                               Integer minQuantity,
                               Integer maxQuantity,
                               Integer sortOrder,
                               boolean enabled) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_NAME_REQUIRED);
        }
        if (categoryId == null || !categoryRepository.existsById(categoryId)) {
            throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_CATEGORY_INVALID);
        }
        if (price == null || price.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_PRICE_INVALID);
        }
        String normalizedShortName = normalizeShortName(shortName);
        String normalizedIcon = normalizeIcon(icon, MessageConstants.ERR_PRODUCT_ICON_TOO_LONG);
        // 供应商代发与人工发货共用人工库存计数；其余情况一律按卡密自动发货处理
        DeliveryType actualType = (deliveryType == DeliveryType.MANUAL || deliveryType == DeliveryType.SUPPLIER)
                ? deliveryType : DeliveryType.AUTO_CARD;
        int minQ = (minQuantity == null || minQuantity < 1) ? 1 : minQuantity;
        int maxQ = (maxQuantity == null || maxQuantity < minQ)
                ? Math.max(minQ, OrderConstants.DEFAULT_MAX_QUANTITY) : maxQuantity;

        LocalDateTime now = LocalDateTime.now();
        Product product = id != null ? getProduct(id) : new Product();
        if (product.getCreatedAt() == null) {
            product.setCreatedAt(now);
        }
        String normalizedDesc = normalizeDescription(description);
        product.setCategoryId(categoryId);
        product.setName(name.trim());
        product.setShortName(normalizedShortName);
        product.setIcon(normalizedIcon);
        product.setDescription(normalizedDesc);
        product.setPrice(price);
        product.setDeliveryType(actualType);
        product.setManualStock(manualStock == null || manualStock < 0 ? 0 : manualStock);
        product.setMinQuantity(minQ);
        product.setMaxQuantity(maxQ);
        product.setSortOrder(sortOrder == null ? 0 : sortOrder);
        product.setEnabled(enabled);
        product.setUpdatedAt(now);
        return productRepository.save(product);
    }

    /**
     * 切换商品上下架状态。
     *
     * @param id 商品 ID
     */
    @Transactional
    public void toggleProductEnabled(Long id) {
        Product product = getProduct(id);
        product.setEnabled(!Boolean.TRUE.equals(product.getEnabled()));
        product.setUpdatedAt(LocalDateTime.now());
        productRepository.save(product);
    }

    /**
     * 计算商品当前实时可售库存。
     *
     * @param product 商品实体
     * @return 自动发货商品返回可用卡密数量，人工发货商品返回 manualStock
     */
    public int getAvailableStock(Product product) {
        if (product.getDeliveryType() == DeliveryType.AUTO_CARD) {
            return (int) cardKeyRepository.countByProductIdAndStatus(product.getId(), CardKeyStatus.AVAILABLE);
        }
        return product.getManualStock() == null ? 0 : product.getManualStock();
    }

    /**
     * 批量汇总商品 ID 到实时库存的映射。
     *
     * @param products 商品列表
     * @return 商品 ID -> 可用库存映射
     */
    public Map<Long, Integer> getAvailableStockMap(List<Product> products) {
        Map<Long, Integer> stockMap = new HashMap<>();
        for (Product product : products) {
            stockMap.put(product.getId(), getAvailableStock(product));
        }
        return stockMap;
    }

    /**
     * 查找库存低于等于阈值的已上架商品列表。
     *
     * @param threshold 低库存告警阈值
     * @return 低库存商品列表
     */
    public List<Product> findLowStockProducts(int threshold) {
        List<Product> result = new ArrayList<>();
        for (Product product : listAllProducts()) {
            if (Boolean.TRUE.equals(product.getEnabled()) && getAvailableStock(product) <= threshold) {
                result.add(product);
            }
        }
        return result;
    }

    /**
     * 查询商品关联的全部卡密记录。
     *
     * @param productId 商品 ID
     * @return 卡密列表（按入库倒序）
     */
    public List<CardKey> listCardsByProduct(Long productId) {
        return cardKeyRepository.findByProductIdOrderByIdDesc(productId);
    }

    /**
     * 按行批量导入卡密至商品卡密池（兼容旧调用：无备注、不去重），自动忽略空白行。
     *
     * @param productId 商品 ID
     * @param rawLines  多行原始卡密文本
     * @return 实际导入条数
     */
    @Transactional
    public int importCards(Long productId, String rawLines) {
        return importCards(productId, rawLines, null, false).importedCount();
    }

    /**
     * 按行批量导入卡密至商品卡密池（支持备注信息与重复卡密过滤，参考 acg-faka 添加卡密逻辑）。
     *
     * @param productId   商品 ID
     * @param rawLines    多行原始卡密文本（每行一条，空行自动忽略）
     * @param note        可选批次备注信息
     * @param deduplicate 是否自动过滤本次粘贴重复行及该商品未售池（可用/锁定/预占）中已存在的相同卡密
     * @return 导入统计结果（实际入库条数与被过滤重复条数）
     */
    @Transactional
    public CardImportResult importCards(Long productId, String rawLines, String note, boolean deduplicate) {
        Product product = getProduct(productId);
        if (rawLines == null || rawLines.isBlank()) {
            return new CardImportResult(0, 0);
        }
        String normalizedNote = normalizeCardNote(note);
        Set<String> existingSecrets = new HashSet<>();
        if (deduplicate) {
            // 收集当前商品未售出（可用、锁定、预占）的卡密集合，防止同一张卡重复入库引发一卡多卖
            for (CardKey ck : cardKeyRepository.findByProductIdOrderByIdDesc(product.getId())) {
                if (ck.getStatus() != CardKeyStatus.SOLD && ck.getCardContent() != null) {
                    existingSecrets.add(ck.getCardContent().trim());
                }
            }
        }

        String[] lines = rawLines.split(OrderConstants.LINE_SPLIT_REGEX);
        LocalDateTime now = LocalDateTime.now();
        int imported = 0;
        int duplicated = 0;
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            if (trimmed.length() > AdminViewConstants.CARD_CONTENT_MAX_LENGTH) {
                throw new IllegalArgumentException(MessageConstants.ERR_CARD_CONTENT_TOO_LONG);
            }
            if (deduplicate && !existingSecrets.add(trimmed)) {
                duplicated++;
                continue;
            }
            CardKey card = new CardKey();
            card.setProductId(product.getId());
            card.setCardContent(trimmed);
            card.setNote(normalizedNote);
            card.setStatus(CardKeyStatus.AVAILABLE);
            card.setCreatedAt(now);
            cardKeyRepository.save(card);
            imported++;
        }
        return new CardImportResult(imported, duplicated);
    }

    /**
     * 查询商品扩展信息（发货形态、保修、时长、自动出卡顺序与发货留言），未填写时返回 null。
     *
     * @param productId 商品 ID
     * @return 商品扩展信息或 null
     */
    public ProductDetail getProductDetail(Long productId) {
        return productDetailRepository.findById(productId).orElse(null);
    }

    /**
     * 保存商品扩展信息（兼容未传发货设置的旧调用：保留既有出卡顺序与发货留言）。
     *
     * @param productId 商品 ID
     * @param form      发货形态
     * @param warranty  保修说明
     * @param duration  时长说明
     * @return 保存后的扩展信息
     */
    @Transactional
    public ProductDetail saveProductDetail(Long productId, ProductForm form, String warranty, String duration) {
        ProductDetail existing = productDetailRepository.findById(productId).orElse(null);
        CardDispatchMode preservedMode = existing != null ? existing.getEffectiveCardDispatchMode() : CardDispatchMode.FIFO;
        String preservedMsg = existing != null ? existing.getDeliveryMessage() : null;
        return saveProductDetail(productId, form, warranty, duration, preservedMode, preservedMsg);
    }

    /**
     * 保存商品完整扩展规格与「发货设置」配置（发货形态、保修、时长、自动出卡顺序与发货留言）。
     *
     * @param productId        商品 ID
     * @param form             发货形态
     * @param warranty         保修说明
     * @param duration         时长说明
     * @param cardDispatchMode 自动出卡顺序（为空时默认 FIFO 旧卡先发）
     * @param deliveryMessage  发货留言说明
     * @return 保存后的扩展信息
     */
    @Transactional
    public ProductDetail saveProductDetail(Long productId,
                                           ProductForm form,
                                           String warranty,
                                           String duration,
                                           CardDispatchMode cardDispatchMode,
                                           String deliveryMessage) {
        String normalizedDeliveryMsg = normalizeDeliveryMessage(deliveryMessage);
        LocalDateTime now = LocalDateTime.now();
        ProductDetail detail = productDetailRepository.findById(productId).orElseGet(ProductDetail::new);
        if (detail.getCreatedAt() == null) {
            detail.setProductId(productId);
            detail.setCreatedAt(now);
        }
        detail.setForm(form);
        detail.setWarranty(warranty == null ? null : warranty.trim());
        detail.setDuration(duration == null ? null : duration.trim());
        detail.setCardDispatchMode(cardDispatchMode != null ? cardDispatchMode : CardDispatchMode.FIFO);
        detail.setDeliveryMessage(normalizedDeliveryMsg);
        detail.setUpdatedAt(now);
        return productDetailRepository.save(detail);
    }

    /**
     * 按主键查询单条卡密。
     *
     * @param cardId 卡密 ID
     * @return 卡密实体
     */
    public CardKey getCard(Long cardId) {
        return cardKeyRepository.findById(cardId)
                .orElseThrow(() -> new IllegalArgumentException(MessageConstants.ERR_CARD_NOT_FOUND));
    }

    /**
     * 编辑未售卡密（允许修改所属商品、卡密内容与备注信息；仅支持可用或已锁定状态）。
     *
     * @param cardId      卡密主键 ID
     * @param productId   所属商品 ID
     * @param cardContent 新卡密内容
     * @param note        新备注信息
     * @return 更新后的卡密实体
     */
    @Transactional
    public CardKey editCard(Long cardId, Long productId, String cardContent, String note) {
        CardKey card = getCard(cardId);
        if (card.getStatus() != CardKeyStatus.AVAILABLE && card.getStatus() != CardKeyStatus.LOCKED) {
            throw new IllegalStateException(MessageConstants.ERR_CARD_CANNOT_EDIT);
        }
        Product product = getProduct(productId);
        if (cardContent == null || cardContent.isBlank()) {
            throw new IllegalArgumentException(MessageConstants.ERR_CARD_CONTENT_REQUIRED);
        }
        String trimmedContent = cardContent.trim();
        if (trimmedContent.length() > AdminViewConstants.CARD_CONTENT_MAX_LENGTH) {
            throw new IllegalArgumentException(MessageConstants.ERR_CARD_CONTENT_TOO_LONG);
        }
        card.setProductId(product.getId());
        card.setCardContent(trimmedContent);
        card.setNote(normalizeCardNote(note));
        return cardKeyRepository.save(card);
    }

    /**
     * 锁定单条可用卡密（冻结后不再参与前台与机器人自动发货）。
     *
     * @param cardId 卡密 ID
     * @return 锁定后的卡密实体
     */
    @Transactional
    public CardKey lockCard(Long cardId) {
        CardKey card = getCard(cardId);
        if (card.getStatus() != CardKeyStatus.AVAILABLE) {
            throw new IllegalStateException(MessageConstants.ERR_CARD_CANNOT_LOCK);
        }
        card.setStatus(CardKeyStatus.LOCKED);
        return cardKeyRepository.save(card);
    }

    /**
     * 解锁单条已锁定卡密，恢复为可用状态。
     *
     * @param cardId 卡密 ID
     * @return 解锁后的卡密实体
     */
    @Transactional
    public CardKey unlockCard(Long cardId) {
        CardKey card = getCard(cardId);
        if (card.getStatus() != CardKeyStatus.LOCKED) {
            throw new IllegalStateException(MessageConstants.ERR_CARD_CANNOT_UNLOCK);
        }
        card.setStatus(CardKeyStatus.AVAILABLE);
        return cardKeyRepository.save(card);
    }

    /**
     * 删除未售卡密记录（允许删除可用或已锁定卡密，保护已预占与已售出订单卡密）。
     *
     * @param cardId 卡密 ID
     */
    @Transactional
    public void deleteCard(Long cardId) {
        CardKey card = getCard(cardId);
        if (card.getStatus() != CardKeyStatus.AVAILABLE && card.getStatus() != CardKeyStatus.LOCKED) {
            throw new IllegalStateException(MessageConstants.ERR_CARD_CANNOT_DELETE);
        }
        cardKeyRepository.delete(card);
    }

    /**
     * 批量操作选中的卡密记录（参考 acg-faka 卡密管理页：锁定选中 / 解锁选中 / 删除选中）。
     * <p>自动跳过不符合目标状态前置条件的记录并返回跳过计数，避免单条已售卡密阻断整批合法操作。</p>
     *
     * @param cardIds 勾选的卡密 ID 列表
     * @param action  批量操作动作
     * @return 批量处理结果统计
     */
    @Transactional
    public CardBatchResult batchOperateCards(List<Long> cardIds, CardBatchAction action) {
        if (action == null) {
            throw new IllegalArgumentException(MessageConstants.ERR_CARD_BATCH_ACTION_REQUIRED);
        }
        if (cardIds == null || cardIds.isEmpty()) {
            throw new IllegalArgumentException(MessageConstants.ERR_CARD_BATCH_EMPTY);
        }
        Set<Long> uniqueIds = new LinkedHashSet<>();
        for (Long id : cardIds) {
            if (id != null && id > 0) {
                uniqueIds.add(id);
            }
        }
        if (uniqueIds.isEmpty()) {
            throw new IllegalArgumentException(MessageConstants.ERR_CARD_BATCH_EMPTY);
        }

        List<CardKey> foundCards = cardKeyRepository.findAllById(uniqueIds);
        int affected = 0;
        int skipped = uniqueIds.size() - foundCards.size();

        for (CardKey card : foundCards) {
            switch (action) {
                case LOCK -> {
                    if (card.getStatus() == CardKeyStatus.AVAILABLE) {
                        card.setStatus(CardKeyStatus.LOCKED);
                        cardKeyRepository.save(card);
                        affected++;
                    } else {
                        skipped++;
                    }
                }
                case UNLOCK -> {
                    if (card.getStatus() == CardKeyStatus.LOCKED) {
                        card.setStatus(CardKeyStatus.AVAILABLE);
                        cardKeyRepository.save(card);
                        affected++;
                    } else {
                        skipped++;
                    }
                }
                case DELETE -> {
                    if (card.getStatus() == CardKeyStatus.AVAILABLE || card.getStatus() == CardKeyStatus.LOCKED) {
                        cardKeyRepository.delete(card);
                        affected++;
                    } else {
                        skipped++;
                    }
                }
            }
        }
        return new CardBatchResult(affected, skipped);
    }

    /**
     * 统计全局或指定商品维度的卡密库存分布（总数、可用、已锁定、已预占、已售出）。
     *
     * @param productId 可选商品 ID（为空表示统计全站全部商品卡密）
     * @return 卡密多维状态统计摘要
     */
    public CardInventoryStats getCardInventoryStats(Long productId) {
        if (productId != null) {
            long available = cardKeyRepository.countByProductIdAndStatus(productId, CardKeyStatus.AVAILABLE);
            long locked = cardKeyRepository.countByProductIdAndStatus(productId, CardKeyStatus.LOCKED);
            long reserved = cardKeyRepository.countByProductIdAndStatus(productId, CardKeyStatus.RESERVED);
            long sold = cardKeyRepository.countByProductIdAndStatus(productId, CardKeyStatus.SOLD);
            long total = available + locked + reserved + sold;
            return new CardInventoryStats(total, available, locked, reserved, sold);
        }
        long available = cardKeyRepository.countByStatus(CardKeyStatus.AVAILABLE);
        long locked = cardKeyRepository.countByStatus(CardKeyStatus.LOCKED);
        long reserved = cardKeyRepository.countByStatus(CardKeyStatus.RESERVED);
        long sold = cardKeyRepository.countByStatus(CardKeyStatus.SOLD);
        long total = available + locked + reserved + sold;
        return new CardInventoryStats(total, available, locked, reserved, sold);
    }

    /**
     * 多条件组合检索卡密列表（参考 acg-faka /admin/card/index 查询能力，按入库倒序返回）。
     *
     * @param productId  可选所属商品 ID
     * @param keyword    可选卡密内容模糊关键词
     * @param status     可选卡密状态
     * @param note       可选卡密备注模糊关键词
     * @param orderNo    可选关联订单号或 #订单ID 关键词
     * @param orderNoMap 订单 ID -> 订单编号映射（用于关联订单号快速匹配）
     * @return 符合筛选条件的卡密列表（按主键倒序）
     */
    public List<CardKey> searchCards(Long productId,
                                     String keyword,
                                     CardKeyStatus status,
                                     String note,
                                     String orderNo,
                                     Map<Long, String> orderNoMap) {
        List<CardKey> base = productId != null
                ? cardKeyRepository.findByProductIdOrderByIdDesc(productId)
                : cardKeyRepository.findAllByOrderByIdDesc();

        String normKeyword = normalizeKeyword(keyword);
        String normNote = normalizeKeyword(note);
        String normOrder = normalizeKeyword(orderNo);
        if (normOrder != null && normOrder.startsWith("#")) {
            normOrder = normOrder.substring(1).trim();
            if (normOrder.isEmpty()) {
                normOrder = null;
            }
        }

        List<CardKey> result = new ArrayList<>();
        for (CardKey card : base) {
            if (status != null && card.getStatus() != status) {
                continue;
            }
            if (normKeyword != null && !containsIgnoreCase(card.getCardContent(), normKeyword)) {
                continue;
            }
            if (normNote != null && !containsIgnoreCase(card.getNote(), normNote)) {
                continue;
            }
            if (normOrder != null) {
                if (card.getOrderId() == null) {
                    continue;
                }
                String mappedOrderNo = orderNoMap != null ? orderNoMap.get(card.getOrderId()) : null;
                boolean idMatched = String.valueOf(card.getOrderId()).equals(normOrder);
                boolean noMatched = containsIgnoreCase(mappedOrderNo, normOrder);
                if (!idMatched && !noMatched) {
                    continue;
                }
            }
            result.add(card);
        }
        return result;
    }

    /**
     * 按条件导出卡密为纯文本 UTF-8 字节流（一行一条卡密），并可选执行导出后锁定或删除未售可用卡密。
     *
     * @param productId  可选商品 ID（为空表示全部商品）
     * @param status     可选卡密状态（为空表示全部状态）
     * @param note       可选备注关键词过滤
     * @param postAction 导出后对其中「可用」卡密执行的处理动作（为空默认 NONE 不改动）
     * @return UTF-8 编码纯文本字节数组
     */
    @Transactional
    public byte[] exportCardsText(Long productId,
                                  CardKeyStatus status,
                                  String note,
                                  CardExportPostAction postAction) {
        List<CardKey> matched = searchCards(productId, null, status, note, null, Map.of());
        CardExportPostAction effectiveAction = postAction != null ? postAction : CardExportPostAction.NONE;

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < matched.size(); i++) {
            CardKey card = matched.get(i);
            if (i > 0) {
                sb.append(OrderConstants.NEWLINE);
            }
            sb.append(card.getCardContent());

            // 仅对当前处于「可用」状态的卡密执行导出后锁定或删除，严格保护已锁定/预占/已售数据
            if (card.getStatus() == CardKeyStatus.AVAILABLE) {
                if (effectiveAction == CardExportPostAction.LOCK) {
                    card.setStatus(CardKeyStatus.LOCKED);
                    cardKeyRepository.save(card);
                } else if (effectiveAction == CardExportPostAction.DELETE) {
                    cardKeyRepository.delete(card);
                }
            }
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    /**
     * 卡密批量导入统计结果。
     *
     * @param importedCount  本次实际入库的卡密条数
     * @param duplicateCount 开启去重时被自动过滤的重复卡密条数
     */
    public record CardImportResult(int importedCount, int duplicateCount) {
    }

    /**
     * 卡密批量操作结果。
     *
     * @param affectedCount 实际执行变更/删除的卡密条数
     * @param skippedCount  因状态不满足前置条件而被安全跳过的条数
     */
    public record CardBatchResult(int affectedCount, int skippedCount) {
    }

    /**
     * 卡密库存多维状态统计摘要。
     *
     * @param total     卡密总条数
     * @param available 未售可用条数
     * @param locked    已锁定冻结条数
     * @param reserved  待支付预占条数
     * @param sold      已售出条数
     */
    public record CardInventoryStats(long total, long available, long locked, long reserved, long sold) {
    }

    /**
     * 规范化并校验商品简称输入：空白返回 null（前台自动回退使用商品名称），超长抛出提示异常。
     */
    private String normalizeShortName(String shortName) {
        if (shortName == null || shortName.isBlank()) {
            return null;
        }
        String trimmed = shortName.trim();
        if (trimmed.length() > AdminViewConstants.MAX_PRODUCT_SHORT_NAME_LENGTH) {
            throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_SHORT_NAME_TOO_LONG);
        }
        return trimmed;
    }

    /**
     * 规范化并校验商品/分类图标输入：空白返回 null（前端与机器人端回退默认图标），超长则抛出指定提示异常。
     */
    private String normalizeIcon(String icon, String errorMessage) {
        if (icon == null || icon.isBlank()) {
            return null;
        }
        String trimmed = icon.trim();
        if (trimmed.length() > AdminViewConstants.MAX_PRODUCT_ICON_LENGTH) {
            throw new IllegalArgumentException(errorMessage);
        }
        return trimmed;
    }

    /**
     * 规范化并校验商品详情（Typora / Markdown）文本：统一换行为 LF 并限制最大字符数。
     */
    private String normalizeDescription(String description) {
        if (description == null || description.isBlank()) {
            return SettingKeyConstants.EMPTY;
        }
        String normalized = description.replace("\r\n", OrderConstants.NEWLINE)
                .replace('\r', '\n')
                .trim();
        if (normalized.length() > AdminViewConstants.PRODUCT_DESCRIPTION_MAX_LENGTH) {
            throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_DESCRIPTION_TOO_LONG);
        }
        return normalized;
    }

    /**
     * 规范化列表查询关键词：去除首尾空白并转为小写，空串返回 null。
     */
    private String normalizeKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        return keyword.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * 判断文本是否忽略大小写包含已规范化的关键词。
     */
    private boolean containsIgnoreCase(String text, String normalizedKeyword) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(normalizedKeyword);
    }

    /**
     * 规范化并校验商品发货留言：统一换行符为 LF，空白返回 null，超长抛出提示异常。
     */
    private String normalizeDeliveryMessage(String deliveryMessage) {
        if (deliveryMessage == null || deliveryMessage.isBlank()) {
            return null;
        }
        String normalized = deliveryMessage.replace("\r\n", OrderConstants.NEWLINE)
                .replace('\r', '\n')
                .trim();
        if (normalized.length() > AdminViewConstants.PRODUCT_DELIVERY_MESSAGE_MAX_LENGTH) {
            throw new IllegalArgumentException(MessageConstants.ERR_PRODUCT_DELIVERY_MESSAGE_TOO_LONG);
        }
        return normalized;
    }

    /**
     * 规范化并校验卡密备注信息：空白返回 null，超长抛出提示异常。
     */
    private String normalizeCardNote(String note) {
        if (note == null || note.isBlank()) {
            return null;
        }
        String trimmed = note.trim();
        if (trimmed.length() > AdminViewConstants.CARD_NOTE_MAX_LENGTH) {
            throw new IllegalArgumentException(MessageConstants.ERR_CARD_NOTE_TOO_LONG);
        }
        return trimmed;
    }

    /**
     * 判断商品及其扩展规格是否命中搜索关键词。
     */
    private boolean matchesProductKeyword(Product product, ProductDetail detail, String normalizedKeyword) {
        if (containsIgnoreCase(product.getName(), normalizedKeyword)
                || containsIgnoreCase(product.getShortName(), normalizedKeyword)
                || containsIgnoreCase(product.getDescription(), normalizedKeyword)) {
            return true;
        }
        if (detail == null) {
            return false;
        }
        return containsIgnoreCase(detail.getDuration(), normalizedKeyword)
                || containsIgnoreCase(detail.getWarranty(), normalizedKeyword)
                || containsIgnoreCase(detail.getDeliveryMessage(), normalizedKeyword)
                || (detail.getForm() != null && containsIgnoreCase(detail.getForm().getLabel(), normalizedKeyword));
    }
}
