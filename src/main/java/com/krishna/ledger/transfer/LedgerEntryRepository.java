package com.krishna.ledger.transfer;

import java.util.List;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, Long> {
    List<LedgerEntry> findByAccountIdAndIdLessThanOrderByIdDesc(Long accountId, Long beforeId, Limit limit);

}
