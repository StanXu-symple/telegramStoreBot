package com.tgstore.controller.admin;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.SecurityConstants;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 后台管理员登录页控制器。
 */
@Controller
public class AuthController {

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
