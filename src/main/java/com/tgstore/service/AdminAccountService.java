package com.tgstore.service;

import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.SecurityConstants;
import com.tgstore.model.entity.AdminUser;
import com.tgstore.repository.AdminUserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 后台管理员账号初始化与密码安全管理服务。
 */
@Service
public class AdminAccountService {

    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final String defaultUsername;
    private final String defaultPassword;

    public AdminAccountService(AdminUserRepository adminUserRepository,
                               PasswordEncoder passwordEncoder,
                               @Value("${app.default-admin.username:admin}") String defaultUsername,
                               @Value("${app.default-admin.password:admin123}") String defaultPassword) {
        this.adminUserRepository = adminUserRepository;
        this.passwordEncoder = passwordEncoder;
        this.defaultUsername = defaultUsername;
        this.defaultPassword = defaultPassword;
    }

    /**
     * 若数据库中尚无管理员账号，则根据环境变量创建默认管理员。
     */
    @Transactional
    public void ensureDefaultAdminExists() {
        if (adminUserRepository.count() == 0) {
            LocalDateTime now = LocalDateTime.now();
            AdminUser admin = new AdminUser();
            admin.setUsername(defaultUsername);
            admin.setPasswordHash(passwordEncoder.encode(defaultPassword));
            admin.setDisplayName(SecurityConstants.DEFAULT_ADMIN_DISPLAY_NAME);
            admin.setEnabled(true);
            admin.setCreatedAt(now);
            admin.setUpdatedAt(now);
            adminUserRepository.save(admin);
        }
    }

    /**
     * 校验原密码并更新管理员登录密码。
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
        admin.setUpdatedAt(LocalDateTime.now());
        adminUserRepository.save(admin);
    }
}
