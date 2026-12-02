package com.tgstore.service;

import com.tgstore.constant.OrderConstants;
import com.tgstore.model.entity.Product;
import com.tgstore.model.enums.OrderStatus;
import com.tgstore.repository.ProductRepository;
import com.tgstore.repository.StoreOrderRepository;
import com.tgstore.repository.TgUserRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 管理端仪表盘统计聚合服务。
 */
@Service
public class DashboardService {

    /** 计入成交额的有效已支付订单状态集合 */
    private static final List<OrderStatus> PAID_STATUSES = List.of(
            OrderStatus.PAID_WAITING_DELIVERY,
            OrderStatus.COMPLETED
    );

    private final StoreOrderRepository orderRepository;
    private final TgUserRepository userRepository;
    private final ProductRepository productRepository;
    private final ProductService productService;

    public DashboardService(StoreOrderRepository orderRepository,
                            TgUserRepository userRepository,
                            ProductRepository productRepository,
                            ProductService productService) {
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.productRepository = productRepository;
        this.productService = productService;
    }

    /**
     * 汇总仪表盘所需核心运营指标与低库存商品列表。
     *
     * @return 仪表盘统计快照
     */
    public DashboardStats getStats() {
        LocalDateTime startOfToday = LocalDate.now().atStartOfDay();
        // 挡板支付测试订单不计入仪表盘：只汇总真实订单
        long totalOrders = orderRepository.countByTestOrderFalse();
        long todayOrders = orderRepository.countByTestOrderFalseAndCreatedAtGreaterThanEqual(startOfToday);
        long pendingReviewOrders = orderRepository.countByStatusAndTestOrderFalse(OrderStatus.PENDING_REVIEW);
        long waitingDeliveryOrders = orderRepository.countByStatusAndTestOrderFalse(OrderStatus.PAID_WAITING_DELIVERY);
        BigDecimal totalSales = orderRepository.sumSalesAmount(PAID_STATUSES);
        BigDecimal todaySales = orderRepository.sumSalesAmountSince(PAID_STATUSES, startOfToday);
        long totalUsers = userRepository.count();
        long totalProducts = productRepository.count();
        List<Product> lowStockProducts = productService.findLowStockProducts(OrderConstants.LOW_STOCK_THRESHOLD);

        return new DashboardStats(
                totalOrders,
                todayOrders,
                pendingReviewOrders,
                waitingDeliveryOrders,
                totalSales == null ? BigDecimal.ZERO : totalSales,
                todaySales == null ? BigDecimal.ZERO : todaySales,
                totalUsers,
                totalProducts,
                lowStockProducts
        );
    }

    /**
     * 仪表盘核心统计指标视图对象。
     */
    public record DashboardStats(
            long totalOrders,
            long todayOrders,
            long pendingReviewOrders,
            long waitingDeliveryOrders,
            BigDecimal totalSales,
            BigDecimal todaySales,
            long totalUsers,
            long totalProducts,
            List<Product> lowStockProducts
    ) {
    }
}
