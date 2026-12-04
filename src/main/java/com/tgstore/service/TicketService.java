package com.tgstore.service;

import com.tgstore.constant.MessageConstants;
import com.tgstore.model.entity.SupportTicket;
import com.tgstore.model.entity.SupportTicketReply;
import com.tgstore.model.enums.TicketStatus;
import com.tgstore.repository.SupportTicketReplyRepository;
import com.tgstore.repository.SupportTicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 站内工单客服服务。
 * <p>用户在机器人内通过 /help 两步提问创建工单（主题 + 问题描述），工单号格式为
 * # + 8 位大写字母数字，与 Jk Digital 一致。客服在管理后台回复后，回复内容经
 * Telegram 推送给用户；用户可在工单详情页继续追问。</p>
 */
@Service
public class TicketService {

    private static final List<TicketStatus> OPEN_STATUSES = List.of(TicketStatus.OPEN, TicketStatus.REPLIED);

    private final SupportTicketRepository supportTicketRepository;
    private final SupportTicketReplyRepository supportTicketReplyRepository;

    public TicketService(SupportTicketRepository supportTicketRepository,
                         SupportTicketReplyRepository supportTicketReplyRepository) {
        this.supportTicketRepository = supportTicketRepository;
        this.supportTicketReplyRepository = supportTicketReplyRepository;
    }

    /**
     * 创建工单（用户问题描述作为首条往来记录一并保存）。
     *
     * @param tgUserId    提单人用户主键 ID
     * @param subject     工单主题
     * @param description 问题描述
     * @return 新建的工单
     */
    @Transactional
    public SupportTicket createTicket(Long tgUserId, String subject, String description) {
        LocalDateTime now = LocalDateTime.now();
        SupportTicket ticket = new SupportTicket();
        ticket.setTicketNo(generateTicketNo());
        ticket.setTgUserId(tgUserId);
        ticket.setSubject(subject.trim());
        ticket.setStatus(TicketStatus.OPEN);
        ticket.setCreatedAt(now);
        ticket.setUpdatedAt(now);
        ticket = supportTicketRepository.save(ticket);

        SupportTicketReply firstReply = new SupportTicketReply();
        firstReply.setTicketId(ticket.getId());
        firstReply.setAuthorType(MessageConstants.TICKET_AUTHOR_USER);
        firstReply.setContent(description.trim());
        firstReply.setCreatedAt(now);
        supportTicketReplyRepository.save(firstReply);
        return ticket;
    }

    /**
     * 按工单号查询工单。
     *
     * @param ticketNo 工单号
     * @return 工单或 null
     */
    public SupportTicket getByTicketNo(String ticketNo) {
        return supportTicketRepository.findByTicketNo(ticketNo).orElse(null);
    }

    /**
     * 按主键查询工单。
     *
     * @param id 工单主键 ID
     * @return 工单或 null
     */
    public SupportTicket getById(Long id) {
        return supportTicketRepository.findById(id).orElse(null);
    }

    /**
     * 列出某用户未关闭的工单（最新在前）。
     *
     * @param tgUserId 用户主键 ID
     * @return 未关闭工单列表
     */
    public List<SupportTicket> listOpenTicketsByUser(Long tgUserId) {
        return supportTicketRepository.findByTgUserIdAndStatusInOrderByCreatedAtDesc(tgUserId, OPEN_STATUSES);
    }

    /**
     * 列出某用户的全部工单（含待处理、已回复与已关闭，最新在前）。
     *
     * @param tgUserId 用户主键 ID
     * @return 工单列表
     */
    public List<SupportTicket> listAllTicketsByUser(Long tgUserId) {
        return supportTicketRepository.findByTgUserIdOrderByCreatedAtDesc(tgUserId);
    }

    /**
     * 列出全部未关闭工单（管理后台使用，最新在前）。
     *
     * @return 未关闭工单列表
     */
    public List<SupportTicket> listOpenTickets() {
        return supportTicketRepository.findByStatusInOrderByCreatedAtDesc(OPEN_STATUSES);
    }

