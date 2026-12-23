package com.krishna.ledger.transfer;

import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.krishna.ledger.account.AccountNotFoundException;
import com.krishna.ledger.account.AccountRepository;

@Service
public class LedgerEntryService {
    private final LedgerEntryRepository ledgerEntryRepository;
    private final AccountRepository accountRepository;

    public LedgerEntryService(LedgerEntryRepository ledgerEntryRepository, AccountRepository accountRepository) {
        this.ledgerEntryRepository = ledgerEntryRepository;
        this.accountRepository = accountRepository;
    }

    @Transactional(readOnly = true)
    public EntryPage getEntries(Long accountId, Long beforeId, int limit) {
        if (!accountRepository.existsById(accountId)) {
            throw new AccountNotFoundException(accountId);
        }
        List<LedgerEntry> found = ledgerEntryRepository.findByAccountIdAndIdLessThanOrderByIdDesc(accountId, beforeId,
                Limit.of(limit + 1));
        List<EntryResponse> entries = found.stream().limit(limit).map(EntryResponse::from).toList();
        Long nextBefore = found.size() > limit ? entries.getLast().id() : null;
        return new EntryPage(entries, nextBefore);
    }
}
