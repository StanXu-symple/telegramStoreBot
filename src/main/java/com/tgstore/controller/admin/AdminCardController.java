package com.tgstore.controller.admin;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.CardKey;
import com.tgstore.model.entity.Product;
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.enums.CardBatchAction;
import com.tgstore.model.enums.CardExportPostAction;
import com.tgstore.model.enums.CardKeyStatus;
import com.tgstore.repository.StoreOrderRepository;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 管理端独立卡密库存管理控制器（参考 acg-faka /admin/card/index 设计）。
 * <p>负责全站或指定商品维度的卡密多条件检索、统计概览、批量去重导入、在线编辑、
 * 单条与批量锁定/解锁/删除，以及按条件导出纯文本卡密文件。</p>
 */
@Controller
@RequestMapping(ApiPathConstants.ADMIN_CARDS)
public class AdminCardController {

    private static final DateTimeFormatter EXPORT_TIME_FMT =
            DateTimeFormatter.ofPattern(AdminViewConstants.BACKUP_FILENAME_TIME_PATTERN);

    private final ProductService productService;
    private final StoreOrderRepository orderRepository;

    public AdminCardController(ProductService productService,
                               StoreOrderRepository orderRepository) {
        this.productService = productService;
        this.orderRepository = orderRepository;
    }