    /**
     * 列出全部已关闭工单（管理后台使用，最新在前）。
     *
     * @return 已关闭工单列表
     */
    public List<SupportTicket> listClosedTickets() {
        return supportTicketRepository.findByStatusInOrderByCreatedAtDesc(List.of(TicketStatus.CLOSED));
    }

    /**
     * 查询某工单的全部往来记录（按时间顺序）。
     *
     * @param ticketId 工单主键 ID
     * @return 往来记录列表
     */
    public List<SupportTicketReply> listReplies(Long ticketId) {
        return supportTicketReplyRepository.findByTicketIdOrderByCreatedAtAsc(ticketId);
    }

    /**
     * 用户追问：向工单追加一条用户发言，工单回到待处理状态。
     *
     * @param ticket  工单
     * @param content 追问内容
     * @return 是否追加成功（已关闭工单不接受追问）
     */
    @Transactional
    public boolean addUserFollowup(SupportTicket ticket, String content) {
        if (ticket == null || ticket.getStatus() == TicketStatus.CLOSED || content == null || content.isBlank()) {
            return false;
        }
        addReply(ticket, MessageConstants.TICKET_AUTHOR_USER, content.trim());
        ticket.setStatus(TicketStatus.OPEN);
        ticket.setUpdatedAt(LocalDateTime.now());
        supportTicketRepository.save(ticket);
        return true;
    }

    /**
     * 客服回复：向工单追加一条客服发言，工单变为已回复状态。
     *
     * @param ticket  工单
     * @param content 回复内容
     * @return 是否回复成功（已关闭工单不接受回复）
     */
    @Transactional
    public boolean addAdminReply(SupportTicket ticket, String content) {
        if (ticket == null || ticket.getStatus() == TicketStatus.CLOSED || content == null || content.isBlank()) {
            return false;
        }
        addReply(ticket, MessageConstants.TICKET_AUTHOR_ADMIN, content.trim());
        ticket.setStatus(TicketStatus.REPLIED);
        ticket.setUpdatedAt(LocalDateTime.now());
        supportTicketRepository.save(ticket);
        return true;
    }

    /**
     * 关闭工单。
     *
     * @param ticket 工单
     */
    @Transactional
    public void closeTicket(SupportTicket ticket) {
        if (ticket == null || ticket.getStatus() == TicketStatus.CLOSED) {
            return;
        }
        ticket.setStatus(TicketStatus.CLOSED);
        ticket.setUpdatedAt(LocalDateTime.now());
        supportTicketRepository.save(ticket);
    }

    private void addReply(SupportTicket ticket, String authorType, String content) {
        SupportTicketReply reply = new SupportTicketReply();
        reply.setTicketId(ticket.getId());
        reply.setAuthorType(authorType);
        reply.setContent(content);
        reply.setCreatedAt(LocalDateTime.now());
        supportTicketReplyRepository.save(reply);
    }

    /**
     * 生成工单号：# + 8 位大写字母数字，碰撞时重试。
     *
     * @return 唯一工单号
     */
    private String generateTicketNo() {
        SecureRandom random = new SecureRandom();
        String alphabet = MessageConstants.TICKET_NO_ALPHABET;
        for (int attempt = 0; attempt < 10; attempt++) {
            StringBuilder sb = new StringBuilder(MessageConstants.TICKET_NO_PREFIX);
            for (int i = 0; i < MessageConstants.TICKET_NO_RANDOM_LENGTH; i++) {
                sb.append(alphabet.charAt(random.nextInt(alphabet.length())));
            }
            String ticketNo = sb.toString();
            if (supportTicketRepository.findByTicketNo(ticketNo).isEmpty()) {
                return ticketNo;
            }
        }
        // 极小概率下 10 次均碰撞，追加时间戳保证唯一
        return MessageConstants.TICKET_NO_PREFIX + System.currentTimeMillis();
    }
}
