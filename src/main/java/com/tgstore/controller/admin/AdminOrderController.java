package com.tgstore.controller.admin;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.entity.TgUser;
import com.tgstore.model.enums.OrderStatus;
import com.tgstore.service.OrderService;
import com.tgstore.service.TgUserService;
import com.tgstore.service.WebStoreService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 管理端订单查询、收款审核、人工发货、取消与退款控制器。
 */
@Controller
@RequestMapping(ApiPathConstants.ADMIN_ORDERS)
public class AdminOrderController {

    private final OrderService orderService;
    private final TgUserService tgUserService;
    private final WebStoreService webStoreService;

    public AdminOrderController(OrderService orderService,
                                TgUserService tgUserService,
                                WebStoreService webStoreService) {
        this.orderService = orderService;
        this.tgUserService = tgUserService;
        this.webStoreService = webStoreService;
    }

    /**
     * 展示订单列表（支持按状态筛选）。
     */
    @GetMapping
    public String listOrders(@RequestParam(required = false) OrderStatus status, Model model) {
        List<StoreOrder> orders = orderService.listAllOrders(status);
        Map<Long, TgUser> userMap = new HashMap<>();
        for (TgUser user : tgUserService.listAllUsers()) {
            userMap.put(user.getId(), user);
        }
        model.addAttribute(AdminViewConstants.ATTR_ORDERS, orders);
        model.addAttribute(AdminViewConstants.ATTR_USER_MAP, userMap);
        model.addAttribute(AdminViewConstants.ATTR_WEB_META_MAP, webStoreService.getOrderMetaMap(orders));
        model.addAttribute(AdminViewConstants.ATTR_SELECTED_STATUS, status);
        model.addAttribute(AdminViewConstants.ATTR_STATUSES, OrderStatus.values());
        return AdminViewConstants.VIEW_ORDERS;
    }

    /**
     * 展示单个订单详情与可执行操作面板。
     */
    @GetMapping(ApiPathConstants.ORDER_DETAIL_SUB)
    public String orderDetail(@PathVariable Long id, Model model) {
        StoreOrder order = orderService.getOrder(id);
        TgUser user = tgUserService.getById(order.getTgUserId());
        model.addAttribute(AdminViewConstants.ATTR_ORDER, order);
        model.addAttribute(AdminViewConstants.ATTR_BUYER, user);
        model.addAttribute(AdminViewConstants.ATTR_WEB_ORDER_META, webStoreService.findOrderMeta(order.getId()).orElse(null));
        return AdminViewConstants.VIEW_ORDER_DETAIL;
    }

    /**
     * 管理员审核确认收款并触发发货或余额入账。
     */
    @PostMapping(ApiPathConstants.ORDER_CONFIRM_PAYMENT_SUB)
    public String confirmPayment(@PathVariable Long id,
                                 @RequestParam(required = false) String tradeNo,
                                 @RequestParam(required = false) String adminRemark,
                                 RedirectAttributes redirectAttributes) {
        try {
            orderService.confirmPaymentById(id, tradeNo, adminRemark);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_ORDER_CONFIRMED);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_ORDER_DETAIL_PREFIX + id;
    }

    /**
     * 管理员提交人工发货内容并通知买家。
     */
    @PostMapping(ApiPathConstants.ORDER_DELIVER_SUB)
    public String deliverOrder(@PathVariable Long id,
                               @RequestParam String deliveryContent,
                               @RequestParam(required = false) String adminRemark,
                               RedirectAttributes redirectAttributes) {
        try {
            orderService.deliverManualOrder(id, deliveryContent, adminRemark);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_ORDER_DELIVERED);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_ORDER_DETAIL_PREFIX + id;
    }

    /**
     * 管理员取消订单并释放库存。
     */
    @PostMapping(ApiPathConstants.ORDER_CANCEL_SUB)
    public String cancelOrder(@PathVariable Long id,
                              @RequestParam(required = false) String reason,
                              RedirectAttributes redirectAttributes) {
        try {
            String finalReason = (reason == null || reason.isBlank()) ? MessageConstants.REMARK_ADMIN_CANCELLED : reason;
            orderService.cancelOrder(id, finalReason, true);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_ORDER_CANCELLED);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_ORDER_DETAIL_PREFIX + id;
    }

    /**
     * 管理员将已支付商品订单退款至用户站内余额。
     */
    @PostMapping(ApiPathConstants.ORDER_REFUND_SUB)
    public String refundOrder(@PathVariable Long id,
                              @RequestParam(required = false) String reason,
                              RedirectAttributes redirectAttributes) {
        try {
            orderService.refundOrder(id, reason);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE, MessageConstants.FLASH_ORDER_REFUNDED);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE, e.getMessage());
        }
        return ApiPathConstants.REDIRECT_ORDER_DETAIL_PREFIX + id;
    }
}
