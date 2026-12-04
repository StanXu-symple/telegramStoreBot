package com.tgstore.service;

import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.constant.ShopViewConstants;
import com.tgstore.constant.TelegramCommandConstants;
import com.tgstore.model.entity.TgUser;
import com.tgstore.model.entity.WebAccount;
import com.tgstore.model.entity.WebLoginLog;
import com.tgstore.model.enums.BalanceLogType;
import com.tgstore.model.enums.EmailCodePurpose;
import com.tgstore.model.enums.UserStatus;
import com.tgstore.repository.WebAccountRepository;
import com.tgstore.repository.WebLoginLogRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Web 前台商城会员账号注册、登录认证、安全中心、个人资料与 Telegram 账号绑定服务。
 */
@Service
public class WebAccountService {

    private static final String LOGIN_THROTTLE_PREFIX = "web_auth:";
    private static final String BIND_REF_PREFIX = "TG-BIND-";
    private static final int USER_AGENT_MAX_LEN = 180;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final WebAccountRepository webAccountRepository;
    private final WebLoginLogRepository webLoginLogRepository;
    private final TgUserService tgUserService;
    private final WebMailService webMailService;
    private final LoginAttemptService loginAttemptService;
    private final ReferralService referralService;
    private final LanguageService languageService;
    private final SystemSettingService settingService;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;

