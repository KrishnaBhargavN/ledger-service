package com.krishna.ledger.transfer;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import com.krishna.ledger.TestcontainersConfiguration;
import com.krishna.ledger.account.AccountResponse;
import com.krishna.ledger.account.CreateAccountRequest;

import static org.assertj.core.api.Assertions.assertThat;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
public class TransferApiIntegrationTest {

    @Autowired
    RestTestClient client;

    @Test
    void transferMovesMoney() {
        Long krishna = createAccount("Krishna");
        Long naveen = createAccount("Naveen");
        deposit(krishna, 50_000);

        client.post().uri("/transfers")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TransferRequest(krishna, naveen, 20_000L))
                .exchange()
                .expectStatus().isCreated()
                .expectHeader().exists("Location");

        assertThat(balanceOf(krishna)).isEqualTo(30_000);
        assertThat(balanceOf(naveen)).isEqualTo(20_000);
    }

    @Test
    void rejectsTransferWithoutEnoughMoney() {
        Long krishna = createAccount("Krishna");
        Long naveen = createAccount("Naveen");
        deposit(krishna, 1_000);

        client.post().uri("/transfers")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new TransferRequest(krishna, naveen, 5_000L))
                .exchange()
                .expectStatus().isEqualTo(422)
                .expectBody()
                .jsonPath("$.detail").isEqualTo("Insufficient funds in account " + krishna + ".");

        assertThat(balanceOf(krishna)).isEqualTo(1_000);
        assertThat(balanceOf(naveen)).isZero();
    }

    @Test
    void pagesThroughEntriesNewestFirst() {
        Long krishna = createAccount("Krishna");
        deposit(krishna, 100);
        deposit(krishna, 200);
        deposit(krishna, 300);

        EntryPage first = client.get().uri("/accounts/{id}/entries?limit=2", krishna)
                .exchange()
                .expectStatus().isOk()
                .expectBody(EntryPage.class)
                .returnResult().getResponseBody();

        assertThat(first.entries()).extracting(EntryResponse::amount).containsExactly(300L, 200L);
        assertThat(first.nextBefore()).isEqualTo(first.entries().getLast().id());

        EntryPage second = client.get()
                .uri("/accounts/{id}/entries?limit=2&before={before}", krishna, first.nextBefore())
                .exchange()
                .expectStatus().isOk()
                .expectBody(EntryPage.class)
                .returnResult().getResponseBody();

        assertThat(second.entries()).extracting(EntryResponse::amount).containsExactly(100L);
        assertThat(second.nextBefore()).isNull();
    }

    private Long createAccount(String name) {
        return client.post().uri("/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CreateAccountRequest(name, "INR"))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(AccountResponse.class)
                .returnResult().getResponseBody().id();
    }

    private void deposit(Long accountId, long amount) {
        client.post().uri("/accounts/{id}/deposits", accountId)
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new DepositRequest(amount))
                .exchange()
                .expectStatus().isCreated();
    }

    private long balanceOf(Long accountId) {
        return client.get().uri("/accounts/{id}", accountId)
                .exchange()
                .expectStatus().isOk()
                .expectBody(AccountResponse.class)
                .returnResult().getResponseBody().balance();
    }
}
