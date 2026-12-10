package com.splitter.settlement;

public record SimplifiedPayment(Long fromUserId, Long toUserId, long amountPaise) {
}
