package com.tgstore.service;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.CardKey;
import com.tgstore.model.entity.Category;
import com.tgstore.model.entity.Product;
import com.tgstore.model.entity.ProductDetail;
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
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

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
     * 按关键词、分类、发货方式与上架状态组合筛选商品（管理后台列表页查询使用）。
     *
     * @param keyword      可选关键词（模糊匹配商品名称、描述及扩展规格中的形态/时长/保修）
     * @param categoryId   可选分类 ID（为空表示全部分类）
     * @param deliveryType 可选发货方式（为空表示全部方式）
     * @param enabled      可选上架状态（为空表示全部状态）
     * @return 符合条件的商品列表（保持原排序权重升序）
     */
    public List<Product> searchProducts(String keyword,
                                        Long categoryId,
                                        DeliveryType deliveryType,
                                        Boolean enabled) {
        List<Product> allProducts = listAllProducts();
        String normalized = normalizeKeyword(keyword);
        // 仅在输入关键词时批量预取扩展规格，支持按时长、保修或发货形态检索
        Map<Long, ProductDetail> detailMap = normalized != null ? getProductDetailMap(allProducts) : Map.of();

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
            if (normalized != null && !matchesProductKeyword(product, detailMap.get(product.getId()), normalized)) {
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
     * 新增或更新商品信息（兼容未传图标的调用：新建默认空图标，编辑保留原图标）。
     *
     * @param id           商品 ID（为空表示新增）
     * @param categoryId   所属分类 ID
     * @param name         商品名称
     * @param description  商品描述
     * @param price        商品单价
     * @param deliveryType 发货方式（自动卡密 / 人工发货 / 供应商代发）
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
                               String description,
                               BigDecimal price,
                               DeliveryType deliveryType,
                               Integer manualStock,
                               Integer minQuantity,
                               Integer maxQuantity,
                               Integer sortOrder,
                               boolean enabled) {
        String preservedIcon = id != null ? getProduct(id).getIcon() : null;
        return saveProduct(id, categoryId, name, preservedIcon, description, price, deliveryType,
                manualStock, minQuantity, maxQuantity, sortOrder, enabled);
    }

    /**
     * 新增或更新商品信息（支持指定多元化商品图标）。
     *
     * @param id           商品 ID（为空表示新增）
     * @param categoryId   所属分类 ID
     * @param name         商品名称
     * @param icon         商品图标（可选 Emoji，空白表示使用默认图标 📦）
     * @param description  商品描述
     * @param price        商品单价
     * @param deliveryType 发货方式（自动卡密 / 人工发货 / 供应商代发）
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
     * 按行批量导入卡密至商品卡密池，自动忽略空白行。
     *
     * @param productId 商品 ID
     * @param rawLines  多行原始卡密文本
     * @return 实际导入条数
     */
    @Transactional
    public int importCards(Long productId, String rawLines) {
        Product product = getProduct(productId);
        if (rawLines == null || rawLines.isBlank()) {
            return 0;
        }
        String[] lines = rawLines.split(OrderConstants.LINE_SPLIT_REGEX);
        LocalDateTime now = LocalDateTime.now();
        int imported = 0;
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            CardKey card = new CardKey();
            card.setProductId(product.getId());
            card.setCardContent(trimmed);
            card.setStatus(CardKeyStatus.AVAILABLE);
            card.setCreatedAt(now);
            cardKeyRepository.save(card);
            imported++;
        }
        return imported;
    }

    /**
     * 查询商品扩展信息（发货形态、保修与时长），未填写时返回 null。
     *
     * @param productId 商品 ID
     * @return 商品扩展信息或 null
     */
    public ProductDetail getProductDetail(Long productId) {
        return productDetailRepository.findById(productId).orElse(null);
    }

    /**
     * 保存商品扩展信息（发货形态、保修与时长说明）。
     *
     * @param productId 商品 ID
     * @param form      发货形态
     * @param warranty  保修说明
     * @param duration  时长说明
     * @return 保存后的扩展信息
     */
    @Transactional
    public ProductDetail saveProductDetail(Long productId, ProductForm form, String warranty, String duration) {
        LocalDateTime now = LocalDateTime.now();
        ProductDetail detail = productDetailRepository.findById(productId).orElseGet(ProductDetail::new);
        if (detail.getCreatedAt() == null) {
            detail.setProductId(productId);
            detail.setCreatedAt(now);
        }
        detail.setForm(form);
        detail.setWarranty(warranty == null ? null : warranty.trim());
        detail.setDuration(duration == null ? null : duration.trim());
        detail.setUpdatedAt(now);
        return productDetailRepository.save(detail);
    }

    /**
     * 删除未售出且未预占的卡密记录。
     *
     * @param cardId 卡密 ID
     */
    @Transactional
    public void deleteCard(Long cardId) {
        CardKey card = cardKeyRepository.findById(cardId)
                .orElseThrow(() -> new IllegalArgumentException(MessageConstants.ERR_CARD_NOT_FOUND));
        if (card.getStatus() != CardKeyStatus.AVAILABLE) {
            throw new IllegalStateException(MessageConstants.ERR_CARD_CANNOT_DELETE);
        }
        cardKeyRepository.delete(card);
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
     * 判断商品及其扩展规格是否命中搜索关键词。
     */
    private boolean matchesProductKeyword(Product product, ProductDetail detail, String normalizedKeyword) {
        if (containsIgnoreCase(product.getName(), normalizedKeyword)
                || containsIgnoreCase(product.getDescription(), normalizedKeyword)) {
            return true;
        }
        if (detail == null) {
            return false;
        }
        return containsIgnoreCase(detail.getDuration(), normalizedKeyword)
                || containsIgnoreCase(detail.getWarranty(), normalizedKeyword)
                || (detail.getForm() != null && containsIgnoreCase(detail.getForm().getLabel(), normalizedKeyword));
    }
}
