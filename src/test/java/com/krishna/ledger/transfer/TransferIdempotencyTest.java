package com.krishna.ledger.transfer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.krishna.ledger.TestcontainersConfiguration;
import com.krishna.ledger.account.Account;
import com.krishna.ledger.account.AccountRepository;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
class TransferIdempotencyTest {

    record Reply(int status, String body) {
    }

    @Autowired
    RestTestClient client;

    @Autowired
    TransferService transferService;

    @Autowired
    AccountRepository accounts;

    Long krishna;
    Long naveen;
    String key;

    @BeforeEach
    void setUp() {
        krishna = accounts.save(new Account("Krishna", "INR")).getId();
        naveen = accounts.save(new Account("Naveen", "INR")).getId();
        key = UUID.randomUUID().toString();
        transferService.deposit(krishna, 10_000);
    }

    @Test
    void repeatedRequestReturnsTheSameReplyAndMovesMoneyOnce() {
        Reply first = send(key, 1_000);
        Reply second = send(key, 1_000);

        assertThat(first.status()).isEqualTo(201);
        assertThat(second).isEqualTo(first);
        assertThat(balanceOf(krishna)).isEqualTo(9_000);
        assertThat(balanceOf(naveen)).isEqualTo(1_000);
    }

    @Test
    void sameKeyWithDifferentAmountIsRejected() {
        send(key, 1_000);

        assertThat(send(key, 2_000).status()).isEqualTo(422);
        assertThat(balanceOf(krishna)).isEqualTo(9_000);
    }

    @Test
    void failedTransferCanBeRetriedWithTheSameKey() {
        assertThat(send(key, 15_000).status()).isEqualTo(422);

        transferService.deposit(krishna, 10_000);

        assertThat(send(key, 15_000).status()).isEqualTo(201);
        assertThat(balanceOf(krishna)).isEqualTo(5_000);
    }

    @Test
    void missingKeyIsRejected() {
        client.post().uri("/transfers")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TransferRequest(krishna, naveen, 1_000L))
                .exchange()
                .expectStatus().isBadRequest();

        assertThat(balanceOf(krishna)).isEqualTo(10_000);
    }

    @Test
    void simultaneousCopiesMoveMoneyOnce() throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Reply>> results = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(50)) {
            for (int i = 0; i < 50; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return send(key, 100);
                }));
            }
            start.countDown();
        }

        Set<Reply> replies = new HashSet<>();
        for (Future<Reply> result : results) {
            replies.add(result.get());
        }

        assertThat(replies).hasSize(1);
        assertThat(replies.iterator().next().status()).isEqualTo(201);
        assertThat(balanceOf(krishna)).isEqualTo(9_900);
        assertThat(balanceOf(naveen)).isEqualTo(100);
    }

    private Reply send(String idempotencyKey, long amount) {
        var result = client.post().uri("/transfers")
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TransferRequest(krishna, naveen, amount))
                .exchange()
                .expectBody(String.class)
                .returnResult();
        return new Reply(result.getStatus().value(), result.getResponseBody());
    }

    private long balanceOf(Long id) {
        return accounts.findById(id).orElseThrow().getBalance();
    }
}
