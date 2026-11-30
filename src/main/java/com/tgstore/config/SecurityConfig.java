package com.tgstore.config;

import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.SecurityConstants;
import com.tgstore.model.entity.AdminUser;
import com.tgstore.repository.AdminUserRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Spring Security 管理端鉴权与外部回调放行安全配置类。
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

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
     *
     * @param adminUserRepository 管理员数据访问接口
     * @return UserDetailsService 实例
     */
    @Bean
    public UserDetailsService userDetailsService(AdminUserRepository adminUserRepository) {
        return username -> {
            AdminUser admin = adminUserRepository.findByUsername(username)
                    .orElseThrow(() -> new UsernameNotFoundException(MessageConstants.ERR_ADMIN_NOT_FOUND + ": " + username));
            return User.withUsername(admin.getUsername())
                    .password(admin.getPasswordHash())
                    .roles(SecurityConstants.ROLE_ADMIN)
                    .disabled(!Boolean.TRUE.equals(admin.getEnabled()))
                    .build();
        };
    }

    /**
     * 配置 HTTP 路由鉴权、表单登录与 CSRF 豁免规则。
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
                                SecurityConstants.STATIC_JS_PATTERN
                        ).permitAll()
                        .requestMatchers(SecurityConstants.ROOT_PATH, SecurityConstants.ADMIN_PATTERN)
                        .hasRole(SecurityConstants.ROLE_ADMIN)
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage(SecurityConstants.LOGIN_PATH)
                        .defaultSuccessUrl(ApiPathConstants.ADMIN_BASE, true)
                        .permitAll()
                )
                .logout(logout -> logout
                        .logoutUrl(SecurityConstants.LOGOUT_PATH)
                        .logoutSuccessUrl(SecurityConstants.LOGOUT_SUCCESS_URL)
                        .permitAll()
                );
        return http.build();
    }
}
