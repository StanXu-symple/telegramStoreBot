package com.tgstore.controller.admin;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.model.entity.StoreOrder;
import com.tgstore.service.DashboardService;
import com.tgstore.service.OrderService;
import com.tgstore.service.ProductService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.List;

/**
 * 管理端仪表盘首页控制器。
 */
@Controller
@RequestMapping(ApiPathConstants.ADMIN_BASE)
public class AdminDashboardController {

    private final DashboardService dashboardService;
    private final OrderService orderService;
    private final ProductService productService;

    public AdminDashboardController(DashboardService dashboardService,
                                    OrderService orderService,
                                    ProductService productService) {
        this.dashboardService = dashboardService;
        this.orderService = orderService;
        this.productService = productService;
    }

    /**
     * 渲染仪表盘统计概览、最近订单与低库存提醒。
     *
     * @param model 视图模型
     * @return 仪表盘模板名
     */
    @GetMapping
    public String dashboard(Model model) {
        DashboardService.DashboardStats stats = dashboardService.getStats();
        List<StoreOrder> allOrders = orderService.listAllOrders(null);
        List<StoreOrder> recentOrders = allOrders.size() > OrderConstants.DASHBOARD_RECENT_ORDER_LIMIT
                ? allOrders.subList(0, OrderConstants.DASHBOARD_RECENT_ORDER_LIMIT) : allOrders;

        model.addAttribute(AdminViewConstants.ATTR_STATS, stats);
        model.addAttribute(AdminViewConstants.ATTR_RECENT_ORDERS, recentOrders);
        model.addAttribute(AdminViewConstants.ATTR_LOW_STOCK_MAP, productService.getAvailableStockMap(stats.lowStockProducts()));
        return AdminViewConstants.VIEW_DASHBOARD;
    }
}
