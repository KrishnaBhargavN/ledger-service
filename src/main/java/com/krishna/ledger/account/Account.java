package com.krishna.ledger.account;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "accounts")
public class Account {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String ownerName;
    private String currency;
    private long balance;

    @Enumerated(EnumType.STRING)
    private AccountKind kind;

    @Column(updatable = false)
    private Instant createdAt;

    protected Account() {
    }

    public Account(String ownerName, String currency) {
        this.balance = 0;
        this.createdAt = Instant.now();
        this.ownerName = ownerName;
        this.currency = currency;
        this.kind = AccountKind.CUSTOMER;
    }

    public Long getId() {
        return id;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public String getCurrency() {
        return currency;
    }

    public long getBalance() {
        return balance;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public AccountKind getKind() {
        return kind;
    }
}
