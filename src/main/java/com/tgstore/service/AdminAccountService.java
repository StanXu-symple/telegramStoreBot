package com.tgstore.service;

import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.SecurityConstants;
import com.tgstore.model.entity.AdminUser;
import com.tgstore.repository.AdminUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Set;

/**
 * 后台管理员账号初始化与密码安全管理服务。
 * <p>安全审计 C2：初始管理员凭据不再有任何公开默认值。首次建库时若环境变量未提供
 * 用户名，或密码为空、等于公开默认口令、短于 {@link SecurityConstants#MIN_PASSWORD_LENGTH} 位，
 * 启动即抛 {@link IllegalStateException} 失败，绝不回退到默认口令建号。已有数据库
 * （admin_user 表非空）会完全忽略环境变量，改密请走管理后台「修改管理员密码」。</p>
 */
@Service
public class AdminAccountService {

    private static final Logger log = LoggerFactory.getLogger(AdminAccountService.class);

    /**
     * 绝不接受为初始管理员密码的公开默认口令（含旧版本仓库中出现过的值）。
     * 注意：仅靠长度校验拦不住其中 12 位的那一个，因此必须显式比对。
     */
    public static final Set<String> FORBIDDEN_DEFAULT_PASSWORDS = Set.of(
            "admin123", "change_me_123", "password", "admin");

    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final String defaultUsername;
    private final String defaultPassword;

    public AdminAccountService(AdminUserRepository adminUserRepository,
                               PasswordEncoder passwordEncoder,
                               @Value("${app.default-admin.username:}") String defaultUsername,
                               @Value("${app.default-admin.password:}") String defaultPassword) {
        this.adminUserRepository = adminUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.defaultUsername = defaultUsername;
        this.defaultPassword = defaultPassword;
    }

    /**
     * 判断密码是否为公开默认口令（大小写不敏感）。
     *
     * @param password 待校验密码明文
     * @return 是公开默认口令则返回 true
     */
    public static boolean isForbiddenDefaultPassword(String password) {
        if (password == null) {
            return true;
        }
        return FORBIDDEN_DEFAULT_PASSWORDS.contains(password.toLowerCase(Locale.ROOT));
    }

    /**
     * 校验首次建库用的初始管理员凭据。不合格时抛 {@link IllegalStateException}，
     * 由启动流程直接导致应用启动失败（见 DataBootstrapRunner）。
     *
     * @param username 初始管理员用户名
     * @param password 初始管理员密码明文
     */
    public static void validateInitialAdminCredentials(String username, String password) {
        if (username == null || username.isBlank()) {
            throw new IllegalStateException(MessageConstants.ERR_ADMIN_INITIAL_USERNAME_REQUIRED);
        }
        if (password == null || password.isBlank()) {
            throw new IllegalStateException(MessageConstants.ERR_ADMIN_INITIAL_PASSWORD_REQUIRED);
        }
        if (isForbiddenDefaultPassword(password)) {
            throw new IllegalStateException(MessageConstants.ERR_ADMIN_INITIAL_PASSWORD_DEFAULT);
        }
        if (password.length() < SecurityConstants.MIN_PASSWORD_LENGTH) {
            throw new IllegalStateException(MessageConstants.ERR_ADMIN_INITIAL_PASSWORD_TOO_SHORT);
        }
    }

    /**
     * 若数据库中尚无管理员账号，则根据环境变量创建初始管理员。
     * 新建账号默认 {@code mustChangePassword=true}，首次登录会被强制要求改密。
     */
    @Transactional
    public void ensureDefaultAdminExists() {
        if (adminUserRepository.count() == 0) {
            validateInitialAdminCredentials(defaultUsername, defaultPassword);
            LocalDateTime now = LocalDateTime.now();
            AdminUser admin = new AdminUser();
            admin.setUsername(defaultUsername);
            admin.setPasswordHash(passwordEncoder.encode(defaultPassword));
            admin.setDisplayName(SecurityConstants.DEFAULT_ADMIN_DISPLAY_NAME);
            admin.setEnabled(true);
            admin.setMustChangePassword(true);
            admin.setCreatedAt(now);
            admin.setUpdatedAt(now);
            adminUserRepository.save(admin);
            log.warn("Initial admin account '{}' created from environment; it must change its password on first login.",
                    defaultUsername);
        }
    }

    /**
     * 当前登录管理员是否必须先修改密码（首次登录强制改密）。
     *
     * @param username 管理员登录名
     * @return 必须改密返回 true；账号不存在返回 false
     */
    @Transactional(readOnly = true)
    public boolean isPasswordChangeRequired(String username) {
        if (username == null) {
            return false;
        }
        return adminUserRepository.findByUsername(username)
                .map(admin -> Boolean.TRUE.equals(admin.getMustChangePassword()))
                .orElse(false);
    }

    /**
     * 校验原密码并更新管理员登录密码。改密成功后清除首次登录强制改密标记。
     *
     * @param username    管理员登录名
     * @param oldPassword 当前密码明文
     * @param newPassword 新密码明文
     */
    @Transactional
    public void changePassword(String username, String oldPassword, String newPassword) {
        if (newPassword == null || newPassword.length() < SecurityConstants.MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException(MessageConstants.ERR_ADMIN_PASSWORD_TOO_SHORT);
        }
        AdminUser admin = adminUserRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException(MessageConstants.ERR_ADMIN_NOT_FOUND));
        if (!passwordEncoder.matches(oldPassword, admin.getPasswordHash())) {
            throw new IllegalArgumentException(MessageConstants.ERR_ADMIN_OLD_PASSWORD_WRONG);
        }
        admin.setPasswordHash(passwordEncoder.encode(newPassword));
        admin.setMustChangePassword(false);
        admin.setUpdatedAt(LocalDateTime.now());
        adminUserRepository.save(admin);
        // 立即 flush：把 SQL 在当前事务内真正发到数据库，持久化失败当场抛错，
        // 而不是等到事务提交时才以 500 暴露；标记是否清除由调用方以新事务重读验证。
        adminUserRepository.flush();
        log.info("Admin '{}' changed password; first-login password-change requirement cleared.", username);
    }
}
