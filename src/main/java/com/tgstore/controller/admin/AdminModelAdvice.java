package com.tgstore.controller.admin;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.service.SystemSettingService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * 管理端全局视图公共属性注入切面。
 * <p>为所有管理端 Thymeleaf 页面自动注入商城名称、默认货币与当前路由地址。</p>
 */
@ControllerAdvice(basePackages = "com.tgstore.controller.admin")
public class AdminModelAdvice {

    private final SystemSettingService settingService;

    public AdminModelAdvice(SystemSettingService settingService) {
        this.settingService = settingService;
    }

    @ModelAttribute(AdminViewConstants.ATTR_STORE_NAME)
    public String storeName() {
        return settingService.get(SettingKeyConstants.STORE_NAME, SettingKeyConstants.DEFAULT_STORE_NAME);
    }

    @ModelAttribute(AdminViewConstants.ATTR_STORE_CURRENCY)
    public String storeCurrency() {
        return settingService.get(SettingKeyConstants.STORE_CURRENCY, SettingKeyConstants.DEFAULT_CURRENCY);
    }

    @ModelAttribute(AdminViewConstants.ATTR_CURRENT_URI)
    public String currentUri(HttpServletRequest request) {
        return request.getRequestURI();
    }
}
