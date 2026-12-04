package com.tgstore.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.SecurityConstants;
import com.tgstore.constant.SettingKeyConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Web 前台商城双模防 AI 与防恶意脚本人机安全验证服务。
 * <p>核心防线：</p>
 * <ul>
 *   <li>第 1 层：隐形反 AI 蜜罐（Honeypot）拦截 —— 视觉屏幕外隐藏字段一旦被 LLM Agent 或自动化填表脚本写入非空值立即封禁计数并拒绝；</li>
 *   <li>第 2 层：Cloudflare Turnstile 云端无感验证（管理后台热配切换，配齐公私钥即生效，未配齐自动安全回退）；</li>
 *   <li>第 3 层：内置自托管流金 SHA-256 工作量证明（PoW）兜底 —— 绑定客户端真实 IP 的 HMAC-SHA256 防篡改签名、最小物理耗时校验、可疑 IP 9 倍动态算力升档与一次性 JTI 防重放缓存。</li>
 * </ul>
 */
@Service
public class WebCaptchaService {

    private static final Logger log = LoggerFactory.getLogger(WebCaptchaService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SystemSettingService settingService;
    private final LoginAttemptService loginAttemptService;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    /** 已核销挑战 ID / Turnstile 令牌摘要防重放缓存（Key: 挑战标识, Value: 过期秒级时间戳） */
    private final ConcurrentHashMap<String, Long> usedChallenges = new ConcurrentHashMap<>();

    /** 兜底进程内随机 HMAC 密钥（仅当数据库尚未初始化 captcha.hmac_secret 时使用） */
    private final String fallbackHmacSecret = randomHex(SecurityConstants.POW_CHALLENGE_ID_BYTES * 2);

    public WebCaptchaService(SystemSettingService settingService,
                             LoginAttemptService loginAttemptService,
                             ObjectMapper objectMapper) {
        this.settingService = settingService;
        this.loginAttemptService = loginAttemptService;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(SecurityConstants.TURNSTILE_HTTP_TIMEOUT_SECONDS))
                .build();
    }

    /**
     * 下发给 Web 前台商城公开初始化接口的人机验证配置视图（绝不包含私钥）。
     *
     * @param mode             当前实际生效模式（POW / TURNSTILE / OFF）
     * @param turnstileSiteKey Cloudflare Turnstile 站点公钥（非 TURNSTILE 模式下为空串）
     */
    public record CaptchaPublicConfig(String mode, String turnstileSiteKey) {
    }

    /**
     * 内置自托管 SHA-256 工作量证明挑战响应 DTO。
     *
     * @param algorithm         哈希算法名称（固定 SHA-256）
     * @param challengeId       一次性防重放挑战 ID（JTI）
     * @param salt              随机盐值（十六进制）
     * @param challenge         目标 SHA-256 十六进制摘要（sha256Hex(salt + ":" + secretNumber)）
     * @param maxNumber         前端枚举搜索上限（可疑 IP 自动提升 9 倍算力成本）
     * @param issuedAtMs        服务端签发毫秒时间戳（用于校验最小物理交互耗时）
     * @param expiresAtEpochSec 挑战过期秒级时间戳
     * @param signature         绑定客户端 IP 与挑战参数的 HMAC-SHA256 十六进制签名
     */
    public record PowChallengeDto(
            String algorithm,
            String challengeId,
            String salt,
            String challenge,
            int maxNumber,
            long issuedAtMs,
            long expiresAtEpochSec,
            String signature
    ) {
    }

    /**
     * 前端提交的自托管 PoW 求解凭证载荷结构。
     */
    public record PowSolutionPayload(
            String challengeId,
            String salt,
            String challenge,
            int number,
            int maxNumber,
            long issuedAtMs,
            long expiresAtEpochSec,
            String signature
    ) {
    }

    /**
     * 解析当前实际生效的前端人机验证配置。
     * <p>若后台选择了 TURNSTILE 但公钥或私钥未填写完整，自动平滑回退至内置 POW 模式，防止误操作导致全站锁死。</p>
     *
     * @return 公开人机验证配置
     */
    public CaptchaPublicConfig getPublicConfig() {
        String rawMode = settingService.get(SettingKeyConstants.CAPTCHA_MODE, SettingKeyConstants.CAPTCHA_MODE_POW).trim();
        if (SettingKeyConstants.CAPTCHA_MODE_OFF.equalsIgnoreCase(rawMode)) {
            return new CaptchaPublicConfig(SettingKeyConstants.CAPTCHA_MODE_OFF, SettingKeyConstants.EMPTY);
        }
        if (SettingKeyConstants.CAPTCHA_MODE_TURNSTILE.equalsIgnoreCase(rawMode)) {
            String siteKey = settingService.get(SettingKeyConstants.CAPTCHA_TURNSTILE_SITE_KEY, SettingKeyConstants.EMPTY).trim();
            String secretKey = settingService.getSecret(SettingKeyConstants.CAPTCHA_TURNSTILE_SECRET_KEY).trim();
            if (!siteKey.isEmpty() && !secretKey.isEmpty()) {
                return new CaptchaPublicConfig(SettingKeyConstants.CAPTCHA_MODE_TURNSTILE, siteKey);
            }
        }
        return new CaptchaPublicConfig(SettingKeyConstants.CAPTCHA_MODE_POW, SettingKeyConstants.EMPTY);
    }

