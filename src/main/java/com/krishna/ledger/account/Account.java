package com.krishna.ledger.account;

import java.time.Instant;

import com.krishna.ledger.common.BusinessRuleException;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "accounts")
public class Account {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String ownerName;
    private String currency;
    private long balance;

    @Version
    private long version;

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

    public void credit(long amount) {
        requirePositive(amount);
        this.balance += amount;
    }

    public void debit(long amount) {
        requirePositive(amount);
        if (this.kind == AccountKind.CUSTOMER) {
            if (amount > balance) {
                throw new BusinessRuleException("Insufficient funds in account " + id + ".");
            }
        }
        this.balance -= amount;
    }

    private static void requirePositive(long amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("amount must be positive, got " + amount);
        }
    }
}
