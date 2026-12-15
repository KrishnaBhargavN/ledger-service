package com.krishna.ledger.account;

import java.time.Instant;

public record AccountResponse(Long id, String ownerName, String currency, long balance, Instant createdAt) {
    static AccountResponse from(Account a) {
        return new AccountResponse(a.getId(), a.getOwnerName(), a.getCurrency(), a.getBalance(), a.getCreatedAt());
    }
}
