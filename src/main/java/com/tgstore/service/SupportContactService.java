package com.tgstore.service;

import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.DataDirConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.constant.ShopViewConstants;
import com.tgstore.model.enums.SupportChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 多渠道售后客服联系方式（QQ / 微信 / Telegram）与二维码图片持久化编排服务。
 * <p>核心职责边界：
 * 1. 管理后台统一维护三种渠道的启用开关、联系账号与二维码图片（持久化于数据卷 uploads/support-qrcodes）；
 * 2. Web 前台商城同时聚合展示所有已启用且已配置（账号或二维码任一或同时存在）的渠道；
 * 3. Telegram 机器人严格遵循渠道隔离原则，仅读取并暴露 {@link SupportChannel#TELEGRAM} 渠道信息，绝不透出 QQ 或微信配置。</p>
 */
@Service
public class SupportContactService {

    private static final Logger log = LoggerFactory.getLogger(SupportContactService.class);

    /** PNG 文件头魔数字节序列 */
    private static final byte[] PNG_MAGIC = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    /** JPEG 文件头魔数字节序列 */
    private static final byte[] JPEG_MAGIC = {
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF
    };

    /** WEBP 格式签名在文件头中的起始字节偏移量 */
    private static final int WEBP_SIGNATURE_OFFSET = 8;

    /** WEBP 格式签名在文件头中的字节长度 */
    private static final int WEBP_SIGNATURE_LENGTH = 4;

    /** GIF 文件头魔数 ASCII 字节长度 */
    private static final int GIF_HEADER_LENGTH = 6;

    private final SystemSettingService settingService;
    private final Path qrStorageDir;
    private final SecureRandom secureRandom = new SecureRandom();

    public SupportContactService(
            SystemSettingService settingService,
            @Value("${" + DataDirConstants.PROP_DATA_DIR + ":" + DataDirConstants.DEFAULT_DATA_DIR + "}") String dataDir) {
        this.settingService = settingService;
        this.qrStorageDir = Paths.get(dataDir)
                .toAbsolutePath()
                .normalize()
                .resolve(DataDirConstants.SUBDIR_UPLOADS)
                .resolve(DataDirConstants.SUBDIR_SUPPORT_QRCODES);
    }

    /**
     * 原子校验并保存管理后台提交的三渠道售后客服配置（含可选二维码上传与移除）。
     *
     * @param submissions 三种渠道各自的表单提交项映射
     * @param webNote     Web 商城专属售后补充说明
     */
    public void saveSupportSettings(Map<SupportChannel, ChannelSubmission> submissions, String webNote) {
        String cleanNote = webNote == null ? SettingKeyConstants.EMPTY : webNote.trim();
        if (cleanNote.length() > ShopViewConstants.SUPPORT_NOTE_MAX_LENGTH) {
            throw new IllegalArgumentException(MessageConstants.ERR_SUPPORT_NOTE_TOO_LONG);
        }

        // 第一阶段：在写入磁盘或修改配置前，先完整校验所有文本长度与上传图片的真实二进制格式，防止部分写入
        Map<SupportChannel, ValidatedUpload> validatedUploads = new LinkedHashMap<>();
        for (SupportChannel channel : SupportChannel.values()) {
            ChannelSubmission sub = submissions.get(channel);
            if (sub == null) {
                continue;
            }
            String cleanAccount = sub.account() == null ? SettingKeyConstants.EMPTY : sub.account().trim();
            if (cleanAccount.length() > ShopViewConstants.SUPPORT_ACCOUNT_MAX_LENGTH) {
                throw new IllegalArgumentException(MessageConstants.ERR_SUPPORT_ACCOUNT_TOO_LONG);
            }
            MultipartFile file = sub.qrFile();
            if (file != null && !file.isEmpty()) {
                validatedUploads.put(channel, validateAndReadQrImage(file));
            }
        }

        // 第二阶段：落盘新上传的二维码图片，按需清理被替换或显式移除的旧图片，并批量热更新 sys_setting
        ensureQrDirectoryExists();
        Map<String, String> settingUpdates = new LinkedHashMap<>();
        for (SupportChannel channel : SupportChannel.values()) {
            ChannelSubmission sub = submissions.get(channel);
            if (sub == null) {
                continue;
            }
            String cleanAccount = sub.account() == null ? SettingKeyConstants.EMPTY : sub.account().trim();
            String oldStoredFile = settingService.getRaw(channel.getQrCodeKey()).trim();
            String nextStoredFile = oldStoredFile;

            ValidatedUpload upload = validatedUploads.get(channel);
            if (upload != null) {
                nextStoredFile = writeQrImageFile(channel, upload);
                if (!oldStoredFile.isEmpty() && !oldStoredFile.equals(nextStoredFile)) {
                    deleteQrFileQuietly(oldStoredFile);
                }
            } else if (sub.clearQr()) {
                if (!oldStoredFile.isEmpty()) {
                    deleteQrFileQuietly(oldStoredFile);
                }
                nextStoredFile = SettingKeyConstants.EMPTY;
            }

            settingUpdates.put(channel.getEnabledKey(), String.valueOf(sub.enabled()));
            settingUpdates.put(channel.getAccountKey(), cleanAccount);
            settingUpdates.put(channel.getQrCodeKey(), nextStoredFile);
        }
        settingUpdates.put(SettingKeyConstants.SUPPORT_WEB_NOTE, cleanNote);

        settingService.updateSettings(settingUpdates, SettingKeyConstants.CATEGORY_SUPPORT);
    }

    /**
     * 获取 Web 前台商城当前全部已生效的售后客服渠道列表（QQ、微信、Telegram 可同时生效，账号与二维码可同时展示）。
     *
     * @return 已生效的 Web 客服渠道视图列表
     */
    public List<WebSupportChannelView> listActiveWebChannels() {
        List<WebSupportChannelView> result = new ArrayList<>();
        for (SupportChannel channel : SupportChannel.values()) {
            if (!settingService.getBoolean(channel.getEnabledKey(), true)) {
                continue;
            }
            String account = settingService.getRaw(channel.getAccountKey()).trim();
            String qrStoredName = resolveExistingQrFilename(channel);
            // 仅当账号与二维码均未配置时视为未生效，任一存在或两者并存均立即对前台生效
            if (account.isEmpty() && qrStoredName.isEmpty()) {
                continue;
            }
            String qrCodeUrl = qrStoredName.isEmpty()
                    ? SettingKeyConstants.EMPTY
                    : String.format(ApiPathConstants.SHOP_SUPPORT_QRCODE_URL_FMT, channel.getCode(), qrStoredName);
            String actionUrl = channel == SupportChannel.TELEGRAM
                    ? resolveTelegramActionUrl(account)
                    : SettingKeyConstants.EMPTY;

            result.add(new WebSupportChannelView(
                    channel.name(),
                    channel.getCode(),
                    channel.getLabel(),
                    channel.getAccountLabel(),
                    account,
                    qrCodeUrl,
                    actionUrl
            ));
        }
        return result;
    }

    /**
     * 获取 Web 前台商城专属售后补充说明文案。
     *
     * @return 售后补充说明（未配置时为空串）
     */
    public String getWebSupportNote() {
        return settingService.getRaw(SettingKeyConstants.SUPPORT_WEB_NOTE).trim();
    }

    /**
     * 生成面向 Web 前台纯文本兼容字段（supportContact）的聚合摘要。
     *
     * @return 汇总全部已生效渠道的简洁说明文本
     */
    public String buildWebSupportSummary() {
        List<WebSupportChannelView> channels = listActiveWebChannels();
        String note = getWebSupportNote();
        if (channels.isEmpty()) {
            return note.isEmpty() ? MessageConstants.WEB_SUPPORT_UNCONFIGURED_FALLBACK : note;
        }
        List<String> parts = new ArrayList<>();
        for (WebSupportChannelView ch : channels) {
            if (!ch.account().isEmpty()) {
                parts.add(ch.label() + "：" + ch.account());
            } else {
                parts.add(ch.label() + "：" + MessageConstants.WEB_SUPPORT_QR_ONLY_DESC);
            }
        }
        String joined = String.join(MessageConstants.WEB_SUPPORT_SUMMARY_SEP, parts);
        return note.isEmpty() ? joined : joined + "\n" + note;
    }

    /**
     * 获取专供 Telegram 机器人展示的客服配置视图。
     * <p>强制隔离规则：机器人端仅读取 {@link SupportChannel#TELEGRAM} 渠道配置，
     * 绝不读取或拼接 QQ、微信及 Web 端补充文案。</p>
     *
     * @return Telegram 专属客服状态视图
     */
    public TelegramSupportView getTelegramBotSupport() {
        boolean enabled = settingService.getBoolean(SupportChannel.TELEGRAM.getEnabledKey(), true);
        if (!enabled) {
            return new TelegramSupportView(false, SettingKeyConstants.EMPTY, SettingKeyConstants.EMPTY, false);
        }
        String account = settingService.getRaw(SupportChannel.TELEGRAM.getAccountKey()).trim();
        boolean hasQrCode = !resolveExistingQrFilename(SupportChannel.TELEGRAM).isEmpty();
        if (account.isEmpty() && !hasQrCode) {
            return new TelegramSupportView(false, SettingKeyConstants.EMPTY, SettingKeyConstants.EMPTY, false);
        }
        String actionUrl = resolveTelegramActionUrl(account);
        return new TelegramSupportView(true, account, actionUrl, hasQrCode);
    }

    /**
     * 加载指定渠道已启用状态下的公开二维码图片二进制内容（供 Web 商城接口与 Telegram 机器人发图使用）。
     * <p>当对应渠道开关关闭时立即返回空，确保停用渠道后外部无法继续读取二维码。</p>
     *
     * @param channelCode 渠道编码（qq / wechat / telegram）
     * @return 二维码图片内容及 MIME 类型
     */
    public Optional<QrCodeBinary> loadActiveQrCodeForPublic(String channelCode) {
        Optional<SupportChannel> channelOpt = SupportChannel.fromCode(channelCode);
        if (channelOpt.isEmpty()) {
            return Optional.empty();
        }
        SupportChannel channel = channelOpt.get();
        if (!settingService.getBoolean(channel.getEnabledKey(), true)) {
            return Optional.empty();
        }
        return readStoredQrBinary(channel);
    }

    /**
     * 加载指定渠道当前已保存的二维码图片二进制内容（供管理后台设置页预览，不受渠道开关暂停影响）。
     *
     * @param channelCode 渠道编码（qq / wechat / telegram）
     * @return 二维码图片内容及 MIME 类型
     */
    public Optional<QrCodeBinary> loadQrCodeForAdmin(String channelCode) {
        return SupportChannel.fromCode(channelCode).flatMap(this::readStoredQrBinary);
    }

    /**
     * 解析 Telegram 客服账号字符串对应的可点击 https://t.me/ 跳转地址。
     */
    String resolveTelegramActionUrl(String rawAccount) {
        if (rawAccount == null || rawAccount.isBlank()) {
            return SettingKeyConstants.EMPTY;
        }
        String trimmed = rawAccount.trim();
        if (trimmed.startsWith(ShopViewConstants.TELEGRAM_ME_PREFIX)
                && trimmed.length() > ShopViewConstants.TELEGRAM_ME_PREFIX.length()) {
            return trimmed;
        }
        if (trimmed.startsWith(ShopViewConstants.TELEGRAM_HTTP_ME_PREFIX)
                && trimmed.length() > ShopViewConstants.TELEGRAM_HTTP_ME_PREFIX.length()) {
            return ShopViewConstants.TELEGRAM_ME_PREFIX
                    + trimmed.substring(ShopViewConstants.TELEGRAM_HTTP_ME_PREFIX.length());
        }
        if (trimmed.startsWith(ShopViewConstants.TELEGRAM_BARE_ME_PREFIX)
                && trimmed.length() > ShopViewConstants.TELEGRAM_BARE_ME_PREFIX.length()) {
            return ShopViewConstants.HTTPS_SCHEME_PREFIX + trimmed;
        }
        if (trimmed.matches(ShopViewConstants.TELEGRAM_HANDLE_REGEX)) {
            String handle = trimmed.startsWith(ShopViewConstants.TELEGRAM_HANDLE_PREFIX)
                    ? trimmed.substring(ShopViewConstants.TELEGRAM_HANDLE_PREFIX.length())
                    : trimmed;
            return ShopViewConstants.TELEGRAM_ME_PREFIX + handle;
        }
        return SettingKeyConstants.EMPTY;
    }

    private String resolveExistingQrFilename(SupportChannel channel) {
        String storedName = settingService.getRaw(channel.getQrCodeKey()).trim();
        if (storedName.isEmpty() || !storedName.matches(DataDirConstants.SAFE_QRCODE_FILENAME_REGEX)) {
            return SettingKeyConstants.EMPTY;
        }
        Path filePath = qrStorageDir.resolve(storedName).normalize();
        if (!filePath.startsWith(qrStorageDir) || !Files.isRegularFile(filePath)) {
            return SettingKeyConstants.EMPTY;
        }
        return storedName;
    }

    private Optional<QrCodeBinary> readStoredQrBinary(SupportChannel channel) {
        String storedName = resolveExistingQrFilename(channel);
        if (storedName.isEmpty()) {
            return Optional.empty();
        }
        Path filePath = qrStorageDir.resolve(storedName).normalize();
        try {
            byte[] bytes = Files.readAllBytes(filePath);
            String mimeType = resolveMimeTypeByFilename(storedName);
            return Optional.of(new QrCodeBinary(storedName, mimeType, bytes));
        } catch (IOException e) {
            log.warn("读取渠道 {} 的客服二维码文件失败: {}", channel.getCode(), e.getMessage());
            return Optional.empty();
        }
    }

    /**
     * 校验上传文件大小并通过文件头魔数识别真实光栅图片类型（显式拒绝 SVG/HTML 等可执行载体防存储型 XSS）。
     */
    private ValidatedUpload validateAndReadQrImage(MultipartFile file) {
        if (file.getSize() > DataDirConstants.MAX_SUPPORT_QRCODE_BYTES) {
            throw new IllegalArgumentException(MessageConstants.ERR_SUPPORT_QRCODE_TOO_LARGE);
        }
        final byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new IllegalStateException(MessageConstants.ERR_SUPPORT_QRCODE_SAVE_FAILED, e);
        }
        if (bytes.length < DataDirConstants.MIN_IMAGE_HEADER_BYTES
                || bytes.length > DataDirConstants.MAX_SUPPORT_QRCODE_BYTES) {
            throw new IllegalArgumentException(bytes.length > DataDirConstants.MAX_SUPPORT_QRCODE_BYTES
                    ? MessageConstants.ERR_SUPPORT_QRCODE_TOO_LARGE
                    : MessageConstants.ERR_SUPPORT_QRCODE_FORMAT_INVALID);
        }
        if (startsWithMagic(bytes, PNG_MAGIC)) {
            return new ValidatedUpload(bytes, DataDirConstants.EXT_PNG, DataDirConstants.MIME_IMAGE_PNG);
        }
        if (startsWithMagic(bytes, JPEG_MAGIC)) {
            return new ValidatedUpload(bytes, DataDirConstants.EXT_JPG, DataDirConstants.MIME_IMAGE_JPEG);
        }
        String header6 = new String(bytes, 0, GIF_HEADER_LENGTH, StandardCharsets.US_ASCII);
        if (DataDirConstants.GIF87A_HEADER_ASCII.equals(header6)
                || DataDirConstants.GIF89A_HEADER_ASCII.equals(header6)) {
            return new ValidatedUpload(bytes, DataDirConstants.EXT_GIF, DataDirConstants.MIME_IMAGE_GIF);
        }
        String riff = new String(bytes, 0, WEBP_SIGNATURE_LENGTH, StandardCharsets.US_ASCII);
        String webp = new String(bytes, WEBP_SIGNATURE_OFFSET, WEBP_SIGNATURE_LENGTH, StandardCharsets.US_ASCII);
        if (DataDirConstants.RIFF_HEADER_ASCII.equals(riff)
                && DataDirConstants.WEBP_SIGNATURE_ASCII.equals(webp)) {
            return new ValidatedUpload(bytes, DataDirConstants.EXT_WEBP, DataDirConstants.MIME_IMAGE_WEBP);
        }
        throw new IllegalArgumentException(MessageConstants.ERR_SUPPORT_QRCODE_FORMAT_INVALID);
    }

    private boolean startsWithMagic(byte[] data, byte[] magic) {
        if (data.length < magic.length) {
            return false;
        }
        for (int i = 0; i < magic.length; i++) {
            if (data[i] != magic[i]) {
                return false;
            }
        }
        return true;
    }

    private void ensureQrDirectoryExists() {
        try {
            Files.createDirectories(qrStorageDir);
        } catch (IOException e) {
            throw new IllegalStateException(MessageConstants.ERR_SUPPORT_QRCODE_SAVE_FAILED, e);
        }
    }

    private String writeQrImageFile(SupportChannel channel, ValidatedUpload upload) {
        byte[] rand = new byte[DataDirConstants.QRCODE_RANDOM_BYTES];
        secureRandom.nextBytes(rand);
        String filename = channel.getCode()
                + DataDirConstants.QRCODE_FILENAME_SEP
                + System.currentTimeMillis()
                + DataDirConstants.QRCODE_FILENAME_SEP
                + HexFormat.of().formatHex(rand)
                + upload.extension();
        Path target = qrStorageDir.resolve(filename).normalize();
        if (!target.startsWith(qrStorageDir)) {
            throw new IllegalStateException(MessageConstants.ERR_SUPPORT_QRCODE_SAVE_FAILED);
        }
        try {
            Files.write(target, upload.bytes());
            return filename;
        } catch (IOException e) {
            throw new IllegalStateException(MessageConstants.ERR_SUPPORT_QRCODE_SAVE_FAILED, e);
        }
    }

    private void deleteQrFileQuietly(String storedName) {
        if (storedName == null || !storedName.matches(DataDirConstants.SAFE_QRCODE_FILENAME_REGEX)) {
            return;
        }
        Path target = qrStorageDir.resolve(storedName).normalize();
        if (!target.startsWith(qrStorageDir)) {
            return;
        }
        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            log.warn("清理旧客服二维码文件 {} 失败: {}", storedName, e.getMessage());
        }
    }

    private String resolveMimeTypeByFilename(String filename) {
        if (filename.endsWith(DataDirConstants.EXT_PNG)) {
            return DataDirConstants.MIME_IMAGE_PNG;
        }
        if (filename.endsWith(DataDirConstants.EXT_JPG)) {
            return DataDirConstants.MIME_IMAGE_JPEG;
        }
        if (filename.endsWith(DataDirConstants.EXT_GIF)) {
            return DataDirConstants.MIME_IMAGE_GIF;
        }
        return DataDirConstants.MIME_IMAGE_WEBP;
    }

    /**
     * 管理后台单渠道表单提交参数载体。
     *
     * @param enabled 是否启用该渠道
     * @param account 联系账号文本
     * @param qrFile  新上传的二维码图片文件（未选择新图片时为空）
     * @param clearQr 是否移除当前已上传的二维码图片
     */
    public record ChannelSubmission(
            boolean enabled,
            String account,
            MultipartFile qrFile,
            boolean clearQr
    ) {
    }

    /**
     * 面向 Web 前台商城展示的单个已生效客服渠道视图。
     *
     * @param channel      渠道枚举名（QQ / WECHAT / TELEGRAM）
     * @param code         渠道小写标识（qq / wechat / telegram）
     * @param label        渠道中文名称
     * @param accountLabel 账号字段简称
     * @param account      联系账号（未配置账号仅配置二维码时为空串）
     * @param qrCodeUrl    二维码图片访问 URL（未配置二维码仅配置账号时为空串）
     * @param actionUrl    可选一键跳转直链（如 Telegram https://t.me/...）
     */
    public record WebSupportChannelView(
            String channel,
            String code,
            String label,
            String accountLabel,
            String account,
            String qrCodeUrl,
            String actionUrl
    ) {
    }

    /**
     * 专供 Telegram 机器人消费的客服渠道状态视图（严格只含 Telegram 渠道）。
     *
     * @param active    是否已启用且配置了至少一种联系方式（账号或二维码）
     * @param account   Telegram 账号或链接文本
     * @param actionUrl 可选 https://t.me/... 直达链接
     * @param hasQrCode 是否已配置有效的 Telegram 客服二维码图片
     */
    public record TelegramSupportView(
            boolean active,
            String account,
            String actionUrl,
            boolean hasQrCode
    ) {
    }

    /**
     * 已校验读取的客服二维码二进制数据载体。
     *
     * @param filename    存储文件名
     * @param contentType 图片 MIME 类型
     * @param bytes       图片字节数组
     */
    public record QrCodeBinary(
            String filename,
            String contentType,
            byte[] bytes
    ) {
    }

    private record ValidatedUpload(byte[] bytes, String extension, String mimeType) {
    }
}
