package com.employmentplatform.referral;

import java.util.Map;

import com.employmentplatform.integration.support.ApiSession;
import com.employmentplatform.integration.support.PlatformWebITSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import static org.assertj.core.api.Assertions.assertThat;

class ReferralFlowIT extends PlatformWebITSupport {

    private static final String REFERRALS = "/api/admin/referrals";

    @Autowired
    private JavaMailSenderImpl sender;

    @Test
    void givenReferral_whenDeliveryFailsAndPartiesDisagree_thenStaffRetainControlOfTheOutcome() throws Exception {
        ApiSession admin = admin();
        ApiSession candidate = session();
        candidate.csrf();
        String applicantEmail = email("applicant");
        String contactEmail = email("employer");
        String anotherEmail = email("other-contact");
        String applicationId = application(candidate, applicantEmail, Map.of());
        confirm(candidate, applicantEmail, applicationId);
        admin.post(APPLICATIONS + "/" + applicationId + "/reviews", Map.of("status", "APPROVED"), 204);
        String employer = employer(admin);
        String contacts = EMPLOYERS + "/" + employer + "/contacts";
        String firstContact = id(admin.post(contacts, Map.of("name", "Hiring desk", "email", contactEmail), 201));
        String secondContact = id(admin.post(contacts, Map.of("name", "Other desk", "email", anotherEmail), 201));
        String position = catalogId(admin, "JOB_POSITION", "kuvar", "Kuvar");
        String listing = listing(admin, employer, position, "Referral opening", Map.of());
        admin.post(LISTINGS + "/" + listing + "/publish", Map.of(), 204);

        Map<String, Object> draft = Map.of("applicationId", applicationId, "listingId", listing,
                "shareEmail", true, "summary", "Approved summary");
        var prepared = admin.post(REFERRALS, draft, 201).required("referral");
        String id = id(prepared);
        assertThat(prepared.required("contactId").asString()).isEqualTo(firstContact);
        String path = REFERRALS + "/" + id;
        admin.post(REFERRALS, draft, 409);
        admin.post(path + "/notes", Map.of("text", "Agency-only note"), 204);

        int smtpPort = sender.getPort();
        try {
            // The HTTP listener cannot complete an SMTP handshake.
            sender.setPort(mailpitHttpPort());
            admin.post(path + "/send", Map.of(), 204);
        } finally {
            sender.setPort(smtpPort);
        }
        var failed = admin.get(path);
        assertThat(failed.required("referral").required("sentAt").isNull()).isTrue();
        var delivery = failed.required("deliveries").get(0);
        assertThat(delivery.required("status").asString()).isEqualTo("FAILED");
        admin.post(path + "/emails/" + id(delivery) + "/retry", Map.of(), 204);
        assertThat(entries(admin.get(path).required("attempts"))).extracting(row -> row.required("status").asString())
                .containsExactlyInAnyOrder("FAILED", "SENT", "SENT");

        String employerToken = mailToken(contactEmail, "referrals");
        String candidateToken = mailToken(applicantEmail, "referrals");
        var employerPortal = session();
        employerPortal.csrf();
        Map<String, String> employerHeader = portalHeader(employerToken);
        Map<String, String> candidateHeader = portalHeader(candidateToken);
        var visible = employerPortal.get("/api/referrals", employerHeader, 200).required("content").get(0);
        assertThat(id(visible)).isEqualTo(id);
        assertThat(visible.required("sharedEmail").asString()).isEqualTo(applicantEmail);
        assertThat(visible.required("sharedPhone").isNull()).isTrue();
        assertThat(employerPortal.download("/api/referrals/" + id + "/cv", employerHeader, 200).body()).isEqualTo(ApiSession.CV);
        candidate.get("/api/referrals/" + id + "/cv", candidateHeader, 404);
        employerPortal.post("/api/referrals/" + id + "/replies", Map.of("status", "CONTACT_MADE"), employerHeader, 204);
        candidate.post("/api/referrals/" + id + "/replies", Map.of("status", "NO_CONTACT", "note", "Private reply"),
                candidateHeader, 204);
        assertThat(employerPortal.get("/api/referrals", employerHeader, 200).toString())
                .doesNotContain("Private reply", "Agency-only note");
        var disagreed = admin.get(path);
        assertThat(disagreed.required("comparison").asString()).isEqualTo("DISAGREE");
        assertThat(disagreed.required("referral").required("outcome").asString()).isEqualTo("OPEN");

        admin.post(path + "/replies", Map.of("side", "CANDIDATE", "status", "HIRED", "source", "EMAIL"), 204);
        admin.post(path + "/reminders/EMPLOYER", Map.of(), 204);
        assertThat(mailToken(contactEmail, "referrals")).isEqualTo(employerToken);
        admin.put(path + "/case", Map.of("agentId", prepared.required("agentId").asString(), "outcome", "HIRE_CONFIRMED",
                "startDate", "2030-05-01", "salary", 1800, "currency", "EUR", "payPeriod", "MONTHLY",
                "nextAction", "Confirm paperwork", "reason", "Reviewed the case"), 204);
        var hire = admin.get(path).required("referral");
        assertThat(hire.required("salary").asInt()).isEqualTo(1800);
        assertThat(hire.required("confirmationDate").isNull()).isFalse();

        String repeat = id(admin.post(REFERRALS, Map.of("applicationId", applicationId, "listingId", listing,
                "allowRepeat", true, "contactId", secondContact), 201).required("referral"));
        admin.post(REFERRALS + "/" + repeat + "/send", Map.of(), 204);
        String anotherToken = mailToken(anotherEmail, "referrals");
        employerPortal.get("/api/referrals/" + repeat + "/cv", employerHeader, 404);
        employerPortal.post("/api/referrals/" + id + "/replies", Map.of("status", "HIRED"),
                portalHeader(anotherToken), 404);
        assertThat(entries(candidate.get("/api/referrals", candidateHeader, 200).required("content")))
                .extracting(ReferralFlowIT::id).containsExactlyInAnyOrder(id, repeat);
        assertThat(admin.get(path).required("referral").required("outcome").asString()).isEqualTo("HIRE_CONFIRMED");

        admin.post(path + "/links/EMPLOYER/replace", Map.of(), 204);
        String replacement = mailToken(contactEmail, "referrals");
        assertThat(replacement).isNotEqualTo(employerToken);
        employerPortal.get("/api/referrals", employerHeader, 404);
        assertThat(id(employerPortal.get("/api/referrals", portalHeader(replacement), 200).required("content").get(0)))
                .isEqualTo(id);
    }

    private static Map<String, String> portalHeader(String token) {
        return Map.of("X-Referral-Token", token);
    }
}
