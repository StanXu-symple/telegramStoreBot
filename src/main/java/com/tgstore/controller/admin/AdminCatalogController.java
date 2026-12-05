package com.tgstore.controller.admin;

import com.tgstore.config.DemoCatalogueSeeder;
import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.Category;
import com.tgstore.model.entity.Product;
import com.tgstore.model.entity.ProductDetail;
import com.tgstore.model.enums.CardDispatchMode;
import com.tgstore.model.enums.DeliveryType;
import com.tgstore.model.enums.ProductForm;
import com.tgstore.model.enums.ProductIconPreset;
import com.tgstore.service.DataPortabilityService;
import com.tgstore.service.ProductService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端商品分类、商品目录及卡密池维护控制器。
 */
@Controller
@RequestMapping(ApiPathConstants.ADMIN_BASE)
public class AdminCatalogController {

    private final ProductService productService;
    private final DemoCatalogueSeeder demoCatalogueSeeder;
    private final DataPortabilityService dataPortabilityService;

    public AdminCatalogController(ProductService productService,
                                  DemoCatalogueSeeder demoCatalogueSeeder,
                                  DataPortabilityService dataPortabilityService) {
        this.productService = productService;
        this.demoCatalogueSeeder = demoCatalogueSeeder;
        this.dataPortabilityService = dataPortabilityService;
    }

    /**
     * 展示分类查询筛选栏、分类列表表格及新增/编辑弹框数据。
     *
     * @param keyword 可选关键词（匹配名称或描述）
     * @param enabled 可选启用状态筛选
     * @param editId  可选待编辑分类 ID（兼容直链进入后自动弹出编辑弹框）
     * @param model   视图模型
     * @return 分类页模板名
     */
    @GetMapping(ApiPathConstants.ADMIN_CATEGORIES_SUB)
    public String categories(@RequestParam(required = false) String keyword,
                             @RequestParam(required = false) Boolean enabled,
                             @RequestParam(required = false) Long editId,
                             Model model) {
        List<Category> allCategories = productService.listAllCategories();
        List<Category> filteredCategories = productService.searchCategories(keyword, enabled);

        model.addAttribute(AdminViewConstants.ATTR_CATEGORIES, filteredCategories);
        model.addAttribute(AdminViewConstants.ATTR_TOTAL_COUNT, allCategories.size());
        model.addAttribute(AdminViewConstants.ATTR_CATEGORY_PRODUCT_COUNT_MAP, productService.getCategoryProductCountMap());
        model.addAttribute(AdminViewConstants.ATTR_KEYWORD, keyword == null ? SettingKeyConstants.EMPTY : keyword.trim());
        model.addAttribute(AdminViewConstants.ATTR_SELECTED_ENABLED, enabled);
        model.addAttribute(AdminViewConstants.ATTR_EDITING, editId != null ? productService.getCategory(editId) : new Category());
        model.addAttribute(AdminViewConstants.ATTR_OPEN_EDIT_MODAL, editId != null);
        model.addAttribute(AdminViewConstants.ATTR_PRODUCT_ICON_PRESETS, ProductIconPreset.values());
        model.addAttribute(AdminViewConstants.ATTR_PRODUCT_ICON_GROUPS, ProductIconPreset.listGroups());
        return AdminViewConstants.VIEW_CATEGORIES;
    }

    /**
     * 保存商品分类（含自定义分类图标）。
     */
    @PostMapping(ApiPathConstants.ADMIN_CATEGORIES_SAVE_SUB)
    public String saveCategory(@RequestParam(required = false) Long id,
                               @RequestParam String name,
                               @RequestParam(required = false) String icon,
                               @RequestParam(required = false) String description,
                               @RequestParam(defaultValue = AdminViewConstants.DEFAULT_ZERO) Integer sortOrder,
                               @RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean enabled,
                               RedirectAttributes redirectAttributes) {
        try {
            productService.saveCategory(id, name, icon, description, sortOrder, enabled);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_CATEGORY_SAVED);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_CATEGORIES;
    }

