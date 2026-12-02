package com.tgstore.repository;

import com.tgstore.model.entity.StoreOrder;
import com.tgstore.model.enums.OrderStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface StoreOrderRepository extends JpaRepository<StoreOrder, Long> {

    Optional<StoreOrder> findByOrderNo(String orderNo);

    List<StoreOrder> findByTgUserIdOrderByCreatedAtDesc(Long tgUserId, Pageable pageable);

    List<StoreOrder> findAllByOrderByCreatedAtDesc();

    List<StoreOrder> findByStatusOrderByCreatedAtDesc(OrderStatus status);

    List<StoreOrder> findByStatusAndExpiresAtBefore(OrderStatus status, LocalDateTime now);

    long countByStatus(OrderStatus status);

    long countByCreatedAtGreaterThanEqual(LocalDateTime start);

    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM StoreOrder o " +
            "WHERE o.status IN :statuses AND o.orderType = com.tgstore.model.enums.OrderType.PRODUCT")
    BigDecimal sumSalesAmount(@Param("statuses") List<OrderStatus> statuses);

    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM StoreOrder o " +
            "WHERE o.status IN :statuses AND o.orderType = com.tgstore.model.enums.OrderType.PRODUCT " +
            "AND o.createdAt >= :since")
    BigDecimal sumSalesAmountSince(@Param("statuses") List<OrderStatus> statuses, @Param("since") LocalDateTime since);

    /** 统计某用户已支付商品订单的累计消费（用于会员等级判定） */
    @Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM StoreOrder o " +
            "WHERE o.tgUserId = :tgUserId AND o.status IN :statuses " +
            "AND o.orderType = com.tgstore.model.enums.OrderType.PRODUCT")
    BigDecimal sumUserPaidAmount(@Param("tgUserId") Long tgUserId, @Param("statuses") List<OrderStatus> statuses);

    /** 统计某用户指定状态的订单数（用于个人卡片四类订单数） */
    long countByTgUserIdAndStatusIn(Long tgUserId, List<OrderStatus> statuses);

    /** 统计某用户全部订单数 */
    long countByTgUserId(Long tgUserId);

    /** 查找某网络下待支付且应付金额完全相同的 USDT 订单（用于精确金额匹配与去重） */
    List<StoreOrder> findByStatusAndPayCurrencyAndPayAmount(OrderStatus status, String payCurrency, BigDecimal payAmount);

    /** 按外部交易流水号查找订单（用于 USDT TxHash 去重：payment_trade_no 仅在确认收款时写入） */
    Optional<StoreOrder> findByPaymentTradeNo(String paymentTradeNo);
}
