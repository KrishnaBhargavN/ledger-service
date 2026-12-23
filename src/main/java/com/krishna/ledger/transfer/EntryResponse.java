package com.krishna.ledger.transfer;

import java.time.Instant;

public record EntryResponse(Long id, Long transferId, long amount, Instant createdAt) {

    public static EntryResponse from(LedgerEntry entry) {
        return new EntryResponse(entry.getId(), entry.getTransfer().getId(), entry.getAmount(), entry.getCreatedAt());
    }
}
