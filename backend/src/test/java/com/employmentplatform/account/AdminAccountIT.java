package com.employmentplatform.account;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.employmentplatform.account.service.AccountService;
import com.employmentplatform.integration.support.PlatformWebITSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;

@TestPropertySource(properties = "test.database.scenario=last-enabled-admin")
class AdminAccountIT extends PlatformWebITSupport {

    @Autowired
    private AccountService accounts;

    @Test
    void givenTwoSignedInAdmins_whenDisablesRace_thenOneSurvivesAndTheOtherSessionIsRevoked() throws Exception {
        String firstEmail = email("first");
        String secondEmail = email("second");
        UUID first = insertAdmin(firstEmail);
        UUID second = insertAdmin(secondEmail);
        var firstSession = session();
        var secondSession = session();
        firstSession.login(firstEmail, PASSWORD);
        secondSession.login(secondEmail, PASSWORD);
        firstSession.get("/api/admin/accounts");
        secondSession.get("/api/admin/accounts");

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var firstResult = executor.submit(() -> disable(first, ready, go));
            var secondResult = executor.submit(() -> disable(second, ready, go));
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            go.countDown();
            assertThat(List.of(firstResult.get(10, TimeUnit.SECONDS), secondResult.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(204, 409);
        }

        assertThat(jdbc.sql("SELECT count(*) FROM user_account WHERE enabled").query(Integer.class).single()).isEqualTo(1);
        UUID enabled = jdbc.sql("SELECT id FROM user_account WHERE enabled").query(UUID.class).single();
        if (enabled.equals(first)) {
            firstSession.get("/api/admin/accounts");
            secondSession.get("/api/admin/accounts", java.util.Map.of(), 401);
        } else {
            secondSession.get("/api/admin/accounts");
            firstSession.get("/api/admin/accounts", java.util.Map.of(), 401);
        }
    }

    private int disable(UUID id, CountDownLatch ready, CountDownLatch go) throws InterruptedException {
        ready.countDown();
        if (!go.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("Concurrent disable did not start");
        }
        try {
            accounts.disableAdmin(id);
            return 204;
        } catch (ResponseStatusException error) {
            assertThat(error.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            return error.getStatusCode().value();
        }
    }
}
