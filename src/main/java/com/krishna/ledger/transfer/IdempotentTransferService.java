package com.krishna.ledger.transfer;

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
        boolean firstTime = idempotencyKeys.claim(key) == 1;
        IdempotencyKey saved = idempotencyKeys.findById(key).orElseThrow();
        if (!firstTime) {
            return replay(saved, request);
        }
        TransferResponse response = transferService.transfer(request.fromAccountId(), request.toAccountId(),
                request.amount());
        saved.completeWith(response.id());
        return response;
    }

    private TransferResponse replay(IdempotencyKey saved, TransferRequest request) {
        TransferResponse original = transferService.get(saved.getTransferId());
        boolean sameRequest = original.fromAccountId().equals(request.fromAccountId())
                && original.toAccountId().equals(request.toAccountId())
                && original.amount() == request.amount();
        if (!sameRequest) {
            throw new BusinessRuleException("This Idempotency-Key was already used for a different transfer.");
        }
        return original;
    }
}