    /**
     * 删除指定分类。
     */
    @PostMapping(ApiPathConstants.ADMIN_CATEGORIES_DELETE_SUB)
    public String deleteCategory(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            productService.deleteCategory(id);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_CATEGORY_DELETED);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_CATEGORIES;
    }

    /**
     * 导出全部商品分类为 JSON 备份文件（保留原始主键 ID、图标、排序权重与时间戳）。
     */
    @GetMapping(ApiPathConstants.ADMIN_CATEGORIES_EXPORT_SUB)
    public ResponseEntity<byte[]> exportCategories() {
        byte[] jsonBytes = dataPortabilityService.exportCategoriesJson();
        String filename = dataPortabilityService.buildBackupFilename(AdminViewConstants.BACKUP_FILE_CATEGORIES_PREFIX);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .header(AdminViewConstants.HEADER_CONTENT_DISPOSITION,
                        AdminViewConstants.ATTACHMENT_FILENAME_PREFIX + filename + AdminViewConstants.ATTACHMENT_FILENAME_SUFFIX)
                .body(jsonBytes);
    }

    /**
     * 从上传的 JSON 备份文件原样恢复商品分类（沿用原主键 ID）。
     */
    @PostMapping(ApiPathConstants.ADMIN_CATEGORIES_IMPORT_SUB)
    public String importCategories(@RequestParam("file") MultipartFile file,
                                   RedirectAttributes redirectAttributes) {
        try {
            DataPortabilityService.ImportResult res = dataPortabilityService.importCategories(file);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                    String.format(MessageConstants.FLASH_CATEGORIES_IMPORTED_FMT,
                            res.totalCount(), res.insertedCount(), res.updatedCount()));
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_CATEGORIES;
    }

    /**
     * 展示商品查询筛选栏、商品表格、实时库存与新增/编辑弹框数据。
     *
     * @param keyword          可选关键词（匹配商品名称、简称、说明、发货留言或扩展规格）
     * @param categoryId       可选所属分类 ID
     * @param deliveryType     可选发货方式（兼容参数）
     * @param cardDispatchMode 可选自动出卡顺序筛选（旧卡先发 / 随机发卡 / 新卡先发）
     * @param enabled          可选上架状态
     * @param editId           可选待编辑商品 ID（兼容直链进入后自动弹出编辑弹框）
     * @param productTab       可选商品弹框默认激活 Tab（basic 基本信息 / delivery 发货设置 / detail 商品详情）
     * @param model            视图模型
     * @return 商品页模板名
     */
    @GetMapping(ApiPathConstants.ADMIN_PRODUCTS_SUB)
    public String products(@RequestParam(required = false) String keyword,
                           @RequestParam(required = false) Long categoryId,
                           @RequestParam(required = false) DeliveryType deliveryType,
                           @RequestParam(required = false) CardDispatchMode cardDispatchMode,
                           @RequestParam(required = false) Boolean enabled,
                           @RequestParam(required = false) Long editId,
                           @RequestParam(required = false) String productTab,
                           Model model) {
        List<Category> categories = productService.listAllCategories();
        List<Product> allProducts = productService.listAllProducts();
        List<Product> filteredProducts = productService.searchProducts(
                keyword, categoryId, deliveryType, cardDispatchMode, enabled);
        Map<Long, ProductDetail> productDetailMap = productService.getProductDetailMap(filteredProducts);
        Map<Long, String> categoryNameMap = new HashMap<>();
        for (Category c : categories) {
            categoryNameMap.put(c.getId(), c.getEffectiveIcon() + " " + c.getName());
        }
        String activeProductTab;
        if (AdminViewConstants.PRODUCT_TAB_DELIVERY.equalsIgnoreCase(productTab)) {
            activeProductTab = AdminViewConstants.PRODUCT_TAB_DELIVERY;
        } else if (AdminViewConstants.PRODUCT_TAB_DETAIL.equalsIgnoreCase(productTab)) {
            activeProductTab = AdminViewConstants.PRODUCT_TAB_DETAIL;
        } else {
            activeProductTab = AdminViewConstants.PRODUCT_TAB_BASIC;
        }

        Product editingProduct = editId != null ? productService.getProduct(editId) : new Product();
        int editingStock = editId != null ? productService.getAvailableStock(editingProduct) : 0;

        model.addAttribute(AdminViewConstants.ATTR_CATEGORIES, categories);
        model.addAttribute(AdminViewConstants.ATTR_CATEGORY_NAME_MAP, categoryNameMap);
        model.addAttribute(AdminViewConstants.ATTR_PRODUCTS, filteredProducts);
        model.addAttribute(AdminViewConstants.ATTR_TOTAL_COUNT, allProducts.size());
        model.addAttribute(AdminViewConstants.ATTR_STOCK_MAP, productService.getAvailableStockMap(filteredProducts));
        model.addAttribute(AdminViewConstants.ATTR_PRODUCT_DETAIL_MAP, productDetailMap);
        model.addAttribute(AdminViewConstants.ATTR_PRODUCT_SUMMARY_MAP, productService.getProductSummaryMap(filteredProducts));
        // 商品后台统一收敛为仅支持卡密自动发货
        model.addAttribute(AdminViewConstants.ATTR_DELIVERY_TYPES, List.of(DeliveryType.AUTO_CARD));
        model.addAttribute(AdminViewConstants.ATTR_CARD_DISPATCH_MODES, CardDispatchMode.values());
        model.addAttribute(AdminViewConstants.ATTR_KEYWORD, keyword == null ? SettingKeyConstants.EMPTY : keyword.trim());
        model.addAttribute(AdminViewConstants.ATTR_SELECTED_CATEGORY_ID, categoryId);
        model.addAttribute(AdminViewConstants.ATTR_SELECTED_DELIVERY_TYPE, deliveryType);
        model.addAttribute(AdminViewConstants.ATTR_SELECTED_DISPATCH_MODE, cardDispatchMode);
        model.addAttribute(AdminViewConstants.ATTR_SELECTED_ENABLED, enabled);
        model.addAttribute(AdminViewConstants.ATTR_EDITING, editingProduct);
        model.addAttribute(AdminViewConstants.ATTR_AVAILABLE_STOCK, editingStock);
        model.addAttribute(AdminViewConstants.ATTR_PRODUCT_DETAIL,
                editId != null ? productService.getProductDetail(editId) : null);
        model.addAttribute(AdminViewConstants.ATTR_OPEN_EDIT_MODAL, editId != null);
        model.addAttribute(AdminViewConstants.ATTR_ACTIVE_PRODUCT_TAB, activeProductTab);
        model.addAttribute(AdminViewConstants.ATTR_PRODUCT_FORMS, ProductForm.values());
        model.addAttribute(AdminViewConstants.ATTR_PRODUCT_ICON_PRESETS, ProductIconPreset.values());
        model.addAttribute(AdminViewConstants.ATTR_PRODUCT_ICON_GROUPS, ProductIconPreset.listGroups());
        return AdminViewConstants.VIEW_PRODUCTS;
    }

    /**
     * 新增或更新商品信息（后台商品统一仅支持卡密自动发货，同步保存商品简称与「发货设置」中的出卡顺序、发货形态、发货留言）。
     */
    @PostMapping(ApiPathConstants.ADMIN_PRODUCTS_SAVE_SUB)
    public String saveProduct(@RequestParam(required = false) Long id,
                              @RequestParam Long categoryId,
                              @RequestParam String name,
                              @RequestParam(required = false) String shortName,
                              @RequestParam(required = false) String icon,
                              @RequestParam(required = false) String description,
                              @RequestParam BigDecimal price,
                              @RequestParam(required = false) DeliveryType deliveryType,
                              @RequestParam(defaultValue = AdminViewConstants.DEFAULT_MIN_QTY) Integer minQuantity,
                              @RequestParam(defaultValue = AdminViewConstants.DEFAULT_MAX_QTY) Integer maxQuantity,
                              @RequestParam(defaultValue = AdminViewConstants.DEFAULT_ZERO) Integer sortOrder,
                              @RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean enabled,
                              @RequestParam(required = false) ProductForm productForm,
                              @RequestParam(required = false) CardDispatchMode cardDispatchMode,
                              @RequestParam(required = false) String deliveryMessage,
                              @RequestParam(required = false) String warranty,
                              @RequestParam(required = false) String duration,
                              RedirectAttributes redirectAttributes) {
        try {
            // 强制收敛为卡密自动发货（AUTO_CARD），库存完全由卡密管理池实时统计
            Product saved = productService.saveProduct(id, categoryId, name, shortName, icon, description, price,
                    DeliveryType.AUTO_CARD, 0, minQuantity, maxQuantity, sortOrder, enabled);
            productService.saveProductDetail(saved.getId(), productForm, warranty, duration,
                    cardDispatchMode, deliveryMessage);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_PRODUCT_SAVED);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_PRODUCTS;
    }

    /**
     * 快速切换商品上下架状态。
     */
    @PostMapping(ApiPathConstants.ADMIN_PRODUCTS_TOGGLE_SUB)
    public String toggleProduct(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            productService.toggleProductEnabled(id);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_PRODUCT_TOGGLED);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_PRODUCTS;
    }

    /**
     * 一键导入测试数据（Jk 对等演示目录）：按商品名幂等播种，已存在商品跳过，
     * 只补缺失的商品与公告；卡密全部为 TEST-STUB 测试数据。
     */
    @PostMapping(ApiPathConstants.ADMIN_PRODUCTS_IMPORT_DEMO_SUB)
    public String importDemoCatalogue(RedirectAttributes redirectAttributes) {
        try {
            DemoCatalogueSeeder.SeedResult result = demoCatalogueSeeder.seedDetailed();
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                    String.format(MessageConstants.FLASH_DEMO_IMPORT_FMT, result.created(), result.skipped()));
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_PRODUCTS;
    }

    /**
     * 导出全部商品（含 Typora 详情、一对一扩展规格与未售可用卡密池）为 JSON 备份文件。
     */
    @GetMapping(ApiPathConstants.ADMIN_PRODUCTS_EXPORT_SUB)
    public ResponseEntity<byte[]> exportProducts() {
        byte[] jsonBytes = dataPortabilityService.exportProductsJson();
        String filename = dataPortabilityService.buildBackupFilename(AdminViewConstants.BACKUP_FILE_PRODUCTS_PREFIX);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_JSON)
                .header(AdminViewConstants.HEADER_CONTENT_DISPOSITION,
                        AdminViewConstants.ATTACHMENT_FILENAME_PREFIX + filename + AdminViewConstants.ATTACHMENT_FILENAME_SUFFIX)
                .body(jsonBytes);
    }

    /**
     * 从上传的 JSON 备份文件原样恢复商品、扩展规格及未售可用卡密（保留原商品主键 ID 与分类关联 ID）。
     */
    @PostMapping(ApiPathConstants.ADMIN_PRODUCTS_IMPORT_SUB)
    public String importProducts(@RequestParam("file") MultipartFile file,
                                 RedirectAttributes redirectAttributes) {
        try {
            DataPortabilityService.ImportResult res = dataPortabilityService.importProducts(file);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                    String.format(MessageConstants.FLASH_PRODUCTS_IMPORTED_FMT,
                            res.totalCount(), res.insertedCount(), res.updatedCount(), res.restoredCardCount()));
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_PRODUCTS;
    }

    /**
     * 兼容历史商品维度卡密池路径：自动重定向至独立「卡密管理」页面并按该商品预筛选。
     */
    @GetMapping(ApiPathConstants.ADMIN_PRODUCT_CARDS_SUB)
    public String productCards(@PathVariable Long id) {
        productService.getProduct(id);
        return ApiPathConstants.REDIRECT_CARDS_WITH_PRODUCT_PREFIX + id;
    }

    /**
     * 兼容历史商品维度批量导入卡密路径。
     */
    @PostMapping(ApiPathConstants.ADMIN_PRODUCT_CARDS_IMPORT_SUB)
    public String importCards(@PathVariable Long id,
                              @RequestParam String rawCards,
                              @RequestParam(required = false) String note,
                              @RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean deduplicate,
                              RedirectAttributes redirectAttributes) {
        try {
            ProductService.CardImportResult res = productService.importCards(id, rawCards, note, deduplicate);
            String msg = res.duplicateCount() > 0
                    ? String.format(MessageConstants.FLASH_CARDS_IMPORTED_DEDUP_FMT, res.importedCount(), res.duplicateCount())
                    : String.format(MessageConstants.FLASH_CARDS_IMPORTED_FMT, res.importedCount());
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, msg);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_CARDS_WITH_PRODUCT_PREFIX + id;
    }
}
