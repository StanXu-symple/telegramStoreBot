package com.tgstore.repository;

import com.tgstore.model.entity.CardKey;
import com.tgstore.model.enums.CardKeyStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 商品卡密库存数据访问仓库。
 */
public interface CardKeyRepository extends JpaRepository<CardKey, Long> {

    long countByProductIdAndStatus(Long productId, CardKeyStatus status);

    long countByStatus(CardKeyStatus status);

    long countByProductId(Long productId);

    /** 旧卡先发（FIFO）：按主键升序提取指定数量可用卡密 */
    List<CardKey> findByProductIdAndStatusOrderByIdAsc(Long productId, CardKeyStatus status, Pageable pageable);

    /** 新卡先发（LIFO）：按主键降序提取指定数量可用卡密 */
    List<CardKey> findByProductIdAndStatusOrderByIdDesc(Long productId, CardKeyStatus status, Pageable pageable);

    /** 查询指定商品下指定状态的全部卡密（用于随机发卡洗牌抽取与导入去重比对） */
    List<CardKey> findByProductIdAndStatus(Long productId, CardKeyStatus status);

    List<CardKey> findByProductIdOrderByIdDesc(Long productId);

    List<CardKey> findAllByOrderByIdDesc();

    List<CardKey> findByOrderId(Long orderId);
}
