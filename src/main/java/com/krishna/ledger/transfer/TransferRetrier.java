package com.krishna.ledger.transfer;

import java.util.concurrent.ThreadLocalRandom;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;

@Service
public class TransferRetrier {

    private static final int MAX_ATTEMPTS = 3;

    private final TransferService transferService;

    public TransferRetrier(TransferService transferService) {
        this.transferService = transferService;
    }

    public TransferResponse transfer(Long fromId, Long toId, long amount) {
        int attempt = 1;
        while (true) {
            try {
                return transferService.transferOptimistic(fromId, toId, amount);
            } catch (OptimisticLockingFailureException clash) {
                if (attempt == MAX_ATTEMPTS) {
                    throw clash;
                }
                waitBeforeRetry(attempt);
                attempt++;
            }
        }
    }

    private void waitBeforeRetry(int attempt) {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextLong(10L * attempt, 30L * attempt));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting to retry a transfer", e);
        }
    }
}
