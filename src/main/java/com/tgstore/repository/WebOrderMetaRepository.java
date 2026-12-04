package com.tgstore.repository;

import com.tgstore.model.entity.WebOrderMeta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Web 端游客订单扩展凭证数据访问接口。
 */
public interface WebOrderMetaRepository extends JpaRepository<WebOrderMeta, Long> {

    /**
     * 按唯一订单号查询 Web 订单扩展元数据。
     *
     * @param orderNo 唯一订单编号
     * @return 扩展凭证元数据
     */
    Optional<WebOrderMeta> findByOrderNo(String orderNo);

    /**
     * 按规范化后的小写邮箱查询关联的全部 Web 订单凭证（按创建时间倒序）。
     *
     * @param email 规范化小写邮箱
     * @return 订单凭证列表
     */
    List<WebOrderMeta> findByEmailOrderByCreatedAtDesc(String email);
}