    /**
     * 为当前访客 IP 签发一道一次性自托管 SHA-256 工作量证明挑战。
     * <p>若该客户端 IP 近期存在登录失败、查单爆破或验证码伪造记录，算力搜索空间自动由 20,000 升至 180,000。</p>
     *
     * @param clientIp 客户端真实 IP
     * @return 带服务端防篡改 HMAC 签名的挑战参数
     */
    public PowChallengeDto createPowChallenge(String clientIp) {
        String normalizedIp = normalizeIp(clientIp);
        String challengeId = randomHex(SecurityConstants.POW_CHALLENGE_ID_BYTES);
        String salt = randomHex(SecurityConstants.POW_SALT_BYTES);
        // 动态风险调权：存在近期失败记录的可疑 IP 自动升级 9 倍算力成本，压制批量并发爆破器
        int maxNumber = loginAttemptService.hasRecentFailuresForIp(normalizedIp)
                ? SecurityConstants.POW_ELEVATED_MAX_NUMBER
                : SecurityConstants.POW_DEFAULT_MAX_NUMBER;
        int secretNumber = RANDOM.nextInt(maxNumber + 1);
        String challenge = sha256Hex(salt + SecurityConstants.POW_HASH_DELIMITER + secretNumber);
        long issuedAtMs = System.currentTimeMillis();
        long expiresAtEpochSec = Instant.now().getEpochSecond() + SecurityConstants.POW_EXPIRE_SECONDS;
        String signature = signPowChallenge(
                challengeId, normalizedIp, issuedAtMs, expiresAtEpochSec, maxNumber, salt, challenge);
        return new PowChallengeDto(
                SecurityConstants.POW_ALGORITHM_SHA256,
                challengeId,
                salt,
                challenge,
                maxNumber,
                issuedAtMs,
                expiresAtEpochSec,
                signature
        );
    }

    /**
     * 对敏感写请求执行统一四层人机安全校验（隐形蜜罐 + Turnstile / 自托管 PoW + 防重放）。
     *
     * @param captchaToken 前端提交的验证令牌（Turnstile 响应令牌或 Base64 编码的 PoW 求解凭证）
     * @param honeypot     隐形反 AI 蜜罐字段值（正常人类用户始终为空）
     * @param clientIp     客户端真实 IP
     * @throws IllegalArgumentException 未完成验证、蜜罐触发、签名伪造、耗时异常或重放攻击时抛出
     */
    public void verifyHumanCheck(String captchaToken, String honeypot, String clientIp) {
        String normalizedIp = normalizeIp(clientIp);
        // 1. 隐形反 AI 蜜罐拦截：视觉隐藏但对 DOM 解析器/LLM Agent 可见的诱饵字段一旦非空，直接记录风控失败并拒绝
        if (honeypot != null && !honeypot.isBlank()) {
            log.warn("Web anti-AI honeypot triggered from IP {}", normalizedIp);
            recordCaptchaFailure(normalizedIp);
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_CAPTCHA_FAILED);
        }

