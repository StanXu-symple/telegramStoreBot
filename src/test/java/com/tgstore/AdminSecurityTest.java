package com.tgstore;

import com.tgstore.config.SecurityConfig;
import com.tgstore.constant.DataDirConstants;
import com.tgstore.service.SecretCrypto;
import java.security.SecureRandom;
import java.util.Base64;
import com.tgstore.constant.SecurityConstants;
import com.tgstore.model.entity.AdminUser;
import com.tgstore.repository.AdminUserRepository;
import com.tgstore.service.AdminAccountService;
import com.tgstore.service.LoginAttemptService;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 管理员凭据与登录加固测试（安全审计 C2、C3、L3、L5）：
 * 锁定时限、密码最小长度、启动校验、首次登录强制改密、异常不含用户名。
 * 注意：锁测试用独立的模拟客户端 IP，避免与强制改密测试互相干扰。
 * 锁测试先于改密测试执行（@Order），因为改密测试会更换共享测试账号的密码，
 * 锁测试第 6 次提交需要用改密前的正确密码来证明“锁定期间正确密码也被拒绝”。
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AdminSecurityTest {

    private static Path tempDataDir;

    /** Test-only random encryption key (regenerated per run; never a real key). */
    private static final String TEST_SECRET_ENCRYPTION_KEY = Base64.getEncoder()
            .encodeToString(new SecureRandom().generateSeed(32));

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) throws Exception {
        tempDataDir = Files.createTempDirectory("tg-store-admin-security-test-");
        registry.add(DataDirConstants.PROP_DATA_DIR, () -> tempDataDir.toAbsolutePath().toString());
        registry.add(SecretCrypto.ENV_SECRET_ENCRYPTION_KEY, () -> TEST_SECRET_ENCRYPTION_KEY);
        registry.add("app.default-admin.username", () -> TestAdminCredentials.USERNAME);
        registry.add("app.default-admin.password", () -> TestAdminCredentials.PASSWORD);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AdminAccountService adminAccountService;

    // ---------- C3：登录失败限流/锁定（LoginAttemptService 单元测试） ----------

    @Test
    void loginAttemptServiceLocksAfterFiveFailuresAndClearsOnSuccess() {
        LoginAttemptService service = new LoginAttemptService();
        String ip = "203.0.113.10";
        String username = TestAdminCredentials.USERNAME;
        for (int i = 0; i < SecurityConstants.MAX_LOGIN_FAILED_ATTEMPTS - 1; i++) {
            service.recordFailure(ip, username);
            assertThat(service.isLocked(ip, username)).isFalse();
        }
        service.recordFailure(ip, username);
        assertThat(service.isLocked(ip, username)).isTrue();
        // 锁定键是 IP + 用户名：同一 IP 换用户名、同一用户名换 IP 均不受影响
        assertThat(service.isLocked(ip, "other-user")).isFalse();
        assertThat(service.isLocked("198.51.100.7", username)).isFalse();
        service.recordSuccess(ip, username);
        assertThat(service.isLocked(ip, username)).isFalse();
    }

    @Test
    void loginAttemptServiceLockExpiresAfterFifteenMinutes() {
        MutableClock clock = new MutableClock(Instant.now());
        LoginAttemptService service = new LoginAttemptService(clock);
        String ip = "203.0.113.10";
        String username = TestAdminCredentials.USERNAME;
        for (int i = 0; i < SecurityConstants.MAX_LOGIN_FAILED_ATTEMPTS; i++) {
            service.recordFailure(ip, username);
        }
        assertThat(service.isLocked(ip, username)).isTrue();
        clock.advance(Duration.ofMinutes(SecurityConstants.LOGIN_LOCK_MINUTES - 1));
        assertThat(service.isLocked(ip, username)).isTrue();
        clock.advance(Duration.ofMinutes(2));
        assertThat(service.isLocked(ip, username)).isFalse();
        // 锁定过期后计数重新开始：再失败 4 次仍未锁定
        for (int i = 0; i < SecurityConstants.MAX_LOGIN_FAILED_ATTEMPTS - 1; i++) {
            service.recordFailure(ip, username);
        }
        assertThat(service.isLocked(ip, username)).isFalse();
    }

    // ---------- C3：端到端锁测试（过滤器 + 失败处理） ----------

    @Test
    @Order(1)
    void adminLoginLocksOutAfterFiveFailedAttempts() throws Exception {
        String lockTestIp = "203.0.113.55";
        for (int i = 0; i < SecurityConstants.MAX_LOGIN_FAILED_ATTEMPTS; i++) {
            mockMvc.perform(post(SecurityConstants.LOGIN_PATH)
                            .param("username", TestAdminCredentials.USERNAME)
                            .param("password", "definitely-wrong-password")
                            .with(csrf())
                            .with(request -> {
                                request.setRemoteAddr(lockTestIp);
                                return request;
                            }))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrlPattern("/login?error"));
        }
        // 锁定期间即使密码正确也会被直接拒绝，且提示与普通登录失败完全一致
        mockMvc.perform(post(SecurityConstants.LOGIN_PATH)
                        .param("username", TestAdminCredentials.USERNAME)
                        .param("password", TestAdminCredentials.PASSWORD)
                        .with(csrf())
                        .with(request -> {
                            request.setRemoteAddr(lockTestIp);
                            return request;
                        }))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/login?error"));
    }

    // ---------- C2：首次登录强制改密（端到端） ----------

    @Test
    @Order(2)
    void autoCreatedAdminIsForcedToChangePasswordOnFirstLogin() throws Exception {
        assertThat(adminAccountService.isPasswordChangeRequired(TestAdminCredentials.USERNAME)).isTrue();

        MvcResult loginResult = mockMvc.perform(post(SecurityConstants.LOGIN_PATH)
                        .param("username", TestAdminCredentials.USERNAME)
                        .param("password", TestAdminCredentials.PASSWORD)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"))
                .andReturn();
        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();

        // 改密前访问任何管理页都会被强制跳转到设置页
        mockMvc.perform(get("/admin").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/settings?changePasswordRequired"));

        // 设置页本身可达，并显示常驻警告
        mockMvc.perform(get("/admin/settings").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("必须先修改管理员密码")));

        // 改密成功后标记清除，管理页恢复访问；成功后跳到仪表盘（能打开即证明标记已清）
        String newPassword = TestAdminCredentials.generateStrongPassword();
        mockMvc.perform(post("/admin/settings/password").session(session)
                        .param("oldPassword", TestAdminCredentials.PASSWORD)
                        .param("newPassword", newPassword)
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"));
        assertThat(adminAccountService.isPasswordChangeRequired(TestAdminCredentials.USERNAME)).isFalse();
        mockMvc.perform(get("/admin").session(session)).andExpect(status().isOk());
    }

    // ---------- L3：密码最小长度 12 位 ----------

    @Test
    void changePasswordRejectsPasswordsShorterThanTwelveCharacters() {
        PasswordEncoder encoder = new BCryptPasswordEncoder();
        AdminUserRepository repository = mock(AdminUserRepository.class);
        AdminUser admin = new AdminUser();
        admin.setUsername(TestAdminCredentials.USERNAME);
        admin.setPasswordHash(encoder.encode("old-password-123"));
        admin.setMustChangePassword(true);
        when(repository.findByUsername(TestAdminCredentials.USERNAME)).thenReturn(Optional.of(admin));

        AdminAccountService service = new AdminAccountService(repository, encoder,
                TestAdminCredentials.USERNAME, TestAdminCredentials.PASSWORD);

        // 11 位拒绝，且强制改密标记保持不变
        assertThatThrownBy(() -> service.changePassword(
                TestAdminCredentials.USERNAME, "old-password-123", "Abcdefgh123"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(admin.getMustChangePassword()).isTrue();

        // 12 位接受，改密成功后清除强制改密标记
        service.changePassword(TestAdminCredentials.USERNAME, "old-password-123", "Abcdefgh1234");
        assertThat(admin.getMustChangePassword()).isFalse();
        assertThat(encoder.matches("Abcdefgh1234", admin.getPasswordHash())).isTrue();
        verify(repository).save(admin);
    }

    // ---------- C2：启动校验（验证逻辑，不拉起完整应用） ----------

    @Test
    void initialAdminValidationRejectsBlankAndDefaultPasswords() {
        assertThatThrownBy(() -> AdminAccountService.validateInitialAdminCredentials("admin", null))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> AdminAccountService.validateInitialAdminCredentials("admin", ""))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> AdminAccountService.validateInitialAdminCredentials("admin", "   "))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> AdminAccountService.validateInitialAdminCredentials("admin", "admin123"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> AdminAccountService.validateInitialAdminCredentials("admin", "change_me_123"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> AdminAccountService.validateInitialAdminCredentials("admin", "password"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> AdminAccountService.validateInitialAdminCredentials("admin", "admin"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> AdminAccountService.validateInitialAdminCredentials("admin", "eleven-char"))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> AdminAccountService.validateInitialAdminCredentials("", TestAdminCredentials.PASSWORD))
                .isInstanceOf(IllegalStateException.class);
        assertThatCode(() -> AdminAccountService.validateInitialAdminCredentials(
                "admin", TestAdminCredentials.PASSWORD)).doesNotThrowAnyException();
    }

    @Test
    void ensureDefaultAdminCreatesAccountFlaggedForPasswordChange() {
        AdminUserRepository repository = mock(AdminUserRepository.class);
        when(repository.count()).thenReturn(0L);
        AdminAccountService service = new AdminAccountService(repository, new BCryptPasswordEncoder(),
                TestAdminCredentials.USERNAME, TestAdminCredentials.PASSWORD);
        service.ensureDefaultAdminExists();
        ArgumentCaptor<AdminUser> captor = ArgumentCaptor.forClass(AdminUser.class);
        verify(repository).save(captor.capture());
        assertThat(captor.getValue().getUsername()).isEqualTo(TestAdminCredentials.USERNAME);
        assertThat(captor.getValue().getMustChangePassword()).isTrue();
    }

    @Test
    void ensureDefaultAdminSkipsValidationWhenAdminAlreadyExists() {
        AdminUserRepository repository = mock(AdminUserRepository.class);
        when(repository.count()).thenReturn(1L);
        // 升级路径：已有管理员时环境变量被完全忽略，公开默认口令也不应导致启动失败
        AdminAccountService service = new AdminAccountService(repository, new BCryptPasswordEncoder(),
                "admin", "admin123");
        assertThatCode(service::ensureDefaultAdminExists).doesNotThrowAnyException();
        verify(repository, never()).save(any());
    }

    // ---------- L5：UserDetailsService 异常不含尝试的用户名 ----------

    @Test
    void userDetailsServiceErrorDoesNotContainAttemptedUsername() {
        AdminUserRepository repository = mock(AdminUserRepository.class);
        when(repository.findByUsername(anyString())).thenReturn(Optional.empty());
        UserDetailsService userDetailsService =
                new SecurityConfig(new LoginAttemptService()).userDetailsService(repository);
        String attempted = "someone-probing-123";
        assertThatThrownBy(() -> userDetailsService.loadUserByUsername(attempted))
                .isInstanceOf(UsernameNotFoundException.class)
                .hasMessageNotContaining(attempted);
    }

    /** 测试用可推进时钟，用于验证锁定过期而无需真实等待。 */
    static final class MutableClock extends Clock {
        private Instant instant;
        private final ZoneId zone;

        MutableClock(Instant instant) {
            this(instant, ZoneOffset.UTC);
        }

        MutableClock(Instant instant, ZoneId zone) {
            this.instant = instant;
            this.zone = zone;
        }

        @Override
        public ZoneId getZone() {
            return zone;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return new MutableClock(instant, zone);
        }

        @Override
        public Instant instant() {
            return instant;
        }

        void advance(Duration duration) {
            instant = instant.plus(duration);
        }
    }
}
