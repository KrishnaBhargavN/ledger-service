package com.krishna.ledger.transfer;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;

import com.krishna.ledger.TestcontainersConfiguration;
import com.krishna.ledger.account.Account;
import com.krishna.ledger.account.AccountKind;
import com.krishna.ledger.account.AccountRepository;
import com.krishna.ledger.common.BusinessRuleException;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
public class TransferConcurrencyTest {

    @Autowired
    TransferService transferService;

    @Autowired
    TransferRetrier transferRetrier;

    @Autowired
    AccountRepository accounts;

    @Test
    void simultaneousTransfersNeverLoseMoney() throws Exception {
        Long krishna = accounts.save(new Account("Krishna", "INR")).getId();
        Long naveen = accounts.save(new Account("Naveen", "INR")).getId();
        transferService.deposit(krishna, 100_000);

        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(100)) {
            for (int i = 0; i < 100; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return tryTransfer(krishna, naveen, 2_000);
                }));
            }
            start.countDown();
        }

        int succeeded = 0;
        for (Future<Boolean> result : results) {
            if (result.get()) {
                succeeded++;
            }
        }

        assertThat(succeeded).as("successful transfers").isEqualTo(50);
        assertThat(balanceOf(krishna)).as("Krishna's balance").isZero();
        assertThat(balanceOf(naveen)).as("Naveen's balance").isEqualTo(100_000);
    }

    @Test
    void transfersInBothDirectionsAllSucceed() throws Exception {
        Long krishna = accounts.save(new Account("Krishna", "INR")).getId();
        Long naveen = accounts.save(new Account("Naveen", "INR")).getId();
        transferService.deposit(krishna, 100_000);
        transferService.deposit(naveen, 100_000);

        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(100)) {
            for (int i = 0; i < 50; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return tryTransfer(krishna, naveen, 1_000);
                }));
                results.add(pool.submit(() -> {
                    start.await();
                    return tryTransfer(naveen, krishna, 1_000);
                }));
            }
            start.countDown();
        }

        for (Future<Boolean> result : results) {
            assertThat(result.get()).isTrue();
        }
        assertThat(balanceOf(krishna)).isEqualTo(100_000);
        assertThat(balanceOf(naveen)).isEqualTo(100_000);
    }

    @Test
    void simultaneousDepositsKeepTheFundingBalanceCorrect() throws Exception {
        List<Long> customers = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            customers.add(accounts.save(new Account("Customer " + i, "INR")).getId());
        }
        Long funding = accounts.findByKindAndCurrency(AccountKind.FUNDING, "INR").orElseThrow().getId();
        long fundingBefore = balanceOf(funding);

        CountDownLatch start = new CountDownLatch(1);
        List<Future<TransferResponse>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(100)) {
            for (Long customer : customers) {
                results.add(pool.submit(() -> {
                    start.await();
                    return transferService.deposit(customer, 1_000);
                }));
            }
            start.countDown();
        }

        for (Future<TransferResponse> result : results) {
            result.get();
        }
        for (Long customer : customers) {
            assertThat(balanceOf(customer)).isEqualTo(1_000);
        }
        assertThat(balanceOf(funding)).isEqualTo(fundingBefore - 100_000);
    }

    @Test
    void simultaneousOptimisticTransfersNeverLoseMoney() throws Exception {
        Long krishna = accounts.save(new Account("Krishna", "INR")).getId();
        Long naveen = accounts.save(new Account("Naveen", "INR")).getId();
        transferService.deposit(krishna, 100_000);

        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(100)) {
            for (int i = 0; i < 100; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return tryOptimisticTransfer(krishna, naveen, 2_000);
                }));
            }
            start.countDown();
        }

        int succeeded = 0;
        for (Future<Boolean> result : results) {
            if (result.get()) {
                succeeded++;
            }
        }

        assertThat(succeeded).as("successful transfers").isBetween(1, 50);
        assertThat(balanceOf(krishna)).as("Krishna's balance").isEqualTo(100_000 - succeeded * 2_000L);
        assertThat(balanceOf(naveen)).as("Naveen's balance").isEqualTo(succeeded * 2_000L);
    }

    private boolean tryTransfer(Long from, Long to, long amount) {
        try {
            transferService.transfer(from, to, amount);
            return true;
        } catch (BusinessRuleException refused) {
            return false;
        }
    }

    private boolean tryOptimisticTransfer(Long from, Long to, long amount) {
        try {
            transferRetrier.transfer(from, to, amount);
            return true;
        } catch (BusinessRuleException | OptimisticLockingFailureException refused) {
            return false;
        }
    }

    private long balanceOf(Long id) {
        return accounts.findById(id).orElseThrow().getBalance();
    }
}