        CaptchaPublicConfig config = getPublicConfig();
        if (SettingKeyConstants.CAPTCHA_MODE_OFF.equals(config.mode())) {
            return;
        }
        if (captchaToken == null || captchaToken.isBlank()) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_CAPTCHA_REQUIRED);
        }

        if (SettingKeyConstants.CAPTCHA_MODE_TURNSTILE.equals(config.mode())) {
            verifyTurnstileToken(captchaToken.trim(), normalizedIp);
        } else {
            verifyPowSolution(captchaToken.trim(), normalizedIp);
        }
    }

    /**
     * 调用 Cloudflare 官方 siteverify 接口核验一次性 Turnstile 响应令牌。
     */
    private void verifyTurnstileToken(String token, String normalizedIp) {
        String tokenDigest = sha256Hex(token);
        long expireAt = Instant.now().getEpochSecond() + SecurityConstants.POW_EXPIRE_SECONDS;
        // 本地先做一次性防并发重放拦截，避免攻击者拿同一枚令牌高频击穿外呼连接池
        if (!consumeOnce(tokenDigest, expireAt)) {
            recordCaptchaFailure(normalizedIp);
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_CAPTCHA_FAILED);
        }

        String secretKey = settingService.getSecret(SettingKeyConstants.CAPTCHA_TURNSTILE_SECRET_KEY).trim();
        String formBody = SecurityConstants.TURNSTILE_PARAM_SECRET + SecurityConstants.FORM_KV_SEP
                + URLEncoder.encode(secretKey, StandardCharsets.UTF_8)
                + SecurityConstants.FORM_PAIR_SEP
                + SecurityConstants.TURNSTILE_PARAM_RESPONSE + SecurityConstants.FORM_KV_SEP
                + URLEncoder.encode(token, StandardCharsets.UTF_8)
                + SecurityConstants.FORM_PAIR_SEP
                + SecurityConstants.TURNSTILE_PARAM_REMOTE_IP + SecurityConstants.FORM_KV_SEP
                + URLEncoder.encode(normalizedIp, StandardCharsets.UTF_8);

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(SecurityConstants.TURNSTILE_VERIFY_URL))
                    .timeout(Duration.ofSeconds(SecurityConstants.TURNSTILE_HTTP_TIMEOUT_SECONDS))
                    .header(SecurityConstants.HEADER_CONTENT_TYPE, SecurityConstants.FORM_URLENCODED_CONTENT_TYPE)
                    .POST(HttpRequest.BodyPublishers.ofString(formBody, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                JsonNode root = objectMapper.readTree(response.body());
                if (root.path(SecurityConstants.TURNSTILE_FIELD_SUCCESS).asBoolean(false)) {
                    return;
                }
            }
            log.warn("Cloudflare Turnstile verification rejected for IP {}", normalizedIp);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn("Cloudflare Turnstile HTTP call interrupted for IP {}", normalizedIp);
        } catch (Exception ex) {
            log.warn("Cloudflare Turnstile HTTP verification error for IP {}: {}", normalizedIp, ex.getMessage());
        }

        recordCaptchaFailure(normalizedIp);
        throw new IllegalArgumentException(MessageConstants.ERR_WEB_CAPTCHA_FAILED);
    }

    /**
     * 离线校验内置自托管 SHA-256 工作量证明凭证：过期窗口、最小物理耗时、IP 绑定 HMAC 签名、一次性 JTI 核销与哈希正确性。
     */
    private void verifyPowSolution(String encodedToken, String normalizedIp) {
        final PowSolutionPayload payload;
        try {
            String rawJson = decodeTokenJson(encodedToken);
            payload = objectMapper.readValue(rawJson, PowSolutionPayload.class);
        } catch (Exception ex) {
            recordCaptchaFailure(normalizedIp);
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_CAPTCHA_FAILED);
        }

        if (payload == null
                || isBlank(payload.challengeId())
                || isBlank(payload.salt())
                || isBlank(payload.challenge())
                || isBlank(payload.signature())
                || payload.number() < 0
                || payload.maxNumber() <= 0
                || payload.number() > payload.maxNumber()) {
            recordCaptchaFailure(normalizedIp);
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_CAPTCHA_FAILED);
        }

        long nowEpochSec = Instant.now().getEpochSecond();
        if (payload.expiresAtEpochSec() < nowEpochSec
                || payload.expiresAtEpochSec() > nowEpochSec + SecurityConstants.POW_EXPIRE_SECONDS + SecurityConstants.TURNSTILE_HTTP_TIMEOUT_SECONDS) {
            recordCaptchaFailure(normalizedIp);
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_CAPTCHA_FAILED);
        }

        // 最小物理耗时门禁：拦截绕过前端交互直接毫秒级瞬时拼装提交的脚本（签发时间戳本身受下方 HMAC 签名保护不可篡改）
        int minElapsedMs = Math.max(0, settingService.getInt(
                SettingKeyConstants.CAPTCHA_MIN_ELAPSED_MS,
                SecurityConstants.DEFAULT_CAPTCHA_MIN_ELAPSED_MS));
        long elapsedMs = System.currentTimeMillis() - payload.issuedAtMs();
        if (elapsedMs < minElapsedMs) {
            recordCaptchaFailure(normalizedIp);
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_CAPTCHA_FAILED);
        }

        // 常量时间比对 HMAC-SHA256 签名，确保挑战由本机签发且绑定当前客户端 IP，杜绝跨代理池分发题目或篡改难度
        String expectedSig = signPowChallenge(
                payload.challengeId(),
                normalizedIp,
                payload.issuedAtMs(),
                payload.expiresAtEpochSec(),
                payload.maxNumber(),
                payload.salt(),
                payload.challenge());
        if (!constantTimeEquals(expectedSig, payload.signature())) {
            recordCaptchaFailure(normalizedIp);
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_CAPTCHA_FAILED);
        }

        // 原子性一次性核销：同一 challengeId 只能通过一次验证，彻底阻断抓包重放攻击
        if (!consumeOnce(payload.challengeId(), payload.expiresAtEpochSec())) {
            recordCaptchaFailure(normalizedIp);
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_CAPTCHA_FAILED);
        }

        // 常量时间校验客户端求出的随机数 SHA-256 摘要是否命中挑战值
        String computedHash = sha256Hex(payload.salt() + SecurityConstants.POW_HASH_DELIMITER + payload.number());
        if (!constantTimeEquals(computedHash, payload.challenge())) {
            recordCaptchaFailure(normalizedIp);
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_CAPTCHA_FAILED);
        }
    }

    /**
     * 兼容解析原始 JSON、标准 Base64 与 URL-Safe Base64 编码的前端 PoW 凭证字符串。
     */
    private String decodeTokenJson(String token) {
        if (!token.isEmpty() && token.charAt(0) == SecurityConstants.JSON_OBJECT_PREFIX) {
            return token;
        }
        try {
            return new String(Base64.getUrlDecoder().decode(token), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ignored) {
            return new String(Base64.getDecoder().decode(token), StandardCharsets.UTF_8);
        }
    }

    /**
     * 原子标记挑战标识已消费；首次出现返回 true，重复重放返回 false。
     */
    private boolean consumeOnce(String key, long expiresAtEpochSec) {
        purgeExpiredUsedChallenges();
        return usedChallenges.putIfAbsent(key, expiresAtEpochSec) == null;
    }

    /**
     * 清理已过期的防重放挑战记录，并在极端洪峰下限制内存缓存上界。
     */
    private void purgeExpiredUsedChallenges() {
        long nowSec = Instant.now().getEpochSecond();
        usedChallenges.entrySet().removeIf(entry -> entry.getValue() < nowSec);
        if (usedChallenges.size() > SecurityConstants.USED_CHALLENGE_MAX_CACHE) {
            usedChallenges.clear();
        }
    }

    /**
     * 计算挑战参数与客户端 IP 的 HMAC-SHA256 十六进制签名。
     */
    private String signPowChallenge(String challengeId,
                                    String normalizedIp,
                                    long issuedAtMs,
                                    long expiresAtEpochSec,
                                    int maxNumber,
                                    String salt,
                                    String challenge) {
        String secret = settingService.getSecret(SettingKeyConstants.CAPTCHA_HMAC_SECRET);
        if (secret == null || secret.isBlank()) {
            secret = fallbackHmacSecret;
        }
        String canonical = challengeId
                + SecurityConstants.POW_SIGNATURE_DELIMITER + normalizedIp
                + SecurityConstants.POW_SIGNATURE_DELIMITER + issuedAtMs
                + SecurityConstants.POW_SIGNATURE_DELIMITER + expiresAtEpochSec
                + SecurityConstants.POW_SIGNATURE_DELIMITER + maxNumber
                + SecurityConstants.POW_SIGNATURE_DELIMITER + salt
                + SecurityConstants.POW_SIGNATURE_DELIMITER + challenge;
        try {
            Mac mac = Mac.getInstance(SecurityConstants.HMAC_SHA256_ALG);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), SecurityConstants.HMAC_SHA256_ALG));
            byte[] raw = mac.doFinal(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(raw);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(MessageConstants.ERR_CRYPTO_UNAVAILABLE, ex);
        }
    }

    /**
     * 计算字符串的 SHA-256 小写十六进制摘要（公开静态辅助方法亦可供集成测试求解器复用）。
     *
     * @param input 待摘要文本
     * @return 64 位小写十六进制字符串
     */
    public static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance(SecurityConstants.POW_ALGORITHM_SHA256);
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(MessageConstants.ERR_CRYPTO_UNAVAILABLE, ex);
        }
    }

    private void recordCaptchaFailure(String normalizedIp) {
        loginAttemptService.recordFailure(normalizedIp, SecurityConstants.CAPTCHA_THROTTLE_SUBJECT);
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        return MessageDigest.isEqual(
                a.toLowerCase().getBytes(StandardCharsets.UTF_8),
                b.toLowerCase().getBytes(StandardCharsets.UTF_8));
    }

    private static String normalizeIp(String clientIp) {
        return (clientIp == null || clientIp.isBlank())
                ? SecurityConstants.UNKNOWN_CLIENT_IP
                : clientIp.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String randomHex(int numBytes) {
        byte[] bytes = new byte[numBytes];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
