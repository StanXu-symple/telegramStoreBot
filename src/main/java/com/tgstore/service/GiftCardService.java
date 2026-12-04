package com.tgstore.service;

import com.tgstore.constant.MessageConstants;
import com.tgstore.constant.OrderConstants;
import com.tgstore.constant.SettingKeyConstants;
import com.tgstore.model.entity.GiftCard;
import com.tgstore.model.entity.TgUser;
import com.tgstore.model.enums.BalanceLogType;
import com.tgstore.model.enums.GiftCardStatus;
import com.tgstore.model.enums.UserStatus;
import com.tgstore.repository.GiftCardRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 钱包余额礼品卡批量制卡、核销入账与状态管理服务。
 */
@Service
public class GiftCardService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final GiftCardRepository giftCardRepository;
    private final TgUserService tgUserService;

    public GiftCardService(GiftCardRepository giftCardRepository, TgUserService tgUserService) {
        this.giftCardRepository = giftCardRepository;
        this.tgUserService = tgUserService;
    }

    /**
     * 按可选状态筛选礼品卡列表（最新在前）。
     *
     * @param status 可选礼品卡状态
     * @return 礼品卡列表
     */
    public List<GiftCard> listGiftCards(GiftCardStatus status) {
        if (status != null) {
            return giftCardRepository.findByStatusOrderByCreatedAtDesc(status);
        }
        return giftCardRepository.findAllByOrderByCreatedAtDesc();
    }

    /**
     * 查询某会员已成功兑换的历史礼品卡记录。
     *
     * @param tgUserId 底层用户主键 ID
     * @return 已兑换礼品卡列表
     */
    public List<GiftCard> listRedeemedByUser(Long tgUserId) {
        return giftCardRepository.findByRedeemedByUserIdOrderByRedeemedAtDesc(tgUserId);
    }

    /**
     * 后台批量生成指定面额的礼品卡卡密。
     *
     * @param amount    单张面额（必须大于 0，最多 2 位小数）
     * @param count     生成张数（1 ~ 200）
     * @param batchNote 可选批次备注
     * @return 本次新生成的礼品卡卡密原文列表
     */
    @Transactional
    public List<String> generateBatch(BigDecimal amount, int count, String batchNote) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0
                || amount.compareTo(OrderConstants.MAX_RECHARGE_AMOUNT) > 0
                || amount.scale() > OrderConstants.RECHARGE_AMOUNT_SCALE) {
            throw new IllegalArgumentException(MessageConstants.ERR_GIFT_CARD_AMOUNT_INVALID);
        }
        if (count < 1 || count > OrderConstants.GIFT_CARD_MAX_BATCH_SIZE) {
            throw new IllegalArgumentException(MessageConstants.ERR_GIFT_CARD_COUNT_INVALID);
        }

        BigDecimal normalizedAmount = amount.setScale(2, RoundingMode.HALF_UP);
        String cleanNote = batchNote == null || batchNote.isBlank() ? SettingKeyConstants.EMPTY : batchNote.trim();
        LocalDateTime now = LocalDateTime.now();
        List<String> generatedCodes = new ArrayList<>(count);

        for (int i = 0; i < count; i++) {
            String code = generateUniqueCode();
            GiftCard card = new GiftCard();
            card.setCardCode(code);
            card.setAmount(normalizedAmount);
            card.setStatus(GiftCardStatus.AVAILABLE);
            card.setBatchNote(cleanNote.isEmpty() ? null : cleanNote);
            card.setCreatedAt(now);
            giftCardRepository.save(card);
            generatedCodes.add(code);
        }
        return generatedCodes;
    }

    /**
     * 会员在个人中心核销礼品卡，并将卡面金额原子充入站内钱包余额。
     *
     * @param tgUserId 会员关联的底层用户主键 ID
     * @param rawCode  输入的礼品卡卡密
     * @return 核销完成后的礼品卡实体
     */
    @Transactional
    public GiftCard redeem(Long tgUserId, String rawCode) {
        TgUser user = tgUserService.getById(tgUserId);
        if (user.getStatus() == UserStatus.BANNED) {
            throw new IllegalStateException(MessageConstants.ERR_WEB_ACCOUNT_BANNED);
        }
        if (rawCode == null || rawCode.isBlank()) {
            throw new IllegalArgumentException(MessageConstants.ERR_GIFT_CARD_INVALID);
        }
        String normalizedCode = rawCode.trim().toUpperCase(Locale.ROOT);
        GiftCard card = giftCardRepository.findByCardCode(normalizedCode)
                .orElseThrow(() -> new IllegalArgumentException(MessageConstants.ERR_GIFT_CARD_INVALID));

        if (card.getStatus() == GiftCardStatus.REDEEMED) {
            throw new IllegalStateException(MessageConstants.ERR_GIFT_CARD_ALREADY_REDEEMED);
        }
        if (card.getStatus() == GiftCardStatus.DISABLED) {
            throw new IllegalStateException(MessageConstants.ERR_GIFT_CARD_DISABLED);
        }

        // 先更新礼品卡核销状态，再原子增加钱包余额并记录 GIFT_CARD 资金流水
        card.setStatus(GiftCardStatus.REDEEMED);
        card.setRedeemedByUserId(user.getId());
        card.setRedeemedAt(LocalDateTime.now());
        card = giftCardRepository.save(card);

        tgUserService.changeBalance(
                user.getId(),
                card.getAmount().setScale(2, RoundingMode.HALF_UP),
                BalanceLogType.GIFT_CARD,
                card.getCardCode(),
                MessageConstants.REMARK_GIFT_CARD_REDEEM_PREFIX + card.getCardCode()
        );
        return card;
    }

    /**
     * 后台管理员作废一张尚未兑换的礼品卡。
     *
     * @param id 礼品卡主键 ID
     */
    @Transactional
    public void disableCard(Long id) {
        GiftCard card = giftCardRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(MessageConstants.ERR_GIFT_CARD_INVALID));
        if (card.getStatus() == GiftCardStatus.REDEEMED) {
            throw new IllegalStateException(MessageConstants.ERR_GIFT_CARD_ALREADY_REDEEMED);
        }
        card.setStatus(GiftCardStatus.DISABLED);
        giftCardRepository.save(card);
    }

    private String generateUniqueCode() {
        String alphabet = OrderConstants.GIFT_CARD_ALPHABET;
        for (int attempt = 0; attempt < 30; attempt++) {
            StringBuilder sb = new StringBuilder(OrderConstants.PREFIX_GIFT_CARD);
            for (int seg = 0; seg < OrderConstants.GIFT_CARD_SEGMENTS; seg++) {
                if (seg > 0) {
                    sb.append(OrderConstants.GIFT_CARD_SEPARATOR);
                }
                for (int c = 0; c < OrderConstants.GIFT_CARD_SEGMENT_LENGTH; c++) {
                    sb.append(alphabet.charAt(RANDOM.nextInt(alphabet.length())));
                }
            }
            String candidate = sb.toString();
            if (!giftCardRepository.existsByCardCode(candidate)) {
                return candidate;
            }
        }
        return OrderConstants.PREFIX_GIFT_CARD + System.nanoTime();
    }
}
