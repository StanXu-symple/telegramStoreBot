package com.tgstore.service;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.model.entity.Announcement;
import com.tgstore.model.enums.AnnouncementType;
import com.tgstore.repository.AnnouncementRepository;
import com.tgstore.repository.TgUserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 商城公告服务。
 * <p>对应 Jk Digital 的“最新动态”：新品上架、补货、降价、闪购与通用公告。
 * 管理员在后台创建公告后可一键广播推送至全部机器人用户（广播时关闭了通知
 * 的用户会被跳过；推送节奏由调用方按机器人限速控制）。</p>
 */
@Service
public class AnnouncementService {

    private final AnnouncementRepository announcementRepository;
    private final TgUserRepository tgUserRepository;
    private final LanguageService languageService;
    private final TelegramNotifier telegramNotifier;

    public AnnouncementService(AnnouncementRepository announcementRepository,
                               TgUserRepository tgUserRepository,
                               LanguageService languageService,
                               TelegramNotifier telegramNotifier) {
        this.announcementRepository = announcementRepository;
        this.tgUserRepository = tgUserRepository;
        this.languageService = languageService;
        this.telegramNotifier = telegramNotifier;
    }

    /**
     * 创建公告。
     *
     * @param type    公告类型
     * @param title   公告标题
     * @param content 公告正文
     * @return 新建的公告
     */
    @Transactional
    public Announcement createAnnouncement(AnnouncementType type, String title, String content) {
        String normalizedContent = normalizeAndValidateAnnouncement(title, content);
        Announcement announcement = new Announcement();
        announcement.setType(type == null ? AnnouncementType.GENERAL : type);
        announcement.setTitle(title.trim());
        announcement.setContent(normalizedContent);
        announcement.setEnabled(true);
        announcement.setCreatedAt(LocalDateTime.now());
        return announcementRepository.save(announcement);
    }

