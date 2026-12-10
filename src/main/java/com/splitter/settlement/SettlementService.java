package com.splitter.settlement;

import com.splitter.common.BadRequestException;
import com.splitter.common.ForbiddenException;
import com.splitter.common.NotFoundException;
import com.splitter.group.ExpenseAccessSupport;
import com.splitter.settlement.SettlementDtos.BalanceView;
import com.splitter.settlement.SettlementDtos.CreateSettlementRequest;
import com.splitter.settlement.SettlementDtos.SettlementView;
import com.splitter.settlement.SettlementDtos.SimplifiedPaymentView;
import com.splitter.settlement.SettlementDtos.SimplifyResult;
import com.splitter.settlement.SettlementDtos.UpiLinkView;
import com.splitter.user.User;
import com.splitter.user.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.net.URLEncoder;
import java.util.List;
import java.util.Map;

@Service
public class SettlementService {

    private final SettlementRepository settlements;
    private final UserRepository users;
    private final ExpenseAccessSupport access;
    private final BalanceService balanceService;

    public SettlementService(SettlementRepository settlements, UserRepository users, ExpenseAccessSupport access,
                              BalanceService balanceService) {
        this.settlements = settlements;
        this.users = users;
        this.access = access;
        this.balanceService = balanceService;
    }

    @Transactional
    public SettlementView create(Long groupId, Long requesterId, CreateSettlementRequest req, String idempotencyKey) {
        access.requireMember(groupId, requesterId);
        access.requireMember(groupId, req.toUserId());
        if (requesterId.equals(req.toUserId())) {
            throw new BadRequestException("You cannot settle up with yourself");
        }

        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            var existing = settlements.findByGroupIdAndIdempotencyKey(groupId, idempotencyKey);
            if (existing.isPresent()) {
                return toView(existing.get());
            }
        }

        Settlement settlement = new Settlement(groupId, requesterId, req.toUserId(), req.amountPaise(),
                idempotencyKey);
        try {
            settlement = settlements.save(settlement);
        } catch (DataIntegrityViolationException e) {
            return settlements.findByGroupIdAndIdempotencyKey(groupId, idempotencyKey)
                    .map(this::toView)
                    .orElseThrow(() -> e);
        }
        return toView(settlement);
    }

    /**
     * Only the recipient (to_user) confirms that the money actually arrived. Idempotent: confirming an
     * already-confirmed settlement just returns it, so a retried request is harmless.
     */
    @Transactional
    public SettlementView confirm(Long settlementId, Long requesterId) {
        // Locked for the rest of this transaction: two simultaneous confirm calls serialize here, so the
        // balance can never be double-counted.
        Settlement settlement = settlements.findByIdForUpdate(settlementId)
                .orElseThrow(() -> new NotFoundException("Settlement not found"));
        if (!settlement.getToUser().equals(requesterId)) {
            throw new ForbiddenException("Only the recipient can confirm a settlement");
        }
        if (settlement.getStatus() == Settlement.Status.PENDING) {
            settlement.setStatus(Settlement.Status.CONFIRMED);
            settlement.setSettledAt(java.time.Instant.now());
        }
        return toView(settlement);
    }

    @Transactional(readOnly = true)
    public List<SettlementView> list(Long groupId, Long requesterId) {
        access.requireMember(groupId, requesterId);
        return settlements.findByGroupIdOrderByCreatedAtDesc(groupId).stream().map(this::toView).toList();
    }

    @Transactional(readOnly = true)
    public List<BalanceView> balances(Long groupId, Long requesterId) {
        access.requireMember(groupId, requesterId);
        Map<Long, Long> balances = balanceService.netBalances(groupId);
        return balances.entrySet().stream()
                .map(e -> new BalanceView(e.getKey(), nameOf(e.getKey()), e.getValue()))
                .toList();
    }

    @Transactional(readOnly = true)
    public SimplifyResult simplify(Long groupId, Long requesterId) {
        access.requireMember(groupId, requesterId);
        Map<Long, Long> balances = balanceService.netBalances(groupId);
        List<SimplifiedPaymentView> views = DebtSimplifier.simplify(balances).stream()
                .map(p -> new SimplifiedPaymentView(p.fromUserId(), nameOf(p.fromUserId()),
                        p.toUserId(), nameOf(p.toUserId()), p.amountPaise()))
                .toList();
        return new SimplifyResult(views);
    }

    @Transactional(readOnly = true)
    public UpiLinkView upiLink(Long settlementId, Long requesterId) {
        Settlement settlement = settlements.findById(settlementId)
                .orElseThrow(() -> new NotFoundException("Settlement not found"));
        if (!settlement.getFromUser().equals(requesterId)) {
            throw new ForbiddenException("Only the payer can get the UPI link for this settlement");
        }
        User payee = users.findById(settlement.getToUser())
                .orElseThrow(() -> new NotFoundException("Recipient not found"));
        if (payee.getUpiId() == null || payee.getUpiId().isBlank()) {
            throw new BadRequestException("The recipient has not added a UPI id to their profile yet");
        }

        String rupees = BigDecimal.valueOf(settlement.getAmount(), 2).setScale(2, RoundingMode.UNNECESSARY).toPlainString();
        String url = "upi://pay?pa=" + encode(payee.getUpiId())
                + "&pn=" + encode(payee.getName())
                + "&am=" + rupees
                + "&cu=INR"
                + "&tn=" + encode("Settlement #" + settlement.getId());
        return new UpiLinkView(url);
    }

    private String nameOf(Long userId) {
        return users.findById(userId).map(User::getName).orElse("Unknown");
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private SettlementView toView(Settlement s) {
        return new SettlementView(s.getId(), s.getGroupId(), s.getFromUser(), s.getToUser(), s.getAmount(),
                s.getStatus(), s.getCreatedAt(), s.getSettledAt());
    }
}
