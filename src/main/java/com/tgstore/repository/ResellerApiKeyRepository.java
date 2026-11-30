package com.tgstore.repository;

import com.tgstore.model.entity.ResellerApiKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * 分销商 API 密钥仓储。
 */
public interface ResellerApiKeyRepository extends JpaRepository<ResellerApiKey, Long> {

    /** 按密钥摘要查询（用于调用时比对） */
    Optional<ResellerApiKey> findByKeyHash(String keyHash);

    /** 按用户列出全部密钥（最新在前） */
    List<ResellerApiKey> findByTgUserIdOrderByCreatedAtDesc(Long tgUserId);

    /** 统计某用户当前有效密钥数 */
    long countByTgUserIdAndEnabledTrue(Long tgUserId);
}
