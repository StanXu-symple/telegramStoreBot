package com.tgstore.config;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.service.AdminAccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.support.SessionFlashMapManager;

/**
 * 首次登录强制改密拦截器（安全审计 C2）。
 * <p>已登录且 {@code mustChangePassword=true} 的管理员访问任何 /admin/** 页面时，
 * 一律重定向到 /admin/settings（密码修改页除外），直到改密成功清除标记为止。
 * 未登录请求直接放行，由 Spring Security 自行跳转登录页。</p>
 */
@Component
public class MustChangePasswordInterceptor implements HandlerInterceptor {

    private static final Logger log = LoggerFactory.getLogger(MustChangePasswordInterceptor.class);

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
            // 拦截是一次管理操作被拒绝，必须让管理员看到原因：裸重定向会静默丢掉
            // 请求体与结果，页面只会“刷新一下”，排障时无法区分拦截与成功。
            // 因此同时做三件事：记日志（用户名+被拦 URI，不记任何密钥）、把错误
            // 写进 FlashMap（随重定向带到设置页显示）、保留查询参数供设置页兜底显示。
            log.warn("拦截管理请求：账号 '{}' 尚未修改初始密码，拒绝访问 {}，本次操作未执行",
                    authentication.getName(), uri);
            FlashMap flashMap = new FlashMap();
            flashMap.put(AdminViewConstants.ATTR_ERROR_MESSAGE, MessageConstants.FLASH_PASSWORD_CHANGE_REQUIRED);
            new SessionFlashMapManager().saveOutputFlashMap(flashMap, request, response);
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
