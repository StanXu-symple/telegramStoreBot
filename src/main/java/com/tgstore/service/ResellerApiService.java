package com.tgstore.service;

import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.ResellerApiKey;
import com.tgstore.repository.ResellerApiKeyRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 分销商 API 密钥服务。
 * <p>用户在机器人“API 权限”页生成调用密钥，用于调用对外分销商 API。
 * 密钥原文仅在生成当时展示一次，数据库只存 HMAC-SHA-256 摘要与固定前缀
 * {@code tgk_}（展示用，不含密钥随机部分），原文不落库。调用时按摘要比对，
 * 并校验启用状态与过期时间。</p>
 * <p>摘要算法：pepper 由环境变量 {@code RESELLER_KEY_PEPPER} 提供时使用
 * HMAC-SHA-256；未配置时回落到旧版无盐 SHA-256（仅为兼容历史密钥，启动后
 * 会记一条告警）。配置 pepper 后，旧版 SHA-256 密钥在首次校验成功时自动
 * 升级为 HMAC 摘要，无需人工轮换。</p>
 */
@Service
public class ResellerApiService {

    private static final Logger log = LoggerFactory.getLogger(ResellerApiService.class);

    /** 分销商 API 密钥 pepper 的环境变量名（绝不能提交进仓库或写入配置文件） */
    private static final String PEPPER_ENV_VAR = "RESELLER_KEY_PEPPER";

    private static final AtomicBoolean PEPPER_WARNING_LOGGED = new AtomicBoolean(false);

    private final ResellerApiKeyRepository resellerApiKeyRepository;
    private final SystemSettingService settingService;

    public ResellerApiService(ResellerApiKeyRepository resellerApiKeyRepository, SystemSettingService settingService) {
        this.resellerApiKeyRepository = resellerApiKeyRepository;
        this.settingService = settingService;
    }

    /**
     * 生成新的分销商 API 密钥（永不过期）。
     *
     * @param tgUserId 用户主键 ID
     * @param name     密钥备注名称
     * @return 密钥原文（仅本次返回，调用方须立即展示给用户）
     */
    @Transactional
    public String createApiKey(Long tgUserId, String name) {
        return createApiKey(tgUserId, name, null);
    }

    /**
     * 生成新的分销商 API 密钥。
     *
     * @param tgUserId  用户主键 ID
     * @param name      密钥备注名称
     * @param expiresAt 过期时间（为空表示永不过期）
     * @return 密钥原文（仅本次返回，调用方须立即展示给用户）
     */
    @Transactional
    public String createApiKey(Long tgUserId, String name, LocalDateTime expiresAt) {
        String rawKey = generateRawKey();
        ResellerApiKey apiKey = new ResellerApiKey();
        apiKey.setTgUserId(tgUserId);
        apiKey.setKeyHash(hashKey(rawKey));
        apiKey.setKeyPrefix(rawKey.substring(0, MessageConstants.RESELLER_KEY_DISPLAY_PREFIX_LENGTH));
        apiKey.setName(name == null || name.isBlank() ? null : name.trim());
        apiKey.setEnabled(true);
        apiKey.setCreatedAt(LocalDateTime.now());
        apiKey.setExpiresAt(expiresAt);
        resellerApiKeyRepository.save(apiKey);
        return rawKey;
    }

    /**
     * 轮换指定密钥：停用旧密钥并生成一支同名、同过期时间的新密钥。
     *
     * @param tgUserId 用户主键 ID
     * @param keyId    待轮换密钥主键 ID
     * @return 新密钥原文（仅本次返回）；密钥不存在或非本人时返回空
     */
    @Transactional
    public Optional<String> rotateApiKey(Long tgUserId, Long keyId) {
        Optional<ResellerApiKey> found = resellerApiKeyRepository.findById(keyId);
        if (found.isEmpty() || !found.get().getTgUserId().equals(tgUserId)) {
            return Optional.empty();
        }
        ResellerApiKey oldKey = found.get();
        oldKey.setEnabled(false);
        resellerApiKeyRepository.save(oldKey);
        return Optional.of(createApiKey(tgUserId, oldKey.getName(), oldKey.getExpiresAt()));
    }

    /**
     * 列出某用户的全部密钥（最新在前）。
     *
     * @param tgUserId 用户主键 ID
     * @return 密钥列表
     */
    public List<ResellerApiKey> listApiKeys(Long tgUserId) {
        return resellerApiKeyRepository.findByTgUserIdOrderByCreatedAtDesc(tgUserId);
    }

