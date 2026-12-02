package com.tgstore.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * 静态密钥（Bot Token / Webhook Secret / 支付回调密钥）AES-256-GCM 加解密服务。
 * <p>存储信封格式：{@code v1:<base64(iv)>:<base64(ciphertext+tag)>}，每次加密使用全新的
 * 96-bit 随机 IV，GCM 标签 128-bit，密文直接存入既有的 {@code sys_setting.setting_value} TEXT 列。</p>
 * <p>密钥唯一来源是环境变量 {@code SECRET_ENCRYPTION_KEY}（Base64 编码的 32 字节）；
 * 未配置或不合法时 Bean 创建即抛异常、应用拒绝启动（fail fast），避免以明文或弱密钥静默运行。
 * 密钥与任何解密后的明文值一律禁止写入日志、禁止提交到代码仓库、禁止写入任何配置文件；
 * 密钥不得与 {@code store.db} 存放在同一目录/数据卷。</p>
 */
@Service
public class SecretCrypto {

    private static final Logger log = LoggerFactory.getLogger(SecretCrypto.class);

    /** 加密密钥的唯一来源：环境变量名 */
    public static final String ENV_SECRET_ENCRYPTION_KEY = "SECRET_ENCRYPTION_KEY";

    /** 存储信封版本前缀 */
    public static final String ENVELOPE_PREFIX = "v1:";

    private static final String CIPHER_TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String KEY_ALGORITHM = "AES";
    private static final int GCM_TAG_BITS = 128;
    private static final int IV_BYTES = 12;
    private static final int KEY_BYTES = 32;

    private final SecretKeySpec keySpec;

    public SecretCrypto(@Value("${SECRET_ENCRYPTION_KEY:}") String base64Key) {
        if (base64Key == null || base64Key.isBlank()) {
            throw new IllegalStateException(
                    "SECRET_ENCRYPTION_KEY 环境变量未配置：应用拒绝启动。"
                            + "请设置 32 字节 Base64 编码的密钥（生成命令：openssl rand -base64 32），"
                            + "并妥善保管，密钥丢失后已加密的密钥将无法读取。");
        }
        final byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(base64Key.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("SECRET_ENCRYPTION_KEY 不是合法的 Base64 编码，应用拒绝启动。", e);
        }
        if (keyBytes.length != KEY_BYTES) {
            throw new IllegalStateException(
                    "SECRET_ENCRYPTION_KEY 解码后必须为 32 字节（AES-256），当前为 "
                            + keyBytes.length + " 字节，应用拒绝启动。");
        }
        this.keySpec = new SecretKeySpec(keyBytes, KEY_ALGORITHM);
        log.info("SecretCrypto 已初始化（AES-256-GCM，密钥来自环境变量）。");
    }

    /**
     * 判断存储值是否已是加密信封。
     *
     * @param stored 数据库中的原始存储值
     * @return 以 {@code v1:} 开头即为已加密
     */
    public static boolean isEncrypted(String stored) {
        return stored != null && stored.startsWith(ENVELOPE_PREFIX);
    }

    /**
     * 加密明文。空值保持为空（“未配置”状态不加密、不产生密文）。
     *
     * @param plaintext 明文密钥
     * @return {@code v1:<base64(iv)>:<base64(ciphertext+tag)>} 形式的存储值
     */
    public String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isEmpty()) {
            return "";
        }
        byte[] iv = new byte[IV_BYTES];
        new SecureRandom().nextBytes(iv);
        try {
            Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            return ENVELOPE_PREFIX
                    + Base64.getEncoder().encodeToString(iv)
                    + ":"
                    + Base64.getEncoder().encodeToString(ciphertext);
        } catch (Exception e) {
            throw new IllegalStateException("密钥加密失败", e);
        }
    }

    /**
     * 解密存储值。空值返回空串；非 {@code v1:} 开头的旧版明文原样返回，
     * 供启动迁移将其加密入库（迁移完成后库中不应再有明文）。
     * 信封损坏或密钥不匹配时抛异常，调用方不得降级为接受明文。
     *
     * @param stored 数据库中的存储值
     * @return 解密后的明文密钥
     */
    public String decrypt(String stored) {
        if (stored == null || stored.isEmpty()) {
            return "";
        }
        if (!stored.startsWith(ENVELOPE_PREFIX)) {
            return stored;
        }
        String[] parts = stored.split(":", 3);
        if (parts.length != 3) {
            throw new IllegalStateException("已加密密钥格式损坏（无法解析信封），请在后台重新填写该密钥。");
        }
        try {
            byte[] iv = Base64.getDecoder().decode(parts[1]);
            byte[] ciphertext = Base64.getDecoder().decode(parts[2]);
            Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, keySpec, new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("已加密密钥格式损坏（Base64 解码失败），请在后台重新填写该密钥。", e);
        } catch (Exception e) {
            throw new IllegalStateException(
                    "密钥解密失败：可能密钥已更换或数据损坏，请在后台重新填写该密钥。", e);
        }
    }
}
