package com.krishna.ledger.transfer;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "idempotency_keys")
public class IdempotencyKey {

    @Id
    private String idempotencyKey;

    private Long transferId;

    @Column(updatable = false)
    private Instant createdAt;

    protected IdempotencyKey() {
    }

    public void completeWith(Long transferId) {
        this.transferId = transferId;
    }

    public Long getTransferId() {
        return transferId;
    }
}