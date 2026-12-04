package com.tgstore.repository;

import com.tgstore.model.entity.WebLoginLog;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Web 商城安全中心最近登录记录数据访问接口。
 */
public interface WebLoginLogRepository extends JpaRepository<WebLoginLog, Long> {

    /** 查询指定会员最近的登录日志（按时间倒序） */
    List<WebLoginLog> findByWebAccountIdOrderByCreatedAtDesc(Long webAccountId, Pageable pageable);
}
