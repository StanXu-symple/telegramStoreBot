package com.tgstore.controller.admin;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.SecurityConstants;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 后台登录页与管理端口根路径跳转控制器。
 */
@Controller
public class AuthController {

    /**
     * 管理端口根路径重定向至后台仪表盘。
     *
     * @return 重定向视图指令
     */
    @GetMapping(SecurityConstants.ROOT_PATH)
    public String home() {
        return ApiPathConstants.REDIRECT_ADMIN;
    }

    /**
     * 渲染管理员登录页。
     *
     * @return 登录页模板名
     */
    @GetMapping(SecurityConstants.LOGIN_PATH)
    public String login() {
        return AdminViewConstants.VIEW_LOGIN;
    }
}
