package com.krishna.ledger.transfer;

import java.util.Optional;
import java.util.function.Function;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.krishna.ledger.account.Account;
import com.krishna.ledger.account.AccountKind;
import com.krishna.ledger.account.AccountNotFoundException;
import com.krishna.ledger.account.AccountRepository;
import com.krishna.ledger.common.BusinessRuleException;

@Service
public class TransferService {
    private final TransferRepository transferRepository;
    private final AccountRepository accountRepository;

    public TransferService(TransferRepository transferRepository, AccountRepository accountRepository) {
        this.transferRepository = transferRepository;
        this.accountRepository = accountRepository;
    }

    @Transactional
    public TransferResponse deposit(Long accountId, long amount) {
        Account account = accountRepository.findByIdForUpdate(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
        if (account.getKind() != AccountKind.CUSTOMER) {
            throw new BusinessRuleException("Deposits can only be made into customer accounts.");
        }
        Account funding = accountRepository.findByKindAndCurrencyForUpdate(AccountKind.FUNDING, account.getCurrency())
                .orElseThrow(() -> new BusinessRuleException(
                        "Deposits are not supported for currency " + account.getCurrency() + "."));
        funding.debit(amount);
        account.credit(amount);
        Transfer transfer = transferRepository.save(new Transfer(TransferKind.DEPOSIT, funding, account, amount));
        return TransferResponse.from(transfer);
    }

    @Transactional
    public TransferResponse transfer(Long fromId, Long toId, long amount) {
        return moveMoney(fromId, toId, amount, accountRepository::findByIdForUpdate);
    }

    @Transactional
    public TransferResponse transferOptimistic(Long fromId, Long toId, long amount) {
        return moveMoney(fromId, toId, amount, accountRepository::findById);
    }

    private TransferResponse moveMoney(Long fromId, Long toId, long amount,
            Function<Long, Optional<Account>> loadAccount) {
        if (fromId.equals(toId)) {
            throw new BusinessRuleException("Cannot transfer to the same account.");
        }

        Long firstId = Math.min(fromId, toId);
        Long secondId = Math.max(fromId, toId);

        Account first = loadAccount.apply(firstId)
                .orElseThrow(() -> new AccountNotFoundException(firstId));
        Account second = loadAccount.apply(secondId)
                .orElseThrow(() -> new AccountNotFoundException(secondId));

        Account fromAccount = fromId.equals(firstId) ? first : second;
        Account toAccount = toId.equals(secondId) ? second : first;
        if (fromAccount.getKind() != AccountKind.CUSTOMER || toAccount.getKind() != AccountKind.CUSTOMER) {
            throw new BusinessRuleException("Can only transfer between customer accounts.");
        }
        if (!fromAccount.getCurrency().equals(toAccount.getCurrency())) {
            throw new BusinessRuleException(
                    "Currency mismatch: " + fromAccount.getCurrency() + " to " + toAccount.getCurrency() + ".");
        }
        fromAccount.debit(amount);
        toAccount.credit(amount);
        Transfer transfer = transferRepository
                .save(new Transfer(TransferKind.TRANSFER, fromAccount, toAccount, amount));
        return TransferResponse.from(transfer);
    }

    @Transactional(readOnly = true)
    public TransferResponse get(Long id) {
        return transferRepository.findById(id).map(TransferResponse::from)
                .orElseThrow(() -> new TransferNotFoundException(id));
    }
}
