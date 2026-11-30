package com.tgstore.repository;

import com.tgstore.model.entity.SupportTicketReply;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * 工单往来记录仓储。
 */
public interface SupportTicketReplyRepository extends JpaRepository<SupportTicketReply, Long> {

    /** 按工单与时间顺序查询全部往来记录 */
    List<SupportTicketReply> findByTicketIdOrderByCreatedAtAsc(Long ticketId);
}
