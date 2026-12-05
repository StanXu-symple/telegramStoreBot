package com.tgstore.controller.admin;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.service.SystemSettingService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * 管理端全局视图公共属性注入与上传异常兜底切面。
 * <p>为所有管理端 Thymeleaf 页面自动注入商城名称、默认货币与当前路由地址，并统一捕获超大文件上传异常。</p>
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

    /**
     * 捕获超出 Servlet multipart 大小上限的文件上传请求，按来源路由友好重定向至对应管理页。
     *
     * @param ex                 上传大小超限异常
     * @param request            HTTP 请求
     * @param redirectAttributes 重定向提示属性
     * @return 对应管理页面重定向路径
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String handleMaxUploadSizeExceeded(MaxUploadSizeExceededException ex,
                                              HttpServletRequest request,
                                              RedirectAttributes redirectAttributes) {
        String uri = request != null && request.getRequestURI() != null ? request.getRequestURI() : SettingKeyConstants.EMPTY;
        if (uri.startsWith(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_CATEGORIES_SUB)) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, MessageConstants.ERR_IMPORT_FILE_TOO_LARGE);
            return ApiPathConstants.REDIRECT_CATEGORIES;
        }
        if (uri.startsWith(ApiPathConstants.ADMIN_BASE + ApiPathConstants.ADMIN_PRODUCTS_SUB)) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, MessageConstants.ERR_IMPORT_FILE_TOO_LARGE);
            return ApiPathConstants.REDIRECT_PRODUCTS;
        }
        if (uri.startsWith(ApiPathConstants.ADMIN_ANNOUNCEMENTS)) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, MessageConstants.ERR_IMPORT_FILE_TOO_LARGE);
            return ApiPathConstants.REDIRECT_ANNOUNCEMENTS;
        }
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE,
                MessageConstants.ERR_SUPPORT_QRCODE_TOO_LARGE);
        redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ACTIVE_TAB,
                AdminViewConstants.SETTINGS_TAB_SUPPORT);
        return ApiPathConstants.REDIRECT_SETTINGS;
    }
}
