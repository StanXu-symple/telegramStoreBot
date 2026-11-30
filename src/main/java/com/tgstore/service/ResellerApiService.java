package com.tgstore.service;

import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.ResellerApiKey;
import com.tgstore.repository.ResellerApiKeyRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

/**
 * 分销商 API 密钥服务。
 * <p>用户在机器人“API 权限”页生成调用密钥，用于调用对外分销商 API。
 * 密钥原文仅在生成当时展示一次，数据库只存 SHA-256 摘要与前 8 位前缀，
 * 原文不落库。调用时按摘要比对并校验启用状态。</p>
 */
@Service
public class ResellerApiService {

    private final ResellerApiKeyRepository resellerApiKeyRepository;
    private final SystemSettingService settingService;

    public ResellerApiService(ResellerApiKeyRepository resellerApiKeyRepository, SystemSettingService settingService) {
        this.resellerApiKeyRepository = resellerApiKeyRepository;
        this.settingService = settingService;
    }

    /**
     * 生成新的分销商 API 密钥。
     *
     * @param tgUserId 用户主键 ID
     * @param name     密钥备注名称
     * @return 密钥原文（仅本次返回，调用方须立即展示给用户）
     */
    @Transactional
    public String createApiKey(Long tgUserId, String name) {
        String rawKey = generateRawKey();
        ResellerApiKey apiKey = new ResellerApiKey();
        apiKey.setTgUserId(tgUserId);
        apiKey.setKeyHash(sha256Hex(rawKey));
        apiKey.setKeyPrefix(rawKey.substring(0, MessageConstants.RESELLER_KEY_DISPLAY_PREFIX_LENGTH));
        apiKey.setName(name == null || name.isBlank() ? null : name.trim());
        apiKey.setEnabled(true);
        apiKey.setCreatedAt(LocalDateTime.now());
        resellerApiKeyRepository.save(apiKey);
        return rawKey;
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
     * 校验调用方提交的 API 密钥：分销商 API 未启用、密钥不存在或已停用均返回空。
     * 校验通过时更新最近使用时间。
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
        Optional<ResellerApiKey> found = resellerApiKeyRepository.findByKeyHash(sha256Hex(rawKey.trim()));
        if (found.isEmpty() || !Boolean.TRUE.equals(found.get().getEnabled())) {
            return Optional.empty();
        }
        ResellerApiKey apiKey = found.get();
        apiKey.setLastUsedAt(LocalDateTime.now());
        resellerApiKeyRepository.save(apiKey);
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
