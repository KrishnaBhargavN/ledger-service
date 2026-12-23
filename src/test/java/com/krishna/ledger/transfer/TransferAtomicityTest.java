package com.krishna.ledger.transfer;

import org.springframework.jdbc.core.JdbcTemplate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

import com.krishna.ledger.TestcontainersConfiguration;
import com.krishna.ledger.account.Account;
import com.krishna.ledger.account.AccountRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
public class TransferAtomicityTest {
    @Autowired
    TransferService transferService;
    @Autowired
    AccountRepository accounts;
    @Autowired
    TransferRepository transfers;
    @Autowired
    JdbcTemplate jdbc;

    @Test
    void failedTransactionNothingChanges() {
        Long krishnaId = accounts.save(new Account("Krishna", "INR")).getId();
        Long naveenId = accounts.save(new Account("Naveen", "INR")).getId();

        transferService.deposit(krishnaId, 50_000);

        jdbc.execute("ALTER TABLE accounts ADD CONSTRAINT block_naveen CHECK (id <> " + naveenId + " OR balance = 0)");

        long transfersBefore = transfers.count();

        assertThatThrownBy(() -> transferService.transfer(krishnaId, naveenId, 20_000))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(accounts.findById(krishnaId).orElseThrow().getBalance()).isEqualTo(50_000);
        assertThat(accounts.findById(naveenId).orElseThrow().getBalance()).isZero();

        assertThat(transfers.count()).isEqualTo(transfersBefore);
    }
}