    public WebAccountService(WebAccountRepository webAccountRepository,
                             WebLoginLogRepository webLoginLogRepository,
                             TgUserService tgUserService,
                             WebMailService webMailService,
                             LoginAttemptService loginAttemptService,
                             ReferralService referralService,
                             LanguageService languageService,
                             SystemSettingService settingService,
                             PasswordEncoder passwordEncoder,
                             JdbcTemplate jdbcTemplate) {
        this.webAccountRepository = webAccountRepository;
        this.webLoginLogRepository = webLoginLogRepository;
        this.tgUserService = tgUserService;
        this.webMailService = webMailService;
        this.loginAttemptService = loginAttemptService;
        this.referralService = referralService;
        this.languageService = languageService;
        this.settingService = settingService;
        this.passwordEncoder = passwordEncoder;
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 按主键查询已登录会员账号（若不存在或底层用户已封禁则抛出业务异常）。
     *
     * @param accountId 会员账号主键 ID
     * @return 有效会员账号实体
     */
    public WebAccount getRequiredActiveAccount(Long accountId) {
        if (accountId == null) {
            throw new IllegalStateException(MessageConstants.ERR_WEB_LOGIN_REQUIRED);
        }
        WebAccount account = webAccountRepository.findById(accountId)
                .orElseThrow(() -> new IllegalStateException(MessageConstants.ERR_WEB_LOGIN_REQUIRED));
        TgUser tgUser = tgUserService.getById(account.getTgUserId());
        if (tgUser.getStatus() == UserStatus.BANNED) {
            throw new IllegalStateException(MessageConstants.ERR_WEB_ACCOUNT_BANNED);
        }
        return account;
    }

    /**
     * 按主键可选查询有效会员账号（用于全局初始化接口静默校验会话）。
     *
     * @param accountId 会员账号主键 ID
     * @return 会员账号或空
     */
    public Optional<WebAccount> findActiveAccount(Long accountId) {
        if (accountId == null) {
            return Optional.empty();
        }
        return webAccountRepository.findById(accountId).filter(acc -> {
            try {
                return tgUserService.getById(acc.getTgUserId()).getStatus() == UserStatus.ACTIVE;
            } catch (Exception e) {
                return false;
            }
        });
    }

    /**
     * 注册新的 Web 商城会员账号（若开启了 SMTP 则校验邮箱验证码，否则支持直接注册）。
     *
     * @param rawEmail      注册邮箱
     * @param rawPassword   登录密码
     * @param emailCode     可选 6 位邮箱验证码
     * @param refInviteCode 可选推广人邀请码
     * @param clientIp      客户端 IP
     * @param userAgent     浏览器 User-Agent
     * @return 新建成功的会员账号实体
     */
    @Transactional
    public WebAccount register(String rawEmail,
                               String rawPassword,
                               String emailCode,
                               String refInviteCode,
                               String clientIp,
                               String userAgent) {
        String email = webMailService.normalizeAndValidateEmail(rawEmail);
        String throttleUser = LOGIN_THROTTLE_PREFIX + email;
        if (loginAttemptService.isLocked(clientIp, throttleUser)) {
            throw new IllegalStateException(MessageConstants.ERR_WEB_AUTH_LOCKED);
        }
        validatePasswordLength(rawPassword);
        if (webAccountRepository.existsByEmail(email)) {
            throw new IllegalStateException(MessageConstants.ERR_WEB_EMAIL_ALREADY_REGISTERED);
        }

        boolean smtpVerification = webMailService.isEmailVerificationEnabled();
        if (smtpVerification) {
            try {
                webMailService.verifyAndConsumeCode(email, EmailCodePurpose.REGISTER, emailCode);
            } catch (RuntimeException ex) {
                loginAttemptService.recordFailure(clientIp, throttleUser);
                throw ex;
            }
        }

        String defaultNickname = deriveDefaultNickname(email);
        TgUser tgUser = tgUserService.createOrReuseWebMemberUser(email, defaultNickname);
        // 若该底层用户已被其他账号占用，则单独新建一条底层用户记录保障唯一约束
        if (webAccountRepository.findByTgUserId(tgUser.getId()).isPresent()) {
            tgUser = tgUserService.createOrReuseWebMemberUser(email + "#" + System.nanoTime(), defaultNickname);
        }

        LocalDateTime now = LocalDateTime.now();
        WebAccount account = new WebAccount();
        account.setTgUserId(tgUser.getId());
        account.setEmail(email);
        account.setPasswordHash(passwordEncoder.encode(rawPassword));
        account.setNickname(defaultNickname);
        account.setEmailVerified(smtpVerification);
        account.setInviteCode(generateUniqueInviteCode());
        account.setAffiliateEnabled(false);
        account.setApiEnabled(false);
        account.setLastLoginAt(now);
        account.setLastLoginIp(clientIp == null ? SettingKeyConstants.EMPTY : clientIp);
        account.setCreatedAt(now);
        account.setUpdatedAt(now);
        account = webAccountRepository.save(account);

        // 若携带有效推广邀请码，自动建立上下级邀请关系
        if (refInviteCode != null && !refInviteCode.isBlank()) {
            String normalizedRef = refInviteCode.trim().toUpperCase(Locale.ROOT);
            Long newTgUserId = account.getTgUserId();
            webAccountRepository.findByInviteCode(normalizedRef).ifPresent(referrer ->
                    referralService.recordReferral(newTgUserId, referrer.getTgUserId()));
        }

        loginAttemptService.recordSuccess(clientIp, throttleUser);
        recordLoginLog(account.getId(), clientIp, userAgent, true);
        return account;
    }

    /**
     * 会员邮箱与密码登录校验（内置按 IP + 邮箱防爆破限流锁定）。
     *
     * @param rawEmail    登录邮箱
     * @param rawPassword 登录密码
     * @param clientIp    客户端 IP
     * @param userAgent   浏览器 User-Agent
     * @return 登录成功的会员账号实体
     */
    @Transactional
    public WebAccount login(String rawEmail, String rawPassword, String clientIp, String userAgent) {
        String email = webMailService.normalizeAndValidateEmail(rawEmail);
        String throttleUser = LOGIN_THROTTLE_PREFIX + email;
        if (loginAttemptService.isLocked(clientIp, throttleUser)) {
            throw new IllegalStateException(MessageConstants.ERR_WEB_AUTH_LOCKED);
        }
        if (rawPassword == null || rawPassword.isEmpty()) {
            loginAttemptService.recordFailure(clientIp, throttleUser);
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_LOGIN_INVALID_CREDENTIALS);
        }

        Optional<WebAccount> found = webAccountRepository.findByEmail(email);
        if (found.isEmpty() || !passwordEncoder.matches(rawPassword, found.get().getPasswordHash())) {
            loginAttemptService.recordFailure(clientIp, throttleUser);
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_LOGIN_INVALID_CREDENTIALS);
        }

        WebAccount account = found.get();
        TgUser tgUser = tgUserService.getById(account.getTgUserId());
        if (tgUser.getStatus() == UserStatus.BANNED) {
            throw new IllegalStateException(MessageConstants.ERR_WEB_ACCOUNT_BANNED);
        }

