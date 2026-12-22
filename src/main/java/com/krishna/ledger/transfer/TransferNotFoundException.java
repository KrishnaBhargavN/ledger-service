package com.krishna.ledger.transfer;

public class TransferNotFoundException extends RuntimeException {
    public TransferNotFoundException(Long id) {
        super("Transfer " + id + " not found.");
    }
}
