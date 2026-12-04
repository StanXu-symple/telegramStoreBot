package com.tgstore.repository;

import com.tgstore.model.entity.TgUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

/**
 * 商城买家用户（含 Telegram 用户与 Web 免登游客虚拟档案）数据访问接口。
 */
public interface TgUserRepository extends JpaRepository<TgUser, Long> {

    Optional<TgUser> findByTelegramId(Long telegramId);

    /**
     * 按规范化邮箱与负数虚拟 Telegram ID 标识检索 Web 免登买家档案。
     *
     * @param username 规范化后的小写联系邮箱
     * @param boundary 虚拟 ID 边界（固定传 0L，Web 游客的 telegramId 恒小于 0）
     * @return 已建档的 Web 买家用户
     */
    Optional<TgUser> findByUsernameAndTelegramIdLessThan(String username, Long boundary);

    /**
     * 查询当前最小的负数虚拟 Telegram ID（无记录时返回 0），用于无冲突分配下一个负整数 ID。
     *
     * @return 当前最小负数 ID 或 0
     */
    @Query("SELECT COALESCE(MIN(u.telegramId), 0) FROM TgUser u WHERE u.telegramId < 0")
    Long findMinWebGuestTelegramId();

    List<TgUser> findAllByOrderByCreatedAtDesc();
}