        loginAttemptService.recordSuccess(clientIp, throttleUser);
        LocalDateTime now = LocalDateTime.now();
        account.setLastLoginAt(now);
        account.setLastLoginIp(clientIp == null ? SettingKeyConstants.EMPTY : clientIp);
        account.setUpdatedAt(now);
        account = webAccountRepository.save(account);
        recordLoginLog(account.getId(), clientIp, userAgent, true);
        return account;
    }

    /**
     * 通过邮箱验证码重置忘记的登录密码（需已启用 SMTP 邮件服务）。
     *
     * @param rawEmail    注册邮箱
     * @param emailCode   6 位邮箱验证码
     * @param newPassword 新登录密码
     * @param clientIp    客户端 IP
     */
    @Transactional
    public void resetPasswordByEmailCode(String rawEmail, String emailCode, String newPassword, String clientIp) {
        if (!webMailService.isEmailVerificationEnabled()) {
            throw new IllegalStateException(MessageConstants.ERR_WEB_SMTP_NOT_ENABLED);
        }
        String email = webMailService.normalizeAndValidateEmail(rawEmail);
        String throttleUser = LOGIN_THROTTLE_PREFIX + email;
        if (loginAttemptService.isLocked(clientIp, throttleUser)) {
            throw new IllegalStateException(MessageConstants.ERR_WEB_AUTH_LOCKED);
        }
        validatePasswordLength(newPassword);

        WebAccount account = webAccountRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException(MessageConstants.ERR_WEB_ACCOUNT_NOT_FOUND));
        try {
            webMailService.verifyAndConsumeCode(email, EmailCodePurpose.RESET_PASSWORD, emailCode);
        } catch (RuntimeException ex) {
            loginAttemptService.recordFailure(clientIp, throttleUser);
            throw ex;
        }

        account.setPasswordHash(passwordEncoder.encode(newPassword));
        account.setEmailVerified(true);
        account.setUpdatedAt(LocalDateTime.now());
        webAccountRepository.save(account);
        loginAttemptService.recordSuccess(clientIp, throttleUser);
    }

    /**
     * 安全中心：已登录会员校验原密码并修改登录密码。
     *
     * @param accountId   会员主键 ID
     * @param oldPassword 原密码
     * @param newPassword 新密码
     */
    @Transactional
    public void changePassword(Long accountId, String oldPassword, String newPassword) {
        WebAccount account = getRequiredActiveAccount(accountId);
        if (oldPassword == null || !passwordEncoder.matches(oldPassword, account.getPasswordHash())) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_OLD_PASSWORD_MISMATCH);
        }
        validatePasswordLength(newPassword);
        account.setPasswordHash(passwordEncoder.encode(newPassword));
        account.setUpdatedAt(LocalDateTime.now());
        webAccountRepository.save(account);
    }

    /**
     * 资料设置：更新会员昵称与语言偏好，并同步至底层用户档案。
     *
     * @param accountId    会员主键 ID
     * @param rawNickname  新昵称
     * @param languageCode 可选语言偏好代码
     * @return 更新后的会员账号
     */
    @Transactional
    public WebAccount updateProfile(Long accountId, String rawNickname, String languageCode) {
        WebAccount account = getRequiredActiveAccount(accountId);
        if (rawNickname == null || rawNickname.trim().isEmpty()
                || rawNickname.trim().length() > OrderConstants.WEB_NICKNAME_MAX_LENGTH) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_NICKNAME_INVALID);
        }
        String cleanNickname = rawNickname.trim();
        account.setNickname(cleanNickname);
        account.setUpdatedAt(LocalDateTime.now());
        account = webAccountRepository.save(account);

        tgUserService.updateFirstName(account.getTgUserId(), cleanNickname);
        if (languageCode != null && !languageCode.isBlank()) {
            languageService.setLanguage(account.getTgUserId(), languageCode.trim());
        }
        return account;
    }

    /**
     * 开通个人中心「推广返利」权限。
     *
     * @param accountId 会员主键 ID
     * @return 更新后的会员账号
     */
    @Transactional
    public WebAccount enableAffiliate(Long accountId) {
        WebAccount account = getRequiredActiveAccount(accountId);
        if (!account.isAffiliateEnabled()) {
            account.setAffiliateEnabled(true);
            account.setUpdatedAt(LocalDateTime.now());
            account = webAccountRepository.save(account);
        }
        return account;
    }

    /**
     * 开通个人中心「API 对接」权限。
     *
     * @param accountId 会员主键 ID
     * @return 更新后的会员账号
     */
    @Transactional
    public WebAccount enableApiAccess(Long accountId) {
        WebAccount account = getRequiredActiveAccount(accountId);
        if (!account.isApiEnabled()) {
            account.setApiEnabled(true);
            account.setUpdatedAt(LocalDateTime.now());
            account = webAccountRepository.save(account);
        }
        return account;
    }

    /**
     * 查询某会员最近的登录记录。
     *
     * @param accountId 会员主键 ID
     * @return 最近登录日志列表
     */
    public List<WebLoginLog> listRecentLoginLogs(Long accountId) {
        return webLoginLogRepository.findByWebAccountIdOrderByCreatedAtDesc(
                accountId, PageRequest.of(0, OrderConstants.WEB_LOGIN_LOG_LIMIT));
    }

    /**
     * 为当前会员生成一次性 Telegram 绑定码与机器人一键唤醒深链（10 分钟有效）。
     *
     * @param accountId 会员主键 ID
     * @return 绑定码信息快照
     */
    @Transactional
    public TelegramBindTicket generateTelegramBindTicket(Long accountId) {
        WebAccount account = getRequiredActiveAccount(accountId);
        String code = generateRandomToken(OrderConstants.WEB_BIND_CODE_LENGTH);
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(OrderConstants.WEB_BIND_CODE_EXPIRE_MINUTES);
        account.setBindToken(code);
        account.setBindTokenExpiresAt(expiresAt);
        account.setUpdatedAt(LocalDateTime.now());
        webAccountRepository.save(account);

        String botUsername = settingService.getRaw(SettingKeyConstants.BOT_USERNAME).trim();
        if (botUsername.startsWith(TelegramCommandConstants.BOT_MENTION_SEPARATOR)) {
            botUsername = botUsername.substring(TelegramCommandConstants.BOT_MENTION_SEPARATOR.length());
        }
        String deepLink = botUsername.isEmpty()
                ? SettingKeyConstants.EMPTY
                : (ShopViewConstants.TELEGRAM_ME_PREFIX + botUsername + "?start=" + TelegramCommandConstants.START_PARAM_BIND_PREFIX + code);
        String commandText = TelegramCommandConstants.CMD_BIND + " " + code;
        return new TelegramBindTicket(code, commandText, deepLink, OrderConstants.WEB_BIND_CODE_EXPIRE_MINUTES * 60);
    }

    /**
     * 在 Telegram 机器人端核销一次性绑定码，将真实 Telegram 用户与 Web 会员账号原子合并打通。
     *
     * @param realTgUser 已同步的真实 Telegram 用户实体（telegramId &gt; 0）
     * @param rawCode    用户发送的绑定码
     * @return 机器人直接回复给用户的 HTML/纯文本文案
     */
    @Transactional
    public String bindFromTelegram(TgUser realTgUser, String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            return MessageConstants.TG_BIND_USAGE_MSG;
        }
        String normalizedCode = rawCode.trim().toUpperCase(Locale.ROOT);
        Optional<WebAccount> found = webAccountRepository.findByBindToken(normalizedCode);
        if (found.isEmpty()) {
            return MessageConstants.TG_BIND_INVALID_MSG;
        }
        WebAccount account = found.get();
        if (account.getBindTokenExpiresAt() == null || account.getBindTokenExpiresAt().isBefore(LocalDateTime.now())) {
            return MessageConstants.TG_BIND_INVALID_MSG;
        }

        // 若已经绑定到同一个底层用户，直接清理绑定码幂等成功
        if (account.getTgUserId().equals(realTgUser.getId())) {
            account.setBindToken(null);
            account.setBindTokenExpiresAt(null);
            account.setUpdatedAt(LocalDateTime.now());
            webAccountRepository.save(account);
            return String.format(MessageConstants.TG_BIND_SUCCESS_FMT, TelegramTextUtil.escapeHtml(account.getEmail()));
        }

        // 防止同一个 Telegram 账号重复绑定多个不同的 Web 账号
        Optional<WebAccount> conflict = webAccountRepository.findByTgUserId(realTgUser.getId());
        if (conflict.isPresent() && !conflict.get().getId().equals(account.getId())) {
            return MessageConstants.TG_BIND_CONFLICT_MSG;
        }

        Long oldWebUserId = account.getTgUserId();
        TgUser oldWebUser = tgUserService.getById(oldWebUserId);

        // 原子迁移原虚拟 Web 用户下的钱包正余额、历史订单、工单、API 密钥与邀请记录至真实 Telegram 用户
        BigDecimal oldBalance = oldWebUser.getBalance() == null ? BigDecimal.ZERO : oldWebUser.getBalance();
        if (oldBalance.compareTo(BigDecimal.ZERO) > 0) {
            tgUserService.changeBalance(
                    oldWebUserId,
                    oldBalance.negate(),
                    BalanceLogType.ADMIN_ADJUST,
                    BIND_REF_PREFIX + account.getId(),
                    MessageConstants.REMARK_TG_BIND_MERGE
            );
            tgUserService.changeBalance(
                    realTgUser.getId(),
                    oldBalance.setScale(2, RoundingMode.HALF_UP),
                    BalanceLogType.ADMIN_ADJUST,
                    BIND_REF_PREFIX + account.getId(),
                    MessageConstants.REMARK_TG_BIND_MERGE
            );
        }

        jdbcTemplate.update("UPDATE store_order SET tg_user_id = ? WHERE tg_user_id = ?", realTgUser.getId(), oldWebUserId);
        jdbcTemplate.update("UPDATE support_ticket SET tg_user_id = ? WHERE tg_user_id = ?", realTgUser.getId(), oldWebUserId);
        jdbcTemplate.update("UPDATE reseller_api_key SET tg_user_id = ? WHERE tg_user_id = ?", realTgUser.getId(), oldWebUserId);
        jdbcTemplate.update("UPDATE gift_card SET redeemed_by_user_id = ? WHERE redeemed_by_user_id = ?", realTgUser.getId(), oldWebUserId);
        jdbcTemplate.update("UPDATE user_referral SET referrer_tg_user_id = ? WHERE referrer_tg_user_id = ?", realTgUser.getId(), oldWebUserId);

        Integer existingRefCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(1) FROM user_referral WHERE tg_user_id = ?", Integer.class, realTgUser.getId());
        if (existingRefCount == null || existingRefCount == 0) {
            jdbcTemplate.update(
                    "UPDATE user_referral SET tg_user_id = ? WHERE tg_user_id = ? AND referrer_tg_user_id <> ?",
                    realTgUser.getId(), oldWebUserId, realTgUser.getId());
        }

        account.setTgUserId(realTgUser.getId());
        account.setBindToken(null);
        account.setBindTokenExpiresAt(null);
        account.setUpdatedAt(LocalDateTime.now());
        webAccountRepository.save(account);

        return String.format(MessageConstants.TG_BIND_SUCCESS_FMT, TelegramTextUtil.escapeHtml(account.getEmail()));
    }

    private void validatePasswordLength(String password) {
        if (password == null
                || password.length() < OrderConstants.WEB_PASSWORD_MIN_LENGTH
                || password.length() > OrderConstants.WEB_PASSWORD_MAX_LENGTH) {
            throw new IllegalArgumentException(MessageConstants.ERR_WEB_PASSWORD_LENGTH_INVALID);
        }
    }

    private String deriveDefaultNickname(String normalizedEmail) {
        int at = normalizedEmail.indexOf('@');
        String prefix = at > 0 ? normalizedEmail.substring(0, at) : normalizedEmail;
        if (prefix.length() > OrderConstants.WEB_NICKNAME_MAX_LENGTH) {
            prefix = prefix.substring(0, OrderConstants.WEB_NICKNAME_MAX_LENGTH);
        }
        return prefix;
    }

    private String generateUniqueInviteCode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            String candidate = generateRandomToken(OrderConstants.WEB_INVITE_CODE_LENGTH);
            if (!webAccountRepository.existsByInviteCode(candidate)) {
                return candidate;
            }
        }
        return generateRandomToken(OrderConstants.WEB_INVITE_CODE_LENGTH) + RANDOM.nextInt(90 + 10);
    }

    private String generateRandomToken(int length) {
        String alphabet = OrderConstants.GIFT_CARD_ALPHABET;
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(alphabet.charAt(RANDOM.nextInt(alphabet.length())));
        }
        return sb.toString();
    }

    private void recordLoginLog(Long accountId, String clientIp, String userAgent, boolean success) {
        WebLoginLog logEntry = new WebLoginLog();
        logEntry.setWebAccountId(accountId);
        logEntry.setClientIp(clientIp == null || clientIp.isBlank() ? SettingKeyConstants.DEFAULT_PROXY_HOST : clientIp);
        String ua = userAgent == null ? SettingKeyConstants.EMPTY : userAgent.trim();
        if (ua.length() > USER_AGENT_MAX_LEN) {
            ua = ua.substring(0, USER_AGENT_MAX_LEN);
        }
        logEntry.setUserAgent(ua);
        logEntry.setSuccess(success);
        logEntry.setCreatedAt(LocalDateTime.now());
        webLoginLogRepository.save(logEntry);
    }

    /**
     * Telegram 账号绑定一次性凭证记录。
     */
    public record TelegramBindTicket(
            String bindCode,
            String commandText,
            String botDeepLink,
            int expiresInSeconds
    ) {
    }
}
