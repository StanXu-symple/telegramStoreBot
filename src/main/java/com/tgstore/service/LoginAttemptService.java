package com.tgstore.service;

import com.tgstore.constant.SecurityConstants;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 管理员登录失败限流/锁定服务（安全审计 C3）。
 * <p>按「客户端 IP + 用户名」计数：连续失败达到
 * {@link SecurityConstants#MAX_LOGIN_FAILED_ATTEMPTS} 次后锁定
 * {@link SecurityConstants#LOGIN_LOCK_MINUTES} 分钟，锁定期间即使密码正确也会被
 * 直接拒绝；登录成功后清零。锁定过期后计数重新开始。状态仅存内存，重启即清零。</p>
 * <p>计数键中的用户名会被归一化（去空格、转小写），与数据库的用户名大小写敏感
 * 校验无关，仅用于限流归并。日志中只记录用户名，绝不记录密码。</p>
 */
@Service
public class LoginAttemptService {

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptService.class);

    /** 无失败记录的条目超过该时长未再出现时清理，避免内存无限增长 */
    private static final long IDLE_PURGE_HOURS = 24;

    private final Clock clock;
    private final ConcurrentHashMap<String, Attempt> attempts = new ConcurrentHashMap<>();

    public LoginAttemptService() {
        this(Clock.systemUTC());
    }

    public LoginAttemptService(Clock clock) {
        this.clock = clock == null ? Clock.systemUTC() : clock;
    }

    /**
     * 提取客户端 IP。应用已配置 {@code server.forward-headers-strategy: native}，
     * 受信任反向代理的 X-Forwarded-For 会由 Tomcat 提前解析进 getRemoteAddr()，
     * 因此这里直接取 getRemoteAddr()，不自行解析请求头。
     */
    public static String resolveClientIp(HttpServletRequest request) {
        String ip = request.getRemoteAddr();
        return ip == null ? "unknown" : ip;
    }

    /** 去除日志注入用的换行符，日志中只输出处理后的用户名。 */
    public static String sanitizeForLog(String value) {
        return value == null ? "" : value.replace('\r', '_').replace('\n', '_');
    }

    /**
     * 该 IP + 用户名当前是否处于锁定期。
     */
    public boolean isLocked(String clientIp, String username) {
        purgeExpired();
        Attempt attempt = attempts.get(key(clientIp, username));
        return attempt != null
                && attempt.lockedUntil() != null
                && clock.instant().isBefore(attempt.lockedUntil());
    }

    /**
     * 记录一次登录失败；达到阈值时锁定。已过期的锁定视为全新计数。
     */
    public void recordFailure(String clientIp, String username) {
        purgeExpired();
        String mapKey = key(clientIp, username);
        attempts.compute(mapKey, (ignored, prev) -> {
            Instant now = clock.instant();
            int failures = 1;
            Instant lockedUntil = null;
            if (prev != null && (prev.lockedUntil() == null || now.isBefore(prev.lockedUntil()))) {
                failures = prev.failures() + 1;
                lockedUntil = prev.lockedUntil();
            }
            if (lockedUntil == null && failures >= SecurityConstants.MAX_LOGIN_FAILED_ATTEMPTS) {
                lockedUntil = now.plus(SecurityConstants.LOGIN_LOCK_MINUTES, ChronoUnit.MINUTES);
                log.warn("Admin login locked for IP {} user '{}' after {} failed attempts; locked for {} minutes.",
                        clientIp, sanitizeForLog(username), failures, SecurityConstants.LOGIN_LOCK_MINUTES);
            }
            return new Attempt(failures, lockedUntil, now);
        });
    }

    /**
     * 记录一次登录成功，清除该 IP + 用户名的失败计数与锁定。
     */
    public void recordSuccess(String clientIp, String username) {
        attempts.remove(key(clientIp, username));
    }

    /**
     * 判断该客户端 IP 当前是否已有任何未过期的失败尝试记录（用于动态提升 PoW 算力难度）。
     *
     * @param clientIp 客户端 IP
     * @return 存在失败记录时返回 true
     */
    public boolean hasRecentFailuresForIp(String clientIp) {
        purgeExpired();
        String prefix = (clientIp == null ? "unknown" : clientIp) + "|";
        for (String k : attempts.keySet()) {
            if (k.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }

    private String key(String clientIp, String username) {
        String normalizedUser = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        return (clientIp == null ? "unknown" : clientIp) + "|" + normalizedUser;
    }

    private void purgeExpired() {
        Instant now = clock.instant();
        Instant idleCutoff = now.minus(Duration.ofHours(IDLE_PURGE_HOURS));
        attempts.entrySet().removeIf(entry -> {
            Attempt attempt = entry.getValue();
            boolean lockExpired = attempt.lockedUntil() != null && !now.isBefore(attempt.lockedUntil());
            boolean idleTooLong = attempt.lastSeen().isBefore(idleCutoff);
            return lockExpired || idleTooLong;
        });
    }

    /** 单条限流记录：累计失败次数、锁定截止时间、最近一次失败时间。 */
    private record Attempt(int failures, Instant lockedUntil, Instant lastSeen) {
    }
}
