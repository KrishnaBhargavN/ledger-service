package com.krishna.ledger.transfer;

import java.net.URI;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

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

    @PostMapping("/transfers")
    public ResponseEntity<TransferResponse> transfer(@Valid @RequestBody TransferRequest request) {
        TransferResponse transfer = transferService.transfer(request.fromAccountId(), request.toAccountId(),
                request.amount());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(transfer.id())
                .toUri();
        return ResponseEntity.created(location).body(transfer);
    }

    @GetMapping("/transfers/{id}")
    public TransferResponse get(@PathVariable Long id) {
        return transferService.get(id);
    }
}