    /**
     * 新增或编辑公告（id 为空时创建新公告，非空时更新既有公告的类型、标题与 Markdown 正文）。
     *
     * @param id      可选公告主键 ID
     * @param type    公告类型
     * @param title   公告标题
     * @param content 公告正文（支持 Markdown / Typora 格式）
     * @return 保存后的公告
     */
    @Transactional
    public Announcement saveAnnouncement(Long id, AnnouncementType type, String title, String content) {
        if (id == null) {
            return createAnnouncement(type, title, content);
        }
        String normalizedContent = normalizeAndValidateAnnouncement(title, content);
        Announcement announcement = announcementRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(MessageConstants.ERR_ANNOUNCEMENT_NOT_FOUND + id));
        announcement.setType(type == null ? AnnouncementType.GENERAL : type);
        announcement.setTitle(title.trim());
        announcement.setContent(normalizedContent);
        return announcementRepository.save(announcement);
    }

    /**
     * 批量提取公告列表的无 Markdown 语法纯文本摘要映射（供管理后台列表干净预览）。
     *
     * @param announcements 公告列表
     * @return 公告 ID -> 纯文本摘要映射
     */
    public Map<Long, String> getAnnouncementSummaryMap(List<Announcement> announcements) {
        if (announcements == null || announcements.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> summaryMap = new HashMap<>();
        for (Announcement announcement : announcements) {
            if (announcement.getId() != null) {
                summaryMap.put(announcement.getId(), TelegramTextUtil.extractPlainSummary(
                        announcement.getContent(), AdminViewConstants.ANNOUNCEMENT_SUMMARY_MAX_LENGTH));
            }
        }
        return summaryMap;
    }

    /**
     * 按主键查询公告。
     *
     * @param id 公告主键 ID
     * @return 公告或 null
     */
    public Announcement getById(Long id) {
        return announcementRepository.findById(id).orElse(null);
    }

    /**
     * 列出机器人端展示的启用中公告（最新在前）。
     *
     * @return 公告列表
     */
    public List<Announcement> listVisibleAnnouncements() {
        return announcementRepository.findByEnabledTrueOrderByCreatedAtDesc();
    }

    /**
     * 列出全部公告（管理后台使用，最新在前）。
     *
     * @return 公告列表
     */
    public List<Announcement> listAllAnnouncements() {
        return announcementRepository.findAllByOrderByCreatedAtDesc();
    }

    /**
     * 按关键词、公告类型与推送状态组合筛选公告（管理后台列表页查询使用）。
     *
     * @param keyword       可选关键词（模糊匹配公告标题与正文，忽略大小写）
     * @param type          可选公告类型（为空表示全部类型）
     * @param publishStatus 可选推送状态（{@link AdminViewConstants#PUBLISH_STATUS_PUBLISHED} /
     *                      {@link AdminViewConstants#PUBLISH_STATUS_UNPUBLISHED}，为空表示全部状态）
     * @return 符合条件的公告列表（按创建时间倒序）
     */
    public List<Announcement> searchAnnouncements(String keyword, AnnouncementType type, String publishStatus) {
        String normalizedKeyword = (keyword == null || keyword.isBlank())
                ? null : keyword.trim().toLowerCase(Locale.ROOT);
        String normalizedStatus = (publishStatus == null || publishStatus.isBlank())
                ? null : publishStatus.trim();

        List<Announcement> result = new ArrayList<>();
        for (Announcement announcement : listAllAnnouncements()) {
            if (type != null && type != announcement.getType()) {
                continue;
            }
            if (AdminViewConstants.PUBLISH_STATUS_PUBLISHED.equalsIgnoreCase(normalizedStatus)
                    && announcement.getPublishedAt() == null) {
                continue;
            }
            if (AdminViewConstants.PUBLISH_STATUS_UNPUBLISHED.equalsIgnoreCase(normalizedStatus)
                    && announcement.getPublishedAt() != null) {
                continue;
            }
            if (normalizedKeyword != null) {
                boolean titleHit = announcement.getTitle() != null
                        && announcement.getTitle().toLowerCase(Locale.ROOT).contains(normalizedKeyword);
                boolean contentHit = announcement.getContent() != null
                        && announcement.getContent().toLowerCase(Locale.ROOT).contains(normalizedKeyword);
                if (!titleHit && !contentHit) {
                    continue;
                }
            }
            result.add(announcement);
        }
        return result;
    }

    /**
     * 删除公告。
     *
     * @param id 公告主键 ID
     */
    @Transactional
    public void deleteAnnouncement(Long id) {
        announcementRepository.deleteById(id);
    }

    /**
     * 广播推送公告至全部机器人用户（跳过关闭通知的用户），并记录推送时间。
     * 调用方在循环内按机器人限速节流，本方法不对单条推送做延时。
     *
     * @param announcement 公告
     * @return 成功推送的用户数
     */
    @Transactional
    public int broadcast(Announcement announcement) {
        if (announcement == null) {
            return 0;
        }
        // 将公告标题与 Markdown 正文安全转换为受控 Telegram HTML，防止特殊符号导致推送报错或 HTML 注入
        String renderedBody = TelegramTextUtil.renderMarkdownToTelegramHtml(
                announcement.getContent(), OrderConstants.TG_ANNOUNCEMENT_MAX_LENGTH);
        String message = MessageConstants.TG_ANNOUNCEMENT_BROADCAST_PREFIX
                + "<b>" + TelegramTextUtil.escapeHtml(announcement.getTitle()) + "</b>\n\n"
                + renderedBody;
        int sent = 0;
        for (var user : tgUserRepository.findAll()) {
            // 跳过无正数 Telegram 私聊 ID 的 Web 游客档案及主动关闭通知的用户
            if (user.getTelegramId() == null || user.getTelegramId() <= 0L
                    || !languageService.notificationsEnabled(user.getId())) {
                continue;
            }
            try {
                telegramNotifier.notifyUser(user.getTelegramId(), message);
                sent++;
            } catch (Exception e) {
                // 单个用户推送失败不中断整批广播
            }
        }
        announcement.setPublishedAt(LocalDateTime.now());
        announcementRepository.save(announcement);
        return sent;
    }

    private String normalizeAndValidateAnnouncement(String title, String content) {
        if (title == null || title.isBlank() || content == null || content.isBlank()) {
            throw new IllegalArgumentException(MessageConstants.ERR_ANNOUNCEMENT_REQUIRED);
        }
        String normalized = content.replace("\r\n", OrderConstants.NEWLINE)
                .replace('\r', '\n')
                .trim();
        if (normalized.length() > AdminViewConstants.ANNOUNCEMENT_CONTENT_MAX_LENGTH) {
            throw new IllegalArgumentException(MessageConstants.ERR_ANNOUNCEMENT_CONTENT_TOO_LONG);
        }
        return normalized;
    }
}