    /**
     * 展示卡密管理主页面（支持按商品、卡密内容、状态、备注、关联订单号多维检索与分页浏览）。
     *
     * @param productId 可选所属商品 ID
     * @param keyword   可选卡密内容模糊搜索词
     * @param status    可选卡密状态过滤
     * @param note      可选备注模糊搜索词
     * @param orderNo   可选关联订单号搜索词
     * @param page      页码（从 1 开始）
     * @param size      每页条数
     * @param model     视图模型
     * @return 卡密管理模板视图名
     */
    @GetMapping
    public String index(@RequestParam(required = false) Long productId,
                        @RequestParam(required = false) String keyword,
                        @RequestParam(required = false) CardKeyStatus status,
                        @RequestParam(required = false) String note,
                        @RequestParam(required = false) String orderNo,
                        @RequestParam(defaultValue = AdminViewConstants.DEFAULT_CARD_PAGE_STR) int page,
                        @RequestParam(defaultValue = AdminViewConstants.DEFAULT_CARD_PAGE_SIZE_STR) int size,
                        Model model) {
        List<Product> products = productService.listAllProducts();
        Map<Long, Product> productMap = new HashMap<>();
        for (Product p : products) {
            productMap.put(p.getId(), p);
        }
        Product selectedProduct = productId != null ? productMap.get(productId) : null;

        // 仅在输入订单号筛选条件时预加载订单号映射以支持按订单号检索
        Map<Long, String> orderNoSearchMap = new HashMap<>();
        if (orderNo != null && !orderNo.isBlank()) {
            for (StoreOrder o : orderRepository.findAll()) {
                orderNoSearchMap.put(o.getId(), o.getOrderNo());
            }
        }

        ProductService.CardInventoryStats cardStats = productService.getCardInventoryStats(productId);
        List<CardKey> matchedCards = productService.searchCards(
                productId, keyword, status, note, orderNo, orderNoSearchMap);

        int pageSize = Math.min(Math.max(size, 1), AdminViewConstants.MAX_CARD_PAGE_SIZE);
        int matchedCount = matchedCards.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) matchedCount / pageSize));
        int currentPage = Math.min(Math.max(page, 1), totalPages);
        int fromIndex = Math.min((currentPage - 1) * pageSize, matchedCount);
        int toIndex = Math.min(fromIndex + pageSize, matchedCount);
        List<CardKey> pageCards = matchedCards.subList(fromIndex, toIndex);

        // 批量加载当前分页卡密关联的订单详情，用于表格展示真实订单号跳转链接
        Set<Long> pageOrderIds = new HashSet<>();
        for (CardKey ck : pageCards) {
            if (ck.getOrderId() != null) {
                pageOrderIds.add(ck.getOrderId());
            }
        }
        Map<Long, StoreOrder> orderMap = new HashMap<>();
        if (!pageOrderIds.isEmpty()) {
            for (StoreOrder o : orderRepository.findAllById(pageOrderIds)) {
                orderMap.put(o.getId(), o);
            }
        }

        model.addAttribute(AdminViewConstants.ATTR_PRODUCTS, products);
        model.addAttribute(AdminViewConstants.ATTR_PRODUCT_MAP, productMap);
        model.addAttribute(AdminViewConstants.ATTR_PRODUCT, selectedProduct);
        model.addAttribute(AdminViewConstants.ATTR_SELECTED_PRODUCT_ID, productId);
        model.addAttribute(AdminViewConstants.ATTR_KEYWORD, keyword == null ? SettingKeyConstants.EMPTY : keyword.trim());
        model.addAttribute(AdminViewConstants.ATTR_SELECTED_CARD_STATUS, status);
        model.addAttribute(AdminViewConstants.ATTR_CARD_STATUSES, CardKeyStatus.values());
        model.addAttribute(AdminViewConstants.ATTR_CARD_NOTE, note == null ? SettingKeyConstants.EMPTY : note.trim());
        model.addAttribute(AdminViewConstants.ATTR_CARD_ORDER_NO, orderNo == null ? SettingKeyConstants.EMPTY : orderNo.trim());
        model.addAttribute(AdminViewConstants.ATTR_CARD_STATS, cardStats);
        model.addAttribute(AdminViewConstants.ATTR_TOTAL_COUNT, cardStats.total());
        model.addAttribute(AdminViewConstants.ATTR_CARD_MATCHED_COUNT, matchedCount);
        model.addAttribute(AdminViewConstants.ATTR_CARDS, pageCards);
        model.addAttribute(AdminViewConstants.ATTR_ORDER_MAP, orderMap);
        model.addAttribute(AdminViewConstants.ATTR_CARD_PAGE, currentPage);
        model.addAttribute(AdminViewConstants.ATTR_CARD_PAGE_SIZE, pageSize);
        model.addAttribute(AdminViewConstants.ATTR_CARD_TOTAL_PAGES, totalPages);
        model.addAttribute(AdminViewConstants.ATTR_CARD_EXPORT_POST_ACTIONS, CardExportPostAction.values());
        return AdminViewConstants.VIEW_CARDS;
    }

    /**
     * 添加 / 批量导入卡密（支持备注信息与过滤重复卡密开关）。
     */
    @PostMapping(ApiPathConstants.CARD_IMPORT_SUB)
    public String importCards(@RequestParam Long productId,
                              @RequestParam String rawCards,
                              @RequestParam(required = false) String note,
                              @RequestParam(defaultValue = AdminViewConstants.DEFAULT_FALSE) boolean deduplicate,
                              RedirectAttributes redirectAttributes) {
        try {
            ProductService.CardImportResult res = productService.importCards(productId, rawCards, note, deduplicate);
            String msg = res.duplicateCount() > 0
                    ? String.format(MessageConstants.FLASH_CARDS_IMPORTED_DEDUP_FMT, res.importedCount(), res.duplicateCount())
                    : String.format(MessageConstants.FLASH_CARDS_IMPORTED_FMT, res.importedCount());
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, msg);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return buildRedirectUrl(productId);
    }

    /**
     * 编辑单条未售卡密（修改所属商品、卡密内容与备注说明）。
     */
    @PostMapping(ApiPathConstants.CARD_EDIT_SUB)
    public String editCard(@RequestParam Long id,
                           @RequestParam Long productId,
                           @RequestParam String cardContent,
                           @RequestParam(required = false) String note,
                           @RequestParam(required = false) Long returnProductId,
                           RedirectAttributes redirectAttributes) {
        try {
            productService.editCard(id, productId, cardContent, note);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_CARD_UPDATED);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return buildRedirectUrl(returnProductId);
    }

    /**
     * 锁定冻结单条可用卡密。
     */
    @PostMapping(ApiPathConstants.CARD_LOCK_SUB)
    public String lockCard(@PathVariable Long cardId,
                           @RequestParam(required = false) Long returnProductId,
                           RedirectAttributes redirectAttributes) {
        try {
            productService.lockCard(cardId);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_CARD_LOCKED);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return buildRedirectUrl(returnProductId);
    }

    /**
     * 解锁恢复单条已锁定卡密。
     */
    @PostMapping(ApiPathConstants.CARD_UNLOCK_SUB)
    public String unlockCard(@PathVariable Long cardId,
                             @RequestParam(required = false) Long returnProductId,
                             RedirectAttributes redirectAttributes) {
        try {
            productService.unlockCard(cardId);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_CARD_UNLOCKED);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return buildRedirectUrl(returnProductId);
    }

    /**
     * 删除单条未售卡密（同时兼容旧版表单传递的 productId 参数与新版 returnProductId 参数）。
     */
    @PostMapping(ApiPathConstants.CARD_DELETE_BY_ID_SUB)
    public String deleteCard(@PathVariable Long cardId,
                             @RequestParam(required = false) Long productId,
                             @RequestParam(required = false) Long returnProductId,
                             RedirectAttributes redirectAttributes) {
        try {
            productService.deleteCard(cardId);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_CARD_DELETED);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return buildRedirectUrl(returnProductId != null ? returnProductId : productId);
    }

    /**
     * 批量操作选中的卡密记录（锁定选中 / 解锁选中 / 删除选中）。
     */
    @PostMapping(ApiPathConstants.CARD_BATCH_SUB)
    public String batchOperate(@RequestParam(required = false, name = "cardIds") List<Long> cardIds,
                               @RequestParam(required = false) CardBatchAction action,
                               @RequestParam(required = false) Long returnProductId,
                               RedirectAttributes redirectAttributes) {
        try {
            ProductService.CardBatchResult res = productService.batchOperateCards(cardIds, action);
            String msg = switch (action) {
                case LOCK -> String.format(MessageConstants.FLASH_CARD_BATCH_LOCKED_FMT, res.affectedCount(), res.skippedCount());
                case UNLOCK -> String.format(MessageConstants.FLASH_CARD_BATCH_UNLOCKED_FMT, res.affectedCount(), res.skippedCount());
                case DELETE -> String.format(MessageConstants.FLASH_CARD_BATCH_DELETED_FMT, res.affectedCount(), res.skippedCount());
            };
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, msg);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return buildRedirectUrl(returnProductId);
    }

    /**
     * 只读方式导出符合条件的卡密文本（GET 请求强制保持原状态不执行任何写变更）。
     */
    @GetMapping(ApiPathConstants.CARD_EXPORT_SUB)
    public ResponseEntity<byte[]> exportCardsReadOnly(@RequestParam(required = false) Long productId,
                                                      @RequestParam(required = false) CardKeyStatus status,
                                                      @RequestParam(required = false) String note) {
        return buildExportResponse(productId, status, note, CardExportPostAction.NONE);
    }

    /**
     * 表单提交导出卡密文本（POST 携带 CSRF 令牌，支持导出后自动锁定或删除未售可用卡密）。
     */
    @PostMapping(ApiPathConstants.CARD_EXPORT_SUB)
    public ResponseEntity<byte[]> exportCards(@RequestParam(required = false) Long productId,
                                              @RequestParam(required = false) CardKeyStatus status,
                                              @RequestParam(required = false) String note,
                                              @RequestParam(defaultValue = "NONE") CardExportPostAction postAction) {
        return buildExportResponse(productId, status, note, postAction);
    }

    private ResponseEntity<byte[]> buildExportResponse(Long productId,
                                                       CardKeyStatus status,
                                                       String note,
                                                       CardExportPostAction postAction) {
        byte[] content = productService.exportCardsText(productId, status, note, postAction);
        String filename = AdminViewConstants.CARD_EXPORT_FILE_PREFIX
                + LocalDateTime.now().format(EXPORT_TIME_FMT)
                + AdminViewConstants.CARD_EXPORT_FILE_TXT_EXT;
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(AdminViewConstants.MEDIA_TYPE_TEXT_UTF8))
                .header(AdminViewConstants.HEADER_CONTENT_DISPOSITION,
                        AdminViewConstants.ATTACHMENT_FILENAME_PREFIX + filename + AdminViewConstants.ATTACHMENT_FILENAME_SUFFIX)
                .body(content);
    }

    private String buildRedirectUrl(Long productId) {
        if (productId != null && productId > 0) {
            return ApiPathConstants.REDIRECT_CARDS_WITH_PRODUCT_PREFIX + productId;
        }
        return ApiPathConstants.REDIRECT_CARDS;
    }
}
