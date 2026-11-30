package com.tgstore.repository;

import com.tgstore.model.entity.UserReferral;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * 用户邀请关系仓储。
 */
public interface UserReferralRepository extends JpaRepository<UserReferral, Long> {

    /** 按被邀请人查询邀请记录（用于判断是否已登记过邀请人） */
    Optional<UserReferral> findByTgUserId(Long tgUserId);

    /** 按邀请人统计其成功邀请的用户数 */
    long countByReferrerTgUserId(Long referrerTgUserId);

    /** 按邀请人查询全部被邀请记录（用于计算预估佣金） */
    List<UserReferral> findByReferrerTgUserId(Long referrerTgUserId);
}
