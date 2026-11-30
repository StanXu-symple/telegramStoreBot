package com.tgstore.controller.admin;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.model.entity.Announcement;
import com.tgstore.model.enums.AnnouncementType;
import com.tgstore.service.AnnouncementService;
import com.tgstore.service.TgUserService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 管理端商城公告管理控制器。
 * <p>对应 Jk Digital 的“最新动态”：管理员创建新品、补货、降价、闪购或通用公告，
 * 可一键广播推送至全部机器人用户（关闭通知的用户会被跳过）。</p>
 */
@Controller
@RequestMapping(ApiPathConstants.ADMIN_ANNOUNCEMENTS)
public class AdminAnnouncementController {

    private final AnnouncementService announcementService;
    private final TgUserService tgUserService;

    public AdminAnnouncementController(AnnouncementService announcementService, TgUserService tgUserService) {
        this.announcementService = announcementService;
        this.tgUserService = tgUserService;
    }

    /**
     * 公告列表与新建表单。
     */
    @GetMapping
    public String announcementsPage(Model model) {
        model.addAttribute(AdminViewConstants.ATTR_ANNOUNCEMENTS, announcementService.listAllAnnouncements());
        model.addAttribute(AdminViewConstants.ATTR_ANNOUNCEMENT_TYPES, AnnouncementType.values());
        return AdminViewConstants.VIEW_ANNOUNCEMENTS;
    }

    /**
     * 创建公告。
     */
    @PostMapping(ApiPathConstants.ANNOUNCEMENT_SAVE_SUB)
    public String saveAnnouncement(@RequestParam(defaultValue = "GENERAL") AnnouncementType type,
                                   @RequestParam(defaultValue = "") String title,
                                   @RequestParam(defaultValue = "") String content,
                                   RedirectAttributes redirectAttributes) {
        try {
            announcementService.createAnnouncement(type, title, content);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                    MessageConstants.FLASH_ANNOUNCEMENT_SAVED);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_ANNOUNCEMENTS;
    }

    /**
     * 删除公告。
     */
    @PostMapping(ApiPathConstants.ANNOUNCEMENT_DELETE_SUB)
    public String deleteAnnouncement(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        announcementService.deleteAnnouncement(id);
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                MessageConstants.FLASH_ANNOUNCEMENT_DELETED);
        return ApiPathConstants.REDIRECT_ANNOUNCEMENTS;
    }

    /**
     * 广播推送公告至全部机器人用户。
     */
    @PostMapping(ApiPathConstants.ANNOUNCEMENT_PUBLISH_SUB)
    public String publishAnnouncement(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        Announcement announcement = announcementService.getById(id);
        if (announcement == null) {
            return ApiPathConstants.REDIRECT_ANNOUNCEMENTS;
        }
        int sent = announcementService.broadcast(announcement);
        int total = tgUserService.listAllUsers().size();
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                String.format(MessageConstants.FLASH_ANNOUNCEMENT_PUBLISHED_FMT, sent, total));
        return ApiPathConstants.REDIRECT_ANNOUNCEMENTS;
    }
}
