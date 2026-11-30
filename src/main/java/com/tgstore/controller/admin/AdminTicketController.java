package com.tgstore.controller.admin;

import com.tgstore.constant.AdminViewConstants;
import com.tgstore.constant.ApiPathConstants;
import com.tgstore.constant.MessageConstants;
import com.tgstore.model.entity.SupportTicket;
import com.tgstore.model.entity.TgUser;
import com.tgstore.service.TelegramNotifier;
import com.tgstore.service.TgUserService;
import com.tgstore.service.TicketService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/**
 * 管理端站内工单管理控制器。
 * <p>客服按顺序处理用户在机器人内通过 /help 创建的工单，回复后经机器人推送给用户。</p>
 */
@Controller
@RequestMapping(ApiPathConstants.ADMIN_TICKETS)
public class AdminTicketController {

    private final TicketService ticketService;
    private final TgUserService tgUserService;
    private final TelegramNotifier telegramNotifier;

    public AdminTicketController(TicketService ticketService,
                                 TgUserService tgUserService,
                                 TelegramNotifier telegramNotifier) {
        this.ticketService = ticketService;
        this.tgUserService = tgUserService;
        this.telegramNotifier = telegramNotifier;
    }

    /**
     * 工单列表（默认未关闭，可按 status=closed 查看已关闭）。
     */
    @GetMapping
    public String ticketsPage(@RequestParam(defaultValue = "open") String status, Model model) {
        List<SupportTicket> tickets = "closed".equalsIgnoreCase(status)
                ? ticketService.listClosedTickets() : ticketService.listOpenTickets();
        model.addAttribute(AdminViewConstants.ATTR_TICKETS, tickets);
        model.addAttribute(AdminViewConstants.ATTR_SELECTED_TICKET_STATUS, status);
        return AdminViewConstants.VIEW_TICKETS;
    }

    /**
     * 工单详情与往来记录。
     */
    @GetMapping(ApiPathConstants.TICKET_DETAIL_SUB)
    public String ticketDetail(@PathVariable Long id, Model model) {
        SupportTicket ticket = ticketService.getById(id);
        if (ticket == null) {
            return ApiPathConstants.REDIRECT_TICKETS;
        }
        model.addAttribute(AdminViewConstants.ATTR_TICKET, ticket);
        model.addAttribute(AdminViewConstants.ATTR_TICKET_REPLIES, ticketService.listReplies(id));
        model.addAttribute(AdminViewConstants.ATTR_BUYER, tgUserService.getById(ticket.getTgUserId()));
        return AdminViewConstants.VIEW_TICKET_DETAIL;
    }

    /**
     * 客服回复工单，回复后经机器人推送给用户。
     */
    @PostMapping(ApiPathConstants.TICKET_REPLY_SUB)
    public String replyTicket(@PathVariable Long id,
                              @RequestParam(defaultValue = "") String content,
                              RedirectAttributes redirectAttributes) {
        SupportTicket ticket = ticketService.getById(id);
        if (ticket == null) {
            return ApiPathConstants.REDIRECT_TICKETS;
        }
        if (content == null || content.isBlank()) {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE,
                    MessageConstants.ERR_TICKET_REPLY_REQUIRED);
            return ApiPathConstants.REDIRECT_TICKET_DETAIL_PREFIX + id;
        }
        if (ticketService.addAdminReply(ticket, content.trim())) {
            TgUser buyer = tgUserService.getById(ticket.getTgUserId());
            String msg = String.format(MessageConstants.TG_TICKET_ADMIN_REPLY_FMT,
                    ticket.getTicketNo(), content.trim());
            telegramNotifier.notifyUser(buyer.getTelegramId(), msg);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                    MessageConstants.FLASH_TICKET_REPLIED);
        } else {
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_ERROR_MESSAGE,
                    MessageConstants.TG_TICKET_CLOSED_MSG);
        }
        return ApiPathConstants.REDIRECT_TICKET_DETAIL_PREFIX + id;
    }

    /**
     * 关闭工单。
     */
    @PostMapping(ApiPathConstants.TICKET_CLOSE_SUB)
    public String closeTicket(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        SupportTicket ticket = ticketService.getById(id);
        if (ticket != null) {
            ticketService.closeTicket(ticket);
            redirectAttributes.addFlashAttribute(AdminViewConstants.ATTR_SUCCESS_MESSAGE,
                    MessageConstants.FLASH_TICKET_CLOSED);
        }
        return ApiPathConstants.REDIRECT_TICKET_DETAIL_PREFIX + id;
    }
}
