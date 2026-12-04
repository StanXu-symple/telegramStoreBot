package com.tgstore.config;

import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.SecurityConstants;
import com.tgstore.model.entity.AdminUser;
import com.tgstore.repository.AdminUserRepository;
import com.tgstore.service.LoginAttemptService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

/**
 * Spring Security 管理端鉴权与外部回调放行安全配置类。
 * <p>安全审计 C3：登录失败按 IP + 用户名限流锁定（见 {@link LoginAttemptService}），
 * 锁定期间即使密码正确也会在认证前直接拒绝；登录失败只记用户名，绝不记密码。
 * 安全审计 L5：账号不存在异常不再包含尝试的用户名。安全审计 M4：显式安全响应头
 * 与会话 Cookie 配置（Cookie 本身见 application.yml 的 server.servlet.session）。</p>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    private final LoginAttemptService loginAttemptService;

    public SecurityConfig(LoginAttemptService loginAttemptService) {
        this.loginAttemptService = loginAttemptService;
    }

    /**
     * 提供 BCrypt 密码加密器。
     *
     * @return PasswordEncoder 实例
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 基于 SQLite admin_user 表加载后台管理员凭据。
     * <p>账号不存在时抛通用异常，不在消息中包含尝试的用户名（L5），避免用户名
     * 枚举信息进入日志。</p>
     *
     * @param adminUserRepository 管理员数据访问接口
     * @return UserDetailsService 实例
     */
    @Bean
    public UserDetailsService userDetailsService(AdminUserRepository adminUserRepository) {
        return username -> {
            AdminUser admin = adminUserRepository.findByUsername(username)
                    .orElseThrow(() -> new UsernameNotFoundException(MessageConstants.ERR_ADMIN_NOT_FOUND));
            return User.withUsername(admin.getUsername())
                    .password(admin.getPasswordHash())
                    .roles(SecurityConstants.ROLE_ADMIN)
                    .disabled(!Boolean.TRUE.equals(admin.getEnabled()))
                    .build();
        };
    }

    /**
     * 登录失败处理：记录一次失败计数（用于限流锁定），记一条仅含用户名的日志，
     * 然后与普通登录失败完全一致地重定向到 {@code /login?error}，不透露失败原因。
     *
     * @return AuthenticationFailureHandler 实例
     */
    @Bean
    public AuthenticationFailureHandler loginFailureHandler() {
        return (request, response, exception) -> {
            String username = request.getParameter("username");
            String clientIp = LoginAttemptService.resolveClientIp(request);
            loginAttemptService.recordFailure(clientIp, username);
            log.warn("Admin login failed for user '{}' from IP {}.",
                    LoginAttemptService.sanitizeForLog(username), clientIp);
            response.sendRedirect(request.getContextPath() + SecurityConstants.LOGIN_PATH + "?error");
        };
    }

    /**
     * 登录成功处理：清除该 IP + 用户名的失败计数，然后按原有行为跳转 /admin。
     *
     * @return AuthenticationSuccessHandler 实例
     */
    @Bean
    public AuthenticationSuccessHandler loginSuccessHandler() {
        SimpleUrlAuthenticationSuccessHandler delegate =
                new SimpleUrlAuthenticationSuccessHandler(ApiPathConstants.ADMIN_BASE);
        delegate.setAlwaysUseDefaultTargetUrl(true);
        return (request, response, authentication) -> {
            String clientIp = LoginAttemptService.resolveClientIp(request);
            loginAttemptService.recordSuccess(clientIp, authentication.getName());
            log.info("Admin login succeeded for user '{}' from IP {}.",
                    authentication.getName(), clientIp);
            delegate.onAuthenticationSuccess(request, response, authentication);
        };
    }

    /**
     * 配置 HTTP 路由鉴权、表单登录、CSRF 豁免规则、登录限流与安全响应头。
     *
     * @param http HttpSecurity 构建器
     * @return SecurityFilterChain 实例
     * @throws Exception 安全链构建异常
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // 对外 Webhook 与支付回调接口使用独立密钥/签名验签，不携带浏览器 CSRF Token
                .csrf(csrf -> csrf.ignoringRequestMatchers(SecurityConstants.API_PATTERN))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                ApiPathConstants.TELEGRAM_WEBHOOK,
                                SecurityConstants.PAYMENT_CALLBACK_PATTERN,
                                SecurityConstants.RESELLER_API_PATTERN,
                                SecurityConstants.ACTUATOR_HEALTH_PATH,
                                SecurityConstants.LOGIN_PATH,
                                SecurityConstants.STATIC_CSS_PATTERN,
                                SecurityConstants.STATIC_JS_PATTERN,
                                SecurityConstants.ROOT_PATH,
                                ApiPathConstants.SHOP_PRODUCTS,
                                SecurityConstants.SHOP_PRODUCTS_PATTERN,
                                ApiPathConstants.SHOP_CART,
                                SecurityConstants.SHOP_CART_PATTERN,
                                ApiPathConstants.SHOP_CHECKOUT,
                                SecurityConstants.SHOP_CHECKOUT_PATTERN,
                                SecurityConstants.SHOP_ORDERS_PATTERN,
                                SecurityConstants.SHOP_ANNOUNCEMENTS_PATH,
                                SecurityConstants.SHOP_ABOUT_PATH
                        ).permitAll()
                        .requestMatchers(ApiPathConstants.ADMIN_BASE, SecurityConstants.ADMIN_PATTERN)
                        .hasRole(SecurityConstants.ROLE_ADMIN)
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage(SecurityConstants.LOGIN_PATH)
                        .failureHandler(loginFailureHandler())
                        .successHandler(loginSuccessHandler())
                        .permitAll()
                )
                .logout(logout -> logout
                        .logoutUrl(SecurityConstants.LOGOUT_PATH)
                        .logoutSuccessUrl(SecurityConstants.LOGOUT_SUCCESS_URL)
                        .permitAll()
                )
                // 显式安全响应头（M4）。应用部署在 HTTPS 反向代理之后，
                // HSTS 只在 HTTPS 响应上由浏览器采纳，对纯 HTTP 直连无影响。
                // 未配 Content-Security-Policy：管理端模板含内联样式，严格 CSP 会破坏页面，
                // 如需加 CSP 请先改造模板再评估。
                .headers(headers -> headers
                        .frameOptions(frame -> frame.deny())
                        .contentTypeOptions(Customizer.withDefaults())
                        // No X-XSS-Protection header: XXSSProtectionHeaderWriter was removed in
                        // Spring Security 6 and browsers have deprecated the header; the
                        // content-type-options header above plus a future CSP cover this.
                        .referrerPolicy(referrer -> referrer.policy(
                                ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                        .httpStrictTransportSecurity(hsts -> hsts
                                .includeSubDomains(true)
                                .maxAgeInSeconds(31536000))
                )
                // 登录限流：锁定检查必须发生在用户名密码认证之前
                .addFilterBefore(new LoginAttemptFilter(loginAttemptService),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
