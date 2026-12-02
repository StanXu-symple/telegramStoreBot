package com.tgstore.controller.admin;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.enums.PaymentMethod;
import com.tgstore.model.enums.StubScenario;
import com.tgstore.service.OrderService;
import com.tgstore.service.PaymentStubService;
import com.tgstore.service.SystemSettingService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * 管理端挡板配置 / 测试支付控制器（TEST ONLY，仅测试模式可用）。
 * <p>展示测试模式当前状态（含 TEST_MODE 环境变量覆盖值）与待模拟的测试订单，
 * 管理员可在此对任一测试订单触发一次模拟到账。模拟本身走
 * {@link PaymentStubService}，与机器人端共用同一套模拟器；测试模式关闭时
 * 页面只作展示，任何模拟请求都会被服务层拒绝。</p>
 */
@Controller
@RequestMapping(ApiPathConstants.ADMIN_TEST_PAYMENTS)
public class AdminTestPaymentController {

    private final PaymentStubService paymentStubService;
    private final SystemSettingService settingService;
    private final OrderService orderService;

    public AdminTestPaymentController(PaymentStubService paymentStubService,
                                      SystemSettingService settingService,
                                      OrderService orderService) {
        this.paymentStubService = paymentStubService;
        this.settingService = settingService;
        this.orderService = orderService;
    }

    /**
     * 展示挡板配置页：测试模式状态、环境变量覆盖值与待模拟测试订单。
     *
     * @param model 视图模型
     * @return 挡板配置页视图
     */
    @GetMapping
    public String testPaymentsPage(Model model) {
        model.addAttribute(AdminViewConstants.ATTR_TEST_MODE_ENABLED, paymentStubService.isTestModeEnabled());
        model.addAttribute(AdminViewConstants.ATTR_TEST_MODE_ENV, settingService.getTestModeEnvOverride());
        List<StoreOrder> testOrders = paymentStubService.listPendingTestOrders();
        model.addAttribute(AdminViewConstants.ATTR_TEST_ORDERS, testOrders);
        model.addAttribute(AdminViewConstants.ATTR_STUB_SCENARIOS, StubScenario.values());
        return AdminViewConstants.VIEW_TEST_PAYMENTS;
    }

    /**
     * 对指定测试订单触发一次模拟到账。
     * <p>渠道取订单自身的支付方式（USDT / 第三方网关 / 人工转账），场景由表单选择；
     * 渠道与场景不匹配时服务层抛 IllegalArgumentException，页面展示错误提示。</p>
     *
     * @param orderNo           订单号
     * @param scenarioCode      模拟场景代码
     * @param redirectAttributes Flash 提示
     * @return 重定向回挡板配置页
     */
    @PostMapping(ApiPathConstants.TEST_PAYMENTS_SIMULATE_SUB)
    public String simulate(@RequestParam String orderNo,
                           @RequestParam String scenarioCode,
                           RedirectAttributes redirectAttributes) {
        try {
            StubScenario scenario = StubScenario.fromCode(scenarioCode);
            // 订单本身由 OrderService 查找；测试模式/测试订单/渠道场景校验全部由模拟服务负责，
            // 拒绝原因原样展示，避免控制器提前拦截掩盖真实原因
            StoreOrder order = orderService.getByOrderNo(orderNo);
            PaymentMethod channel = order.getPaymentMethod();
            PaymentStubService.StubResult result = paymentStubService.simulate(orderNo, channel, scenario);
            String flash = String.format(MessageConstants.FLASH_STUB_SIMULATED_FMT,
                    result.message(), result.httpStatus());
            if (result.ok()) {
                redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, flash);
            } else {
                redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, flash);
            }
        } catch (IllegalArgumentException | IllegalStateException e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_PREFIX + ApiPathConstants.ADMIN_TEST_PAYMENTS;
    }
}
