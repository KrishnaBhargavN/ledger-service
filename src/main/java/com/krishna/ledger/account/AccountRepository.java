package com.krishna.ledger.account;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository extends JpaRepository<Account, Long> {

    Optional<Account> findByKindAndCurrency(AccountKind kind, String currency);
}
