package com.tgstore.controller.admin;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.model.entity.GiftCard;
import com.tgstore.model.entity.TgUser;
import com.tgstore.model.enums.GiftCardStatus;
import com.tgstore.service.GiftCardService;
import com.tgstore.service.TgUserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理后台钱包余额礼品卡制卡、列表筛选与作废控制器。
 */
@Controller
@RequestMapping(ApiPathConstants.ADMIN_GIFT_CARDS)
public class AdminGiftCardController {

    private final GiftCardService giftCardService;
    private final TgUserService tgUserService;

    public AdminGiftCardController(GiftCardService giftCardService, TgUserService tgUserService) {
        this.giftCardService = giftCardService;
        this.tgUserService = tgUserService;
    }

    /**
     * 展示礼品卡管理页（支持按状态过滤并显示兑换人名称）。
     *
     * @param status 可选状态筛选
     * @param model  Thymeleaf 视图模型
     * @return 礼品卡管理视图名
     */
    @GetMapping
    public String listGiftCards(@RequestParam(required = false) GiftCardStatus status, Model model) {
        List<GiftCard> allCards = giftCardService.listGiftCards(null);
        List<GiftCard> filtered = status == null ? allCards : giftCardService.listGiftCards(status);

        Map<Long, TgUser> userMap = new HashMap<>();
        for (TgUser u : tgUserService.listAllUsers()) {
            userMap.put(u.getId(), u);
        }

        model.addAttribute(AdminViewConstants.ATTR_TOTAL_COUNT, allCards.size());
        model.addAttribute(AdminViewConstants.ATTR_GIFT_CARDS, filtered);
        model.addAttribute(AdminViewConstants.ATTR_SELECTED_STATUS, status);
        model.addAttribute(AdminViewConstants.ATTR_GIFT_CARD_STATUSES, GiftCardStatus.values());
        model.addAttribute(AdminViewConstants.ATTR_USER_MAP, userMap);
        return AdminViewConstants.VIEW_GIFT_CARDS;
    }

    /**
     * 批量生成指定面额与张数的礼品卡卡密。
     *
     * @param amount             单张面额
     * @param count              生成张数
     * @param batchNote          可选批次备注
     * @param redirectAttributes 重定向提示属性
     * @return 重定向至礼品卡管理页
     */
    @PostMapping(ApiPathConstants.GIFT_CARD_GENERATE_SUB)
    public String generateGiftCards(@RequestParam BigDecimal amount,
                                    @RequestParam(defaultValue = AdminViewConstants.DEFAULT_MIN_QTY) int count,
                                    @RequestParam(required = false) String batchNote,
                                    RedirectAttributes redirectAttributes) {
        try {
            List<String> codes = giftCardService.generateBatch(amount, count, batchNote);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_GENERATED_CODES,
                    String.join("\n", codes));
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                    String.format(MessageConstants.FLASH_GIFT_CARDS_GENERATED_FMT, codes.size(), amount.toPlainString()));
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, ex.getMessage());
        }
        return ApiPathConstants.REDIRECT_GIFT_CARDS;
    }

    /**
     * 作废停用单张待兑换的礼品卡。
     *
     * @param id                 礼品卡主键 ID
     * @param redirectAttributes 重定向提示属性
     * @return 重定向至礼品卡管理页
     */
    @PostMapping(ApiPathConstants.GIFT_CARD_DISABLE_SUB)
    public String disableGiftCard(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            giftCardService.disableCard(id);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                    MessageConstants.FLASH_GIFT_CARD_DISABLED);
        } catch (RuntimeException ex) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, ex.getMessage());
        }
        return ApiPathConstants.REDIRECT_GIFT_CARDS;
    }
}
