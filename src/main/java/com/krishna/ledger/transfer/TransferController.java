package com.krishna.ledger.transfer;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
public class TransferController {
    private final TransferService transferService;
    private final IdempotentTransferService idempotentTransferService;

    public TransferController(TransferService transferService, IdempotentTransferService idempotentTransferService) {
        this.transferService = transferService;
        this.idempotentTransferService = idempotentTransferService;
    }

    @PostMapping("/accounts/{accountId}/deposits")
    public ResponseEntity<TransferResponse> deposit(@PathVariable Long accountId,
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 100) String idempotencyKey,
            @Valid @RequestBody DepositRequest request) {
        TransferResponse transfer = idempotentTransferService.deposit(idempotencyKey, accountId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(transfer);
    }

    @PostMapping("/transfers")
    public ResponseEntity<TransferResponse> transfer(
            @RequestHeader("Idempotency-Key") @NotBlank @Size(max = 100) String idempotencyKey,
            @Valid @RequestBody TransferRequest request) {
        TransferResponse transfer = idempotentTransferService.transfer(idempotencyKey, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(transfer.id())
                .toUri();
        return ResponseEntity.created(location).body(transfer);
    }

    @GetMapping("/transfers/{id}")
    public TransferResponse get(@PathVariable Long id) {
        return transferService.get(id);
    }
}
