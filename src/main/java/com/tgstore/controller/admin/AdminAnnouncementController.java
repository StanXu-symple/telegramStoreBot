package com.tgstore.controller.admin;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.SettingKeyConstants;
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

import java.util.List;
import java.util.Locale;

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
     * 展示公告查询筛选栏、公告列表表格与新建/编辑弹框数据。
     *
     * @param keyword       可选关键词（匹配公告标题或正文）
     * @param type          可选公告类型筛选
     * @param publishStatus 可选推送状态筛选（PUBLISHED / UNPUBLISHED）
     * @param editId        可选待编辑公告 ID（兼容直链进入后自动弹出编辑弹框）
     * @param annTab        可选公告弹框默认激活 Tab（basic 基本信息 / detail 公告正文）
     * @param model         视图模型
     * @return 公告页模板名
     */
    @GetMapping
    public String announcementsPage(@RequestParam(required = false) String keyword,
                                    @RequestParam(required = false) AnnouncementType type,
                                    @RequestParam(required = false) String publishStatus,
                                    @RequestParam(required = false) Long editId,
                                    @RequestParam(required = false) String annTab,
                                    Model model) {
        List<Announcement> allAnnouncements = announcementService.listAllAnnouncements();
        List<Announcement> filteredAnnouncements = announcementService.searchAnnouncements(keyword, type, publishStatus);
        Announcement editing = editId != null ? announcementService.getById(editId) : null;
        String activeAnnTab = AdminViewConstants.PRODUCT_TAB_DETAIL.equalsIgnoreCase(annTab)
                ? AdminViewConstants.PRODUCT_TAB_DETAIL
                : AdminViewConstants.PRODUCT_TAB_BASIC;

        model.addAttribute(AdminViewConstants.ATTR_ANNOUNCEMENTS, filteredAnnouncements);
        model.addAttribute(AdminViewConstants.ATTR_ANNOUNCEMENT_SUMMARY_MAP,
                announcementService.getAnnouncementSummaryMap(filteredAnnouncements));
        model.addAttribute(AdminViewConstants.ATTR_TOTAL_COUNT, allAnnouncements.size());
        model.addAttribute(AdminViewConstants.ATTR_ANNOUNCEMENT_TYPES, AnnouncementType.values());
        model.addAttribute(AdminViewConstants.ATTR_KEYWORD, keyword == null ? SettingKeyConstants.EMPTY : keyword.trim());
        model.addAttribute(AdminViewConstants.ATTR_SELECTED_TYPE, type);
        model.addAttribute(AdminViewConstants.ATTR_SELECTED_PUBLISH_STATUS,
                publishStatus == null ? SettingKeyConstants.EMPTY : publishStatus.trim().toUpperCase(Locale.ROOT));
        model.addAttribute(AdminViewConstants.ATTR_EDITING, editing != null ? editing : new Announcement());
        model.addAttribute(AdminViewConstants.ATTR_OPEN_EDIT_MODAL, editing != null);
        model.addAttribute(AdminViewConstants.ATTR_ACTIVE_ANNOUNCEMENT_TAB, activeAnnTab);
        return AdminViewConstants.VIEW_ANNOUNCEMENTS;
    }

    /**
     * 新建或编辑公告。
     *
     * @param id                 可选公告主键 ID（为空表示新建）
     * @param type               公告类型
     * @param title              公告标题
     * @param content            公告正文
     * @param redirectAttributes 重定向提示属性
     * @return 重定向至公告列表页
     */
    @PostMapping(ApiPathConstants.ANNOUNCEMENT_SAVE_SUB)
    public String saveAnnouncement(@RequestParam(required = false) Long id,
                                   @RequestParam(defaultValue = AdminViewConstants.DEFAULT_ANNOUNCEMENT_TYPE) AnnouncementType type,
                                   @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String title,
                                   @RequestParam(defaultValue = SettingKeyConstants.EMPTY) String content,
                                   RedirectAttributes redirectAttributes) {
        try {
            announcementService.saveAnnouncement(id, type, title, content);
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
