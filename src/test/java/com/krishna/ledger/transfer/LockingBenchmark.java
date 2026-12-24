package com.krishna.ledger.transfer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.dao.OptimisticLockingFailureException;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.krishna.ledger.account.Account;
import com.krishna.ledger.account.AccountRepository;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class LockingBenchmark {

    private static final int THREADS = 20;
    private static final long ROUND_NANOS = 2_000_000_000L;
    private static final int ROUNDS = 5;
    private static final long OPENING_BALANCE = 10_000_000;

    @TestConfiguration
    static class DurablePostgres {

        @Bean
        @ServiceConnection
        PostgreSQLContainer postgres() {
            return new PostgreSQLContainer("postgres:17").withCommand("postgres", "-c", "fsync=on");
        }
    }

    interface TransferMethod {
        void transfer(Long fromId, Long toId, long amount);
    }

    record Result(double perSecond, double p99Millis, double gaveUpPercent) {
    }

    @Autowired
    TransferService transferService;

    @Autowired
    TransferRetrier transferRetrier;

    @Autowired
    AccountRepository accounts;

    @Test
    void compareLockingStrategies() throws Exception {
        List<Long> twoAccounts = createAccounts(2);
        List<Long> manyAccounts = createAccounts(1_000);

        run(transferService::transfer, manyAccounts);
        run(transferRetrier::transfer, manyAccounts);

        List<Result> rowLockBusy = new ArrayList<>();
        List<Result> versionBusy = new ArrayList<>();
        List<Result> rowLockSpread = new ArrayList<>();
        List<Result> versionSpread = new ArrayList<>();
        for (int round = 0; round < ROUNDS; round++) {
            rowLockBusy.add(run(transferService::transfer, twoAccounts));
            versionBusy.add(run(transferRetrier::transfer, twoAccounts));
            rowLockSpread.add(run(transferService::transfer, manyAccounts));
            versionSpread.add(run(transferRetrier::transfer, manyAccounts));
        }

        report("2 accounts, row lock", rowLockBusy);
        report("2 accounts, version + retry", versionBusy);
        report("1000 accounts, row lock", rowLockSpread);
        report("1000 accounts, version + retry", versionSpread);

        assertThat(totalOf(twoAccounts)).isEqualTo(2 * OPENING_BALANCE);
        assertThat(totalOf(manyAccounts)).isEqualTo(1_000 * OPENING_BALANCE);
    }

    private Result run(TransferMethod method, List<Long> ids) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Long> latencies = Collections.synchronizedList(new ArrayList<>());
        List<Future<Integer>> workers = new ArrayList<>();
        long startedAt;
        try (ExecutorService pool = Executors.newFixedThreadPool(THREADS)) {
            Callable<Integer> worker = () -> {
                start.await();
                int succeeded = 0;
                long deadline = System.nanoTime() + ROUND_NANOS;
                while (System.nanoTime() < deadline) {
                    int from = ThreadLocalRandom.current().nextInt(ids.size());
                    int to = (from + ThreadLocalRandom.current().nextInt(1, ids.size())) % ids.size();
                    long before = System.nanoTime();
                    try {
                        method.transfer(ids.get(from), ids.get(to), 1);
                        succeeded++;
                    } catch (OptimisticLockingFailureException gaveUp) {
                        continue;
                    } finally {
                        latencies.add(System.nanoTime() - before);
                    }
                }
                return succeeded;
            };
            for (int i = 0; i < THREADS; i++) {
                workers.add(pool.submit(worker));
            }
            startedAt = System.nanoTime();
            start.countDown();
        }
        double seconds = (System.nanoTime() - startedAt) / 1e9;

        int succeeded = 0;
        for (Future<Integer> worker : workers) {
            succeeded += worker.get();
        }
        List<Long> sorted = latencies.stream().sorted().toList();
        int attempted = sorted.size();
        return new Result(succeeded / seconds, sorted.get(attempted * 99 / 100) / 1e6,
                100.0 * (attempted - succeeded) / attempted);
    }

    private void report(String name, List<Result> results) {
        System.out.printf("%-32s %6.0f transfers/s   p99 %6.1f ms   gave up %5.1f%%%n", name,
                median(results.stream().map(Result::perSecond).toList()),
                median(results.stream().map(Result::p99Millis).toList()),
                median(results.stream().map(Result::gaveUpPercent).toList()));
    }

    private double median(List<Double> values) {
        return values.stream().sorted().toList().get(values.size() / 2);
    }

    private List<Long> createAccounts(int count) {
        List<Account> created = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Account account = new Account("Customer " + i, "INR");
            account.credit(OPENING_BALANCE);
            created.add(account);
        }
        return accounts.saveAll(created).stream().map(Account::getId).toList();
    }

    private long totalOf(List<Long> ids) {
        return accounts.findAllById(ids).stream().mapToLong(Account::getBalance).sum();
    }
}
