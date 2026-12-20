package com.krishna.ledger.transfer;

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
        Account account = accountRepository.findById(accountId)
                .orElseThrow(() -> new AccountNotFoundException(accountId));
        if (account.getKind() != AccountKind.CUSTOMER) {
            throw new BusinessRuleException("Deposits can only be made into customer accounts.");
        }
        Account funding = accountRepository.findByKindAndCurrency(AccountKind.FUNDING, account.getCurrency())
                .orElseThrow(() -> new BusinessRuleException(
                        "Deposits are not supported for currency " + account.getCurrency() + "."));
        funding.debit(amount);
        account.credit(amount);
        Transfer transfer = transferRepository.save(new Transfer(TransferKind.DEPOSIT, funding, account, amount));
        return TransferResponse.from(transfer);
    }
}
