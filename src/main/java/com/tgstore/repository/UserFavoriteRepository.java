package com.tgstore.repository;

import com.tgstore.model.entity.UserFavorite;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * 用户商品收藏仓储。
 */
public interface UserFavoriteRepository extends JpaRepository<UserFavorite, Long> {

    /** 查询某用户是否已收藏某商品 */
    Optional<UserFavorite> findByTgUserIdAndProductId(Long tgUserId, Long productId);

    /** 按时间倒序列出某用户的全部收藏 */
    List<UserFavorite> findByTgUserIdOrderByCreatedAtDesc(Long tgUserId);

    /** 统计某商品的收藏人数 */
    long countByProductId(Long productId);
}
