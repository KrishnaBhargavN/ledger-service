package com.krishna.ledger.transfer;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.NativeQuery;

public interface IdempotencyKeyRepository extends JpaRepository<IdempotencyKey, String> {

    @Modifying
    @NativeQuery("INSERT INTO idempotency_keys (idempotency_key) VALUES (:key) ON CONFLICT DO NOTHING")
    int claim(String key);
}