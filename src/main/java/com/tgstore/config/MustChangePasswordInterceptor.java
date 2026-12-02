package com.tgstore.config;

import com.tgstore.constant.ApiPathConstants;
import com.tgstore.service.AdminAccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 首次登录强制改密拦截器（安全审计 C2）。
 * <p>已登录且 {@code mustChangePassword=true} 的管理员访问任何 /admin/** 页面时，
 * 一律重定向到 /admin/settings（密码修改页除外），直到改密成功清除标记为止。
 * 未登录请求直接放行，由 Spring Security 自行跳转登录页。</p>
 */
@Component
public class MustChangePasswordInterceptor implements HandlerInterceptor {

    private final AdminAccountService adminAccountService;

    public MustChangePasswordInterceptor(AdminAccountService adminAccountService) {
        this.adminAccountService = adminAccountService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return true;
        }
        String uri = request.getRequestURI().substring(request.getContextPath().length());
        if (isPasswordChangePage(uri)) {
            return true;
        }
        if (adminAccountService.isPasswordChangeRequired(authentication.getName())) {
            response.sendRedirect(request.getContextPath()
                    + ApiPathConstants.ADMIN_SETTINGS + "?changePasswordRequired");
            return false;
        }
        return true;
    }

    private boolean isPasswordChangePage(String uri) {
        return ApiPathConstants.ADMIN_SETTINGS.equals(uri)
                || (ApiPathConstants.ADMIN_SETTINGS + ApiPathConstants.SETTINGS_PASSWORD_SUB).equals(uri);
    }
}
