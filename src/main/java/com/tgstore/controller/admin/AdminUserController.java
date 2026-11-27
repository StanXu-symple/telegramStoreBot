package com.tgstore.controller.admin;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.model.entity.TgUser;
import com.tgstore.model.enums.BalanceLogType;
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
 * 管理端 Telegram 用户列表、余额调账与封禁状态控制控制器。
 */
@Controller
@RequestMapping(ApiPathConstants.ADMIN_USERS)
public class AdminUserController {

    private final TgUserService tgUserService;

    public AdminUserController(TgUserService tgUserService) {
        this.tgUserService = tgUserService;
    }

    /**
     * 展示用户列表与全站最近余额变动流水。
     */
    @GetMapping
    public String listUsers(Model model) {
        List<TgUser> users = tgUserService.listAllUsers();
        Map<Long, TgUser> userMap = new HashMap<>();
        for (TgUser u : users) {
            userMap.put(u.getId(), u);
        }
        model.addAttribute(AdminViewConstants.ATTR_USERS, users);
        model.addAttribute(AdminViewConstants.ATTR_USER_MAP, userMap);
        model.addAttribute(AdminViewConstants.ATTR_BALANCE_LOGS, tgUserService.listLatestBalanceLogs());
        return AdminViewConstants.VIEW_USERS;
    }

    /**
     * 对指定用户执行手工加款或扣款。
     */
    @PostMapping(ApiPathConstants.USER_BALANCE_SUB)
    public String adjustBalance(@PathVariable Long id,
                                @RequestParam BigDecimal amount,
                                @RequestParam(required = false) String remark,
                                RedirectAttributes redirectAttributes) {
        try {
            String finalRemark = (remark == null || remark.isBlank())
                    ? MessageConstants.REMARK_ADMIN_BALANCE_ADJUST : remark.trim();
            tgUserService.changeBalance(id, amount, BalanceLogType.ADMIN_ADJUST,
                    AdminViewConstants.ADMIN_ADJUST_REF, finalRemark);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_USER_BALANCE_ADJUSTED);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_USERS;
    }

    /**
     * 切换用户正常/封禁状态。
     */
    @PostMapping(ApiPathConstants.USER_TOGGLE_STATUS_SUB)
    public String toggleStatus(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            tgUserService.toggleStatus(id);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_USER_STATUS_UPDATED);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_USERS;
    }
}
