package com.tgstore.service;

import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.enums.MembershipLevel;
import com.tgstore.model.enums.OrderStatus;
import com.tgstore.repository.StoreOrderRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

/**
 * 会员等级服务。
 * <p>等级按用户累计消费（已支付商品订单金额合计，含待发货与已完成）划分，
 * 升级门槛由管理后台配置（level.silver.min_spend 等）。默认门槛为保守估计值，
 * Jk 侧真实门槛未验证，待手机核对后在后台调整。</p>
 */
@Service
public class MembershipService {

    private final StoreOrderRepository storeOrderRepository;
    private final SystemSettingService settingService;

    public MembershipService(StoreOrderRepository storeOrderRepository, SystemSettingService settingService) {
        this.storeOrderRepository = storeOrderRepository;
        this.settingService = settingService;
    }

    /**
     * 统计用户累计消费（已支付商品订单金额合计）。
     *
     * @param tgUserId 用户主键 ID
     * @return 累计消费金额
     */
    public BigDecimal cumulativeSpend(Long tgUserId) {
        return storeOrderRepository.sumUserPaidAmount(tgUserId,
                List.of(OrderStatus.PAID_WAITING_DELIVERY, OrderStatus.COMPLETED));
    }

    /**
     * 按累计消费判定会员等级。
     *
     * @param cumulativeSpend 累计消费金额
     * @return 当前会员等级
     */
    public MembershipLevel levelFor(BigDecimal cumulativeSpend) {
        BigDecimal spend = cumulativeSpend == null ? BigDecimal.ZERO : cumulativeSpend;
        if (spend.compareTo(vipMinSpend()) >= 0) {
            return MembershipLevel.VIP;
        }
        if (spend.compareTo(goldMinSpend()) >= 0) {
            return MembershipLevel.GOLD;
        }
        if (spend.compareTo(silverMinSpend()) >= 0) {
            return MembershipLevel.SILVER;
        }
        return MembershipLevel.BRONZE;
    }

    /**
     * 计算用户距下一等级还差多少累计消费；已达最高等级时返回零。
     *
     * @param tgUserId 用户主键 ID
     * @return 距下一等级的差额
     */
    public BigDecimal amountToNextLevel(Long tgUserId) {
        BigDecimal spend = cumulativeSpend(tgUserId);
        MembershipLevel level = levelFor(spend);
        return switch (level) {
            case BRONZE -> silverMinSpend().subtract(spend).max(BigDecimal.ZERO);
            case SILVER -> goldMinSpend().subtract(spend).max(BigDecimal.ZERO);
            case GOLD -> vipMinSpend().subtract(spend).max(BigDecimal.ZERO);
            case VIP -> BigDecimal.ZERO;
        };
    }

    /**
     * 统计用户四类订单数：全部、待付款、待发货、已完成（主菜单个人卡片展示）。
     *
     * @param tgUserId 用户主键 ID
     * @return 顺序为 [全部, 待付款, 待发货, 已完成] 的计数数组
     */
    public long[] orderCounts(Long tgUserId) {
        long total = storeOrderRepository.countByTgUserId(tgUserId);
        long pendingPayment = storeOrderRepository.countByTgUserIdAndStatusIn(tgUserId,
                List.of(OrderStatus.PENDING_PAYMENT, OrderStatus.PENDING_REVIEW));
        long waitingDelivery = storeOrderRepository.countByTgUserIdAndStatusIn(tgUserId,
                List.of(OrderStatus.PAID_WAITING_DELIVERY));
        long completed = storeOrderRepository.countByTgUserIdAndStatusIn(tgUserId,
                List.of(OrderStatus.COMPLETED));
        return new long[]{total, pendingPayment, waitingDelivery, completed};
    }

    /**
     * 汇总用户会员信息（等级、累计消费、距下一级差额、四类订单数），供主菜单个人卡片使用。
     *
     * @param tgUserId 用户主键 ID
     * @return 会员信息快照
     */
    public MembershipInfo membershipInfo(Long tgUserId) {
        BigDecimal spend = cumulativeSpend(tgUserId);
        MembershipLevel level = levelFor(spend);
        BigDecimal toNext = amountToNextLevel(tgUserId);
        long[] counts = orderCounts(tgUserId);
        return new MembershipInfo(level, spend, toNext, counts[0], counts[1], counts[2], counts[3]);
    }

    /** Silver 升级门槛（后台可配） */
    public BigDecimal silverMinSpend() {
        return settingService.getBigDecimal(SettingKeyConstants.LEVEL_SILVER_MIN_SPEND,
                new BigDecimal(SettingKeyConstants.DEFAULT_LEVEL_SILVER_MIN_SPEND_STR));
    }

    /** Gold 升级门槛（后台可配） */
    public BigDecimal goldMinSpend() {
        return settingService.getBigDecimal(SettingKeyConstants.LEVEL_GOLD_MIN_SPEND,
                new BigDecimal(SettingKeyConstants.DEFAULT_LEVEL_GOLD_MIN_SPEND_STR));
    }

    /** VIP 升级门槛（后台可配） */
    public BigDecimal vipMinSpend() {
        return settingService.getBigDecimal(SettingKeyConstants.LEVEL_VIP_MIN_SPEND,
                new BigDecimal(SettingKeyConstants.DEFAULT_LEVEL_VIP_MIN_SPEND_STR));
    }

    /**
     * 会员信息快照记录。
     *
     * @param level           当前等级
     * @param cumulativeSpend 累计消费
     * @param amountToNext    距下一等级还差
     * @param totalOrders     全部订单数
     * @param pendingPayment  待付款订单数
     * @param waitingDelivery 待发货订单数
     * @param completed       已完成订单数
     */
    public record MembershipInfo(MembershipLevel level, BigDecimal cumulativeSpend, BigDecimal amountToNext,
                                 long totalOrders, long pendingPayment, long waitingDelivery, long completed) {
    }
}
