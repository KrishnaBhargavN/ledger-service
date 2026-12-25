package com.krishna.ledger.transfer;

import java.util.function.Predicate;
import java.util.function.Supplier;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.krishna.ledger.common.BusinessRuleException;

@Service
public class IdempotentTransferService {

    private final IdempotencyKeyRepository idempotencyKeys;
    private final TransferService transferService;

    public IdempotentTransferService(IdempotencyKeyRepository idempotencyKeys, TransferService transferService) {
        this.idempotencyKeys = idempotencyKeys;
        this.transferService = transferService;
    }

    @Transactional
    public TransferResponse transfer(String key, TransferRequest request) {
        return runOnce(key,
                () -> transferService.transfer(request.fromAccountId(), request.toAccountId(), request.amount()),
                original -> original.kind() == TransferKind.TRANSFER
                        && original.fromAccountId().equals(request.fromAccountId())
                        && original.toAccountId().equals(request.toAccountId())
                        && original.amount() == request.amount());
    }

    @Transactional
    public TransferResponse deposit(String key, Long accountId, DepositRequest request) {
        return runOnce(key,
                () -> transferService.deposit(accountId, request.amount()),
                original -> original.kind() == TransferKind.DEPOSIT
                        && original.toAccountId().equals(accountId)
                        && original.amount() == request.amount());
    }

    private TransferResponse runOnce(String key, Supplier<TransferResponse> moveMoney,
            Predicate<TransferResponse> isSameRequest) {
        boolean firstTime = idempotencyKeys.claim(key) == 1;
        IdempotencyKey saved = idempotencyKeys.findById(key).orElseThrow();
        if (firstTime) {
            TransferResponse response = moveMoney.get();
            saved.completeWith(response.id());
            return response;
        }
        TransferResponse original = transferService.get(saved.getTransferId());
        if (!isSameRequest.test(original)) {
            throw new BusinessRuleException("This Idempotency-Key was already used for a different request.");
        }
        return original;
    }
}
