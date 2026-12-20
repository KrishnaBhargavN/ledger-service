package com.krishna.ledger.transfer;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
public class TransferController {
    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @PostMapping("/accounts/{accountId}/deposits")
    public ResponseEntity<TransferResponse> deposit(@PathVariable Long accountId,
            @Valid @RequestBody DepositRequest request) {
        TransferResponse transfer = transferService.deposit(accountId, request.amount());
        return ResponseEntity.status(HttpStatus.CREATED).body(transfer);
    }
}