    /**
     * 停用指定密钥（仅限本人操作）。
     *
     * @param tgUserId 用户主键 ID
     * @param keyId    密钥主键 ID
     * @return 是否停用成功
     */
    @Transactional
    public boolean revokeApiKey(Long tgUserId, Long keyId) {
        Optional<ResellerApiKey> found = resellerApiKeyRepository.findById(keyId);
        if (found.isEmpty() || !found.get().getTgUserId().equals(tgUserId)) {
            return false;
        }
        ResellerApiKey apiKey = found.get();
        apiKey.setEnabled(false);
        resellerApiKeyRepository.save(apiKey);
        return true;
    }

    /**
     * 校验调用方提交的 API 密钥：分销商 API 未启用、密钥不存在、已停用或已过期
     * 均返回空。校验通过时更新最近使用时间。
     * <p>配置 pepper 后，仍以旧版无盐 SHA-256 摘要命中的历史密钥会在本次校验
     * 成功后自动升级为 HMAC 摘要。</p>
     *
     * @param rawKey 调用方提交的密钥原文
     * @return 校验通过的密钥实体，校验失败返回空
     */
    @Transactional
    public Optional<ResellerApiKey> validateApiKey(String rawKey) {
        if (rawKey == null || rawKey.isBlank()
                || !settingService.getBoolean(SettingKeyConstants.RESELLER_ENABLED, true)) {
            return Optional.empty();
        }
        String trimmed = rawKey.trim();
        Optional<ResellerApiKey> found = resellerApiKeyRepository.findByKeyHash(hashKey(trimmed));
        boolean legacyUpgraded = false;
        if (found.isEmpty() && isPepperConfigured()) {
            // 兼容旧版无盐 SHA-256 摘要：命中后升级为 HMAC 摘要
            found = resellerApiKeyRepository.findByKeyHash(sha256Hex(trimmed));
            if (found.isPresent()) {
                found.get().setKeyHash(hashKey(trimmed));
                legacyUpgraded = true;
            }
        }
        if (found.isEmpty() || !Boolean.TRUE.equals(found.get().getEnabled())) {
            return Optional.empty();
        }
        ResellerApiKey apiKey = found.get();
        if (apiKey.getExpiresAt() != null && apiKey.getExpiresAt().isBefore(LocalDateTime.now())) {
            return Optional.empty();
        }
        apiKey.setLastUsedAt(LocalDateTime.now());
        resellerApiKeyRepository.save(apiKey);
        if (legacyUpgraded) {
            log.info("分销商 API 密钥摘要已从旧版 SHA-256 升级为 HMAC-SHA-256（密钥 ID {}）", apiKey.getId());
        }
        return Optional.of(apiKey);
    }

    /**
     * 取分销商 API 文档地址（管理后台可配，默认指向内置文档占位接口）。
     *
     * @return 文档地址
     */
    public String docsUrl() {
        return settingService.get(SettingKeyConstants.RESELLER_DOCS_URL,
                SettingKeyConstants.DEFAULT_RESELLER_DOCS_URL);
    }

    private String generateRawKey() {
        byte[] bytes = new byte[MessageConstants.RESELLER_KEY_RANDOM_HEX_LENGTH / 2];
        new SecureRandom().nextBytes(bytes);
        return MessageConstants.RESELLER_KEY_PREFIX + HexFormat.of().formatHex(bytes);
    }

    /**
     * 计算密钥摘要：pepper 已配置时用 HMAC-SHA-256，否则回落到旧版无盐
     * SHA-256 并记一条告警（每个 JVM 进程只记一次，避免刷屏）。
     */
    private String hashKey(String rawKey) {
        String pepper = System.getenv(PEPPER_ENV_VAR);
        if (pepper == null || pepper.isBlank()) {
            if (PEPPER_WARNING_LOGGED.compareAndSet(false, true)) {
                log.warn("环境变量 {} 未配置，分销商 API 密钥仅使用无盐 SHA-256 摘要；"
                        + "请在部署环境中配置该变量以启用 HMAC-SHA-256", PEPPER_ENV_VAR);
            }
            return sha256Hex(rawKey);
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(pepper.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(rawKey.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            // HmacSHA256 为 JDK 标准算法，正常情况下不可达
            throw new IllegalStateException("HMAC-SHA-256 算法不可用", e);
        }
    }

    private boolean isPepperConfigured() {
        String pepper = System.getenv(PEPPER_ENV_VAR);
        return pepper != null && !pepper.isBlank();
    }

    private String sha256Hex(String rawKey) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(rawKey.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 为 JDK 标准算法，正常情况下不可达
            throw new IllegalStateException("SHA-256 算法不可用", e);
        }
    }
}
