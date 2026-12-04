package com.tgstore.repository;

import com.tgstore.model.entity.GiftCard;
import com.tgstore.model.enums.GiftCardStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * 钱包余额礼品卡数据访问接口。
 */
public interface GiftCardRepository extends JpaRepository<GiftCard, Long> {

    /** 按规范化礼品卡卡密查询 */
    Optional<GiftCard> findByCardCode(String cardCode);

    /** 判断卡密是否已存在 */
    boolean existsByCardCode(String cardCode);

    /** 按创建时间倒序查询全部礼品卡 */
    List<GiftCard> findAllByOrderByCreatedAtDesc();

    /** 按状态筛选礼品卡（最新在前） */
    List<GiftCard> findByStatusOrderByCreatedAtDesc(GiftCardStatus status);

    /** 查询某会员已兑换过的全部礼品卡记录 */
    List<GiftCard> findByRedeemedByUserIdOrderByRedeemedAtDesc(Long redeemedByUserId);
}
