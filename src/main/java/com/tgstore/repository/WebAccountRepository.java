package com.tgstore.repository;

import com.tgstore.model.entity.WebAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Web 前台商城注册会员账号数据访问接口。
 */
public interface WebAccountRepository extends JpaRepository<WebAccount, Long> {

    /** 按小写规范化邮箱查询会员账号 */
    Optional<WebAccount> findByEmail(String email);

    /** 按关联的 tg_user 主键查询会员账号 */
    Optional<WebAccount> findByTgUserId(Long tgUserId);

    /** 按专属推广邀请码查询会员账号 */
    Optional<WebAccount> findByInviteCode(String inviteCode);

    /** 按一次性 Telegram 绑定码查询会员账号 */
    Optional<WebAccount> findByBindToken(String bindToken);

    /** 判断指定邮箱是否已注册 */
    boolean existsByEmail(String email);

    /** 判断指定邀请码是否已占用 */
    boolean existsByInviteCode(String inviteCode);
}
