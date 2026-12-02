package com.tgstore.config;

import com.tgstore.constant.SecurityConstants;
import com.tgstore.service.LoginAttemptService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 登录限流过滤器（安全审计 C3）。
 * <p>在 Spring Security 的用户名密码认证之前拦截 POST /login：若该 IP + 用户名
 * 已被锁定，直接重定向到 {@code /login?error}，与普通登录失败完全一致的通用提示，
 * 不透露账号是否存在、是否被锁定。注意：本过滤器由 SecurityConfig 通过
 * {@code addFilterBefore} 显式挂进安全链，不要再把它注册为 Spring Bean，
 * 否则会被容器自动注册到安全链之外重复执行。</p>
 */
public class LoginAttemptFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(LoginAttemptFilter.class);

    private final LoginAttemptService loginAttemptService;

    public LoginAttemptFilter(LoginAttemptService loginAttemptService) {
        this.loginAttemptService = loginAttemptService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if ("POST".equalsIgnoreCase(request.getMethod()) && isLoginRequest(request)) {
            String username = request.getParameter("username");
            String clientIp = LoginAttemptService.resolveClientIp(request);
            if (loginAttemptService.isLocked(clientIp, username)) {
                log.warn("Blocked admin login attempt from locked-out IP {} for user '{}'.",
                        clientIp, LoginAttemptService.sanitizeForLog(username));
                response.sendRedirect(request.getContextPath() + SecurityConstants.LOGIN_PATH + "?error");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private boolean isLoginRequest(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return SecurityConstants.LOGIN_PATH.equals(path);
    }
}
