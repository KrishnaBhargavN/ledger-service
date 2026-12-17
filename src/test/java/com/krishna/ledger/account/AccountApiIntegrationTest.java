package com.krishna.ledger.account;

import java.net.URI;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.RestTestClient;

import static org.assertj.core.api.Assertions.assertThat;

import com.krishna.ledger.TestcontainersConfiguration;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
public class AccountApiIntegrationTest {

    @Autowired
    RestTestClient client;

    @Test
    void createsAccountAndFetchesItBack() {
        var result = client.post().uri("/accounts")
                .contentType(MediaType.APPLICATION_JSON)
                .body(new CreateAccountRequest("Naveen", "INR"))
                .exchange()
                .expectStatus().isCreated()
                .expectBody(AccountResponse.class)
                .returnResult();

        AccountResponse created = result.getResponseBody();
        URI location = result.getResponseHeaders().getLocation();

        assertThat(created.id()).isNotNull();
        assertThat(location).hasPath("/accounts/" + created.id());

        AccountResponse fetched = client.get().uri(location).exchange().expectStatus().isOk()
                .expectBody(AccountResponse.class).returnResult().getResponseBody();
        assertThat(fetched).usingRecursiveComparison().ignoringFields("createdAt").isEqualTo(created);
    }

    @Test
    void rejectsInvalidAccount() {
        client.post().uri("/accounts").contentType(MediaType.APPLICATION_JSON).body(new CreateAccountRequest(" ", "1"))
                .exchange().expectStatus().isBadRequest().expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody().jsonPath("$.errors.ownerName").exists()
                .jsonPath("$.errors.currency").exists();
    }

    @Test
    void returns404ForUnknownAccount() {
        client.get().uri("/accounts/{id}", Long.MAX_VALUE).exchange().expectStatus().isNotFound().expectBody()
                .jsonPath("$.detail").isEqualTo("Account " + Long.MAX_VALUE + " not found.");
    }
}
