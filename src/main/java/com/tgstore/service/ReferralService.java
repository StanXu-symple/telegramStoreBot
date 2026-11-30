package com.tgstore.service;

import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.UserReferral;
import com.tgstore.model.enums.OrderStatus;
import com.tgstore.repository.StoreOrderRepository;
import com.tgstore.repository.UserReferralRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 邀请赚钱服务。
 * <p>邀请链接格式为 https://t.me/&lt;机器人用户名&gt;?start=ref_&lt;邀请人 Telegram ID&gt;，
 * 与 Jk Digital 一致。被邀请人首次进店时登记邀请关系，只记首次邀请人。
 * 返利比例、佣金结算规则等未知数值一律走管理后台配置（invite.commission.rate 等），
 * 默认比例为保守估计值，待手机核对；佣金默认仅统计不自动入账。</p>
 */
@Service
public class ReferralService {

    private final UserReferralRepository userReferralRepository;
    private final StoreOrderRepository storeOrderRepository;
    private final SystemSettingService settingService;

    public ReferralService(UserReferralRepository userReferralRepository,
                           StoreOrderRepository storeOrderRepository,
                           SystemSettingService settingService) {
        this.userReferralRepository = userReferralRepository;
        this.storeOrderRepository = storeOrderRepository;
        this.settingService = settingService;
    }

    /**
     * 生成用户专属邀请链接。
     *
     * @param botUsername    机器人用户名（不含 @）
     * @param telegramUserId 邀请人 Telegram ID
     * @return 邀请链接
     */
    public String buildInviteLink(String botUsername, Long telegramUserId) {
        return "https://t.me/" + botUsername + "?start=ref_" + telegramUserId;
    }

    /**
     * 登记邀请关系：新用户首次通过邀请链接进店时调用。
     * 同一用户已有邀请记录、邀请人不存在或自邀时不做任何处理。
     *
     * @param tgUserId       被邀请人用户主键 ID
     * @param referrerUserId 邀请人用户主键 ID
     */
    @Transactional
    public void recordReferral(Long tgUserId, Long referrerUserId) {
        if (tgUserId == null || referrerUserId == null || tgUserId.equals(referrerUserId)) {
            return;
        }
        if (userReferralRepository.findByTgUserId(tgUserId).isPresent()) {
            return;
        }
        UserReferral referral = new UserReferral();
        referral.setTgUserId(tgUserId);
        referral.setReferrerTgUserId(referrerUserId);
        referral.setCreatedAt(LocalDateTime.now());
        userReferralRepository.save(referral);
    }

    /**
     * 统计邀请人数。
     *
     * @param referrerUserId 邀请人用户主键 ID
     * @return 成功邀请的用户数
     */
    public long inviteCount(Long referrerUserId) {
        return userReferralRepository.countByReferrerTgUserId(referrerUserId);
    }

    /**
     * 估算邀请佣金：被邀请人已支付商品订单金额合计 × 后台配置的返利比例。
     * 仅为统计口径，不自动入账（是否自动发放由 invite.commission.auto_credit 控制）。
     *
     * @param referrerUserId 邀请人用户主键 ID
     * @return 预估佣金金额
     */
    public BigDecimal estimatedCommission(Long referrerUserId) {
        BigDecimal rate = settingService.getBigDecimal(SettingKeyConstants.INVITE_COMMISSION_RATE,
                new BigDecimal(SettingKeyConstants.DEFAULT_INVITE_COMMISSION_RATE_STR));
        BigDecimal total = BigDecimal.ZERO;
        List<UserReferral> referrals = userReferralRepository.findByReferrerTgUserId(referrerUserId);
        for (UserReferral referral : referrals) {
            BigDecimal spend = storeOrderRepository.sumUserPaidAmount(referral.getTgUserId(),
                    List.of(OrderStatus.PAID_WAITING_DELIVERY, OrderStatus.COMPLETED));
            total = total.add(spend == null ? BigDecimal.ZERO : spend);
        }
        return total.multiply(rate);
    }

    /**
     * 汇总邀请页数据（邀请人数与预估佣金）。
     *
     * @param referrerUserId 邀请人用户主键 ID
     * @return 邀请统计快照
     */
    public InviteStats inviteStats(Long referrerUserId) {
        return new InviteStats(inviteCount(referrerUserId), estimatedCommission(referrerUserId));
    }

    /**
     * 邀请统计快照记录。
     *
     * @param inviteCount         已邀请人数
     * @param estimatedCommission 预估佣金
     */
    public record InviteStats(long inviteCount, BigDecimal estimatedCommission) {
    }
}
