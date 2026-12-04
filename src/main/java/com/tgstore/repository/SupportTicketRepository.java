package com.tgstore.repository;

import com.tgstore.model.entity.SupportTicket;
import com.tgstore.model.enums.TicketStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * 站内工单仓储。
 */
public interface SupportTicketRepository extends JpaRepository<SupportTicket, Long> {

    /** 按工单号查询 */
    Optional<SupportTicket> findByTicketNo(String ticketNo);

    /** 按用户与状态查询工单（用于用户侧工单列表） */
    List<SupportTicket> findByTgUserIdAndStatusInOrderByCreatedAtDesc(Long tgUserId, List<TicketStatus> statuses);

    /** 查询某用户的全部历史工单（最新在前） */
    List<SupportTicket> findByTgUserIdOrderByCreatedAtDesc(Long tgUserId);

    /** 按状态查询工单（用于管理员后台列表，最新在前） */
    List<SupportTicket> findByStatusInOrderByCreatedAtDesc(List<TicketStatus> statuses);

    /** 查询某用户未关闭的工单数 */
    long countByTgUserIdAndStatusIn(Long tgUserId, List<TicketStatus> statuses);
}
