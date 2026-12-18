package com.employmentplatform.application;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import com.employmentplatform.integration.support.ApiSession;
import com.employmentplatform.integration.support.PlatformWebITSupport;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApplicationIntakeIT extends PlatformWebITSupport {

    @Test
    void givenTwoPendingApplications_whenSameEmailIsConfirmedConcurrently_thenBothLinkToOneCandidate() throws Exception {
        var admin = admin();
        var firstSession = session();
        var secondSession = session();
        String address = email("applicant");
        String position = catalogId(admin, "JOB_POSITION", "kuvar", "Kuvar");
        String listing = listing(admin, employer(admin), position, "Application opening", Map.of());
        admin.post(LISTINGS + "/" + listing + "/publish", Map.of(), 204);

        firstSession.upload(Map.of("name", "No CSRF", "email", address), 403);
        firstSession.csrf();
        secondSession.csrf();
        firstSession.upload(Map.of("name", "Wrong format", "email", address), "plain text", 415);
        String first = application(firstSession, address, Map.of());
        String firstToken = mailToken(address, "confirm-application");
        String second = application(secondSession, address, Map.of("listingId", listing));
        String secondToken = mailToken(address, "confirm-application");
        assertThat(secondToken).isNotEqualTo(firstToken);
        assertThat(admin.get(APPLICATIONS + "/" + first).required("application").required("status").asString())
                .isEqualTo("PENDING_CONFIRMATION");
        assertThat(admin.get(APPLICATIONS + "?listingId=" + listing).required("content").isEmpty()).isTrue();

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var left = executor.submit(() -> confirmTogether(firstSession, firstToken, ready, go));
            var right = executor.submit(() -> confirmTogether(secondSession, secondToken, ready, go));
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            go.countDown();
            assertThat(left.get(10, TimeUnit.SECONDS)).isEqualTo(first);
            assertThat(right.get(10, TimeUnit.SECONDS)).isEqualTo(second);
        }
        assertThat(id(firstSession.post("/api/applications/confirm", Map.of("token", firstToken), 200))).isEqualTo(first);
        var firstApplication = admin.get(APPLICATIONS + "/" + first).required("application");
        var secondApplication = admin.get(APPLICATIONS + "/" + second).required("application");
        assertThat(firstApplication.required("candidateId").asString()).isEqualTo(secondApplication.required("candidateId").asString());
        assertThat(secondApplication.required("submittedPosition").asString()).isEqualTo("Kuvar");
        assertThat(jdbc.sql("SELECT count(*) FROM applicant_account WHERE email = ?").param(address).query(Integer.class).single()).isEqualTo(1);
        assertThat(jdbc.sql("SELECT count(*) FROM application_email WHERE application_id = ?")
                .param(UUID.fromString(first)).query(Integer.class).single()).isEqualTo(2);
        firstSession.get(APPLICATIONS + "/" + first + "/cv", Map.of(), 401);
        var download = admin.download(APPLICATIONS + "/" + first + "/cv", Map.of(), 200);
        assertThat(download.body()).isEqualTo(ApiSession.CV);
        assertThat(download.headers().firstValue("Content-Disposition")).hasValueSatisfying(value -> assertThat(value).startsWith("attachment"));

        String lateAddress = email("late");
        application(secondSession, lateAddress, Map.of("listingId", listing));
        admin.put(LISTINGS + "/" + listing + "/filled", Map.of("filled", true), 204);
        secondSession.post("/api/applications/confirm", Map.of("token", mailToken(lateAddress, "confirm-application")), 409);
    }

    private static String confirmTogether(ApiSession session, String token, CountDownLatch ready, CountDownLatch go)
            throws InterruptedException {
        ready.countDown();
        if (!go.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("Concurrent confirmation did not start");
        }
        return id(session.post("/api/applications/confirm", Map.of("token", token), 200));
    }
}
