package com.krishna.ledger.transfer;

import java.time.Instant;

public record TransferResponse(Long id, TransferKind kind, Long fromAccountId, Long toAccountId, long amount,
        String currency, Instant createdAt) {
    static TransferResponse from(Transfer t) {
        return new TransferResponse(t.getId(), t.getKind(), t.getFromAccount().getId(), t.getToAccount().getId(),
                t.getAmount(),
                t.getCurrency(), t.getCreatedAt());
    }
}
