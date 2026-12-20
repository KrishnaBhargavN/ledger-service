package com.krishna.ledger.transfer;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.krishna.ledger.TestcontainersConfiguration;
import com.krishna.ledger.account.Account;
import com.krishna.ledger.account.AccountKind;
import com.krishna.ledger.account.AccountRepository;
import com.krishna.ledger.transfer.TransferRepository;

@DataJpaTest
@Import(TestcontainersConfiguration.class)
public class TransferMappingTest {
    @Autowired
    TestEntityManager em;
    @Autowired
    TransferRepository transfers;
    @Autowired
    AccountRepository accounts;

    @Test
    void savesTransferWithBalancedEntries() {
        Account krishna = accounts.save(new Account("Krishna", "INR"));
        Account naveen = accounts.save(new Account("Naveen", "INR"));

        Transfer transfer = transfers.save(new Transfer(TransferKind.TRANSFER, krishna, naveen, 100000L));
        em.flush();
        em.clear();

        Transfer loaded = transfers.findById(transfer.getId()).orElseThrow();
        assertThat(loaded.getKind()).isEqualTo(TransferKind.TRANSFER);
        assertThat(loaded.getAmount()).isEqualTo(100_000L);
        assertThat(loaded.getCurrency()).isEqualTo("INR");
        assertThat(loaded.getFromAccount().getId()).isEqualTo(krishna.getId());
        assertThat(loaded.getToAccount().getId()).isEqualTo(naveen.getId());
        assertThat(loaded.getEntries())
                .extracting(LedgerEntry::getAmount)
                .containsExactlyInAnyOrder(-100_000L, 100_000L);
        long sum = loaded.getEntries().stream().mapToLong(LedgerEntry::getAmount).sum();
        assertThat(sum).isZero();
    }

    @Test
    void findsTheSeededFundingAccount() {
        Account funding = accounts.findByKindAndCurrency(AccountKind.FUNDING, "INR").orElseThrow();

        assertThat(funding.getKind()).isEqualTo(AccountKind.FUNDING);
        assertThat(funding.getCurrency()).isEqualTo("INR");
    }
}
