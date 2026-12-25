package com.krishna.ledger.transfer;

import java.time.Duration;
import java.time.Instant;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class IdempotencyKeyCleanup {

    private static final Logger log = LoggerFactory.getLogger(IdempotencyKeyCleanup.class);
    private static final Duration MAX_AGE = Duration.ofHours(24);

    private final IdempotencyKeyRepository idempotencyKeyRepository;

    public IdempotencyKeyCleanup(IdempotencyKeyRepository idempotencyKeyRepository) {
        this.idempotencyKeyRepository = idempotencyKeyRepository;
    }

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void deleteOldKeys() {
        int deleted = idempotencyKeyRepository.deleteCreatedBefore(Instant.now().minus(MAX_AGE));
        log.info("Deleted {} old idempotency keys", deleted);
    }
}
