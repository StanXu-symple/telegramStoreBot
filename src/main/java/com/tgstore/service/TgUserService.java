package com.tgstore.service;

import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.BalanceLog;
import com.tgstore.model.entity.TgUser;
import com.tgstore.model.enums.BalanceLogType;
import com.tgstore.model.enums.UserStatus;
import com.tgstore.repository.BalanceLogRepository;
import com.tgstore.repository.TgUserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Telegram 用户档案、交互会话状态与站内余额流水服务。
 */
@Service
public class TgUserService {

    private final TgUserRepository tgUserRepository;
    private final BalanceLogRepository balanceLogRepository;

    public TgUserService(TgUserRepository tgUserRepository, BalanceLogRepository balanceLogRepository) {
        this.tgUserRepository = tgUserRepository;
        this.balanceLogRepository = balanceLogRepository;
    }

    /**
     * 根据 Telegram 上报的用户信息建档或刷新资料。
     *
     * @param telegramId Telegram 用户数字 ID
     * @param username   Telegram 用户名
     * @param firstName  名
     * @param lastName   姓
     * @return 最新用户实体
     */
    @Transactional
    public TgUser upsertFromTelegram(Long telegramId, String username, String firstName, String lastName) {
        LocalDateTime now = LocalDateTime.now();
        TgUser user = tgUserRepository.findByTelegramId(telegramId).orElseGet(() -> {
            TgUser created = new TgUser();
            created.setTelegramId(telegramId);
            created.setBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            created.setStatus(UserStatus.ACTIVE);
            created.setCreatedAt(now);
            return created;
        });
        user.setUsername(username);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setUpdatedAt(now);
        return tgUserRepository.save(user);
    }

    /**
     * 为 Web 端免登游客按联系邮箱获取或创建关联的买家档案。
     * <p>由于 {@code store_order.tg_user_id} 具有非空外键约束且 {@code tg_user.telegram_id} 唯一，
     * Web 端游客统一分配递减负整数作为虚拟 {@code telegramId}（真实 Telegram 用户私聊 ID 恒为正整数），
     * 既不与任何真实 Telegram 账号冲突，也支持管理员在后台统一封禁恶意邮箱买家或查看关联订单。</p>
     *
     * @param normalizedEmail 已去除空白并转为小写的联系邮箱
     * @return 对应的买家用户实体
     */
    @Transactional
    public TgUser upsertWebGuestByEmail(String normalizedEmail) {
        LocalDateTime now = LocalDateTime.now();
        return tgUserRepository.findByUsernameAndTelegramIdLessThan(normalizedEmail, 0L)
                .map(existing -> {
                    existing.setUpdatedAt(now);
                    return tgUserRepository.save(existing);
                })
                .orElseGet(() -> createSyntheticWebUser(normalizedEmail, OrderConstants.WEB_BUYER_DISPLAY_PREFIX + normalizedEmail, now));
    }

    /**
     * 为新注册的 Web 商城会员创建或复用对应的底层买家用户档案（初始分配负值虚拟 telegramId，后续绑定真实 TG 账号后自动打通）。
     *
     * @param normalizedEmail 小写规范化邮箱
     * @param nickname        会员展示昵称
     * @return 底层买家用户实体
     */
    @Transactional
    public TgUser createOrReuseWebMemberUser(String normalizedEmail, String nickname) {
        LocalDateTime now = LocalDateTime.now();
        return tgUserRepository.findByUsernameAndTelegramIdLessThan(normalizedEmail, 0L)
                .map(existing -> {
                    existing.setFirstName(nickname);
                    existing.setUpdatedAt(now);
                    return tgUserRepository.save(existing);
                })
                .orElseGet(() -> createSyntheticWebUser(normalizedEmail, nickname, now));
    }

    /**
     * 同步更新底层用户的展示昵称。
     *
     * @param userId   用户主键 ID
     * @param nickname 最新昵称
     */
    @Transactional
    public void updateFirstName(Long userId, String nickname) {
        TgUser user = getById(userId);
        user.setFirstName(nickname);
        user.setUpdatedAt(LocalDateTime.now());
        tgUserRepository.save(user);
    }

    private TgUser createSyntheticWebUser(String normalizedEmail, String displayFirstName, LocalDateTime now) {
        Long currentMin = tgUserRepository.findMinWebGuestTelegramId();
        long nextSyntheticId = (currentMin == null || currentMin >= 0L) ? -1L : (currentMin - 1L);
        TgUser created = new TgUser();
        created.setTelegramId(nextSyntheticId);
        created.setUsername(normalizedEmail);
        created.setFirstName(displayFirstName);
        created.setLastName(SettingKeyConstants.EMPTY);
        created.setBalance(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        created.setStatus(UserStatus.ACTIVE);
        created.setCreatedAt(now);
        created.setUpdatedAt(now);
        return tgUserRepository.save(created);
    }

    /**
     * 按主键 ID 查询用户。
     *
     * @param id 用户主键 ID
     * @return 用户实体
     */
    public TgUser getById(Long id) {
        return tgUserRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(MessageConstants.ERR_USER_NOT_FOUND + id));
    }

    /**
     * 按 Telegram 数字 ID 查询用户（邀请人解析等场景使用，不存在时返回空）。
     *
     * @param telegramId Telegram 用户数字 ID
     * @return 用户实体或空
     */
    public Optional<TgUser> getByTelegramId(Long telegramId) {
        return tgUserRepository.findByTelegramId(telegramId);
    }

    /**
     * 查询全部已建档用户（按创建时间倒序）。
     *
     * @return 用户列表
     */
    public List<TgUser> listAllUsers() {
        return tgUserRepository.findAllByOrderByCreatedAtDesc();
    }

    /**
     * 设置用户当前待处理的多步交互状态。
     *
     * @param userId  用户主键 ID
     * @param action  会话状态码（见 UserActionConstants）
     * @param payload 附加负载（如订单号、商品 ID）
     */
    @Transactional
    public void setPendingAction(Long userId, String action, String payload) {
        TgUser user = getById(userId);
        user.setPendingAction(action);
        user.setPendingPayload(payload);
        user.setUpdatedAt(LocalDateTime.now());
        tgUserRepository.save(user);
    }

    /**
     * 清空用户的多步交互会话状态。
     *
     * @param userId 用户主键 ID
     */
    @Transactional
    public void clearPendingAction(Long userId) {
        setPendingAction(userId, null, null);
    }

    /**
     * 切换用户正常/封禁状态。
     *
     * @param userId 用户主键 ID
     */
    @Transactional
    public void toggleStatus(Long userId) {
        TgUser user = getById(userId);
        user.setStatus(user.getStatus() == UserStatus.ACTIVE ? UserStatus.BANNED : UserStatus.ACTIVE);
        user.setUpdatedAt(LocalDateTime.now());
        tgUserRepository.save(user);
    }

    /**
     * 原子变更用户站内余额并记录余额流水。
     *
     * @param userId      用户主键 ID
     * @param delta       变动金额（正数加款，负数扣款）
     * @param type        流水类型
     * @param referenceNo 关联业务单号
     * @param remark      流水备注
     * @return 变更后的用户实体
     */
    @Transactional
    public TgUser changeBalance(Long userId, BigDecimal delta, BalanceLogType type, String referenceNo, String remark) {
        if (delta == null || delta.compareTo(BigDecimal.ZERO) == 0) {
            throw new IllegalArgumentException(MessageConstants.ERR_BALANCE_DELTA_ZERO);
        }
        TgUser user = getById(userId);
        BigDecimal before = user.getBalance() == null ? BigDecimal.ZERO : user.getBalance();
        BigDecimal after = before.add(delta).setScale(2, RoundingMode.HALF_UP);
        // 严禁余额扣成负数，保障账务一致性
        if (after.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalStateException(MessageConstants.ERR_BALANCE_INSUFFICIENT_PREFIX + before.toPlainString());
        }
        LocalDateTime now = LocalDateTime.now();
        user.setBalance(after);
        user.setUpdatedAt(now);
        tgUserRepository.save(user);

        BalanceLog log = new BalanceLog();
        log.setTgUserId(user.getId());
        log.setChangeAmount(delta.setScale(2, RoundingMode.HALF_UP));
        log.setBalanceBefore(before.setScale(2, RoundingMode.HALF_UP));
        log.setBalanceAfter(after);
        log.setType(type);
        log.setReferenceNo(referenceNo);
        log.setRemark(remark);
        log.setCreatedAt(now);
        balanceLogRepository.save(log);
        return user;
    }

    /**
     * 查询指定用户的最近余额流水。
     *
     * @param tgUserId 用户主键 ID
     * @param limit    最大条数
     * @return 余额流水列表
     */
    public List<BalanceLog> listRecentBalanceLogs(Long tgUserId, int limit) {
        return balanceLogRepository.findByTgUserIdOrderByCreatedAtDesc(tgUserId, PageRequest.of(0, limit));
    }

    /**
     * 查询全站最近 50 条余额流水。
     *
     * @return 余额流水列表
     */
    public List<BalanceLog> listLatestBalanceLogs() {
        return balanceLogRepository.findTop50ByOrderByCreatedAtDesc();
    }
}
