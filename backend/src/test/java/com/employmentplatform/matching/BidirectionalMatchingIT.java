package com.employmentplatform.matching;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.employmentplatform.integration.support.ApiSession;
import com.employmentplatform.integration.support.PlatformWebITSupport;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import static org.assertj.core.api.Assertions.assertThat;

class BidirectionalMatchingIT extends PlatformWebITSupport {

    @Test
    void givenApprovedRole_whenEvaluatingBothDirections_thenEligibilityRankingAndReasonsAgree() {
        var admin = admin();
        var applicant = session();
        applicant.csrf();
        String email = email("match");
        String employer = employer(admin);
        String waiter = catalogId(admin, "JOB_POSITION", "konobar", "Konobar");
        String bartender = catalogId(admin, "JOB_POSITION", "sanker", "Šanker");
        String good = opening(admin, employer, waiter, "Good", 1500, "EUR", 40);
        String equallyGood = opening(admin, employer, waiter, "Also good", 1500, "EUR", 40);
        String cheap = opening(admin, employer, waiter, "Cheap", 800, "EUR", 40);
        String longHours = opening(admin, employer, waiter, "Long hours", 1500, "EUR", 60);
        String differentCurrency = opening(admin, employer, waiter, "Mixed currency", 1500, "USD", 40);
        String differentRole = opening(admin, employer, bartender, "Different role", 1500, "EUR", 40);

        String first = application(applicant, email, Map.of("preferredPositionIds", List.of(waiter)));
        confirm(applicant, email, first);
        String candidate = admin.get(APPLICATIONS + "/" + first).required("application").required("candidateId").asString();
        String candidatePath = CANDIDATES + "/" + candidate;
        String matchPath = candidatePath + "/matches";
        admin.post(APPLICATIONS + "/" + first + "/reviews", Map.of("status", "APPROVED"), 204);
        assertThat(admin.get(matchPath).required("content").isEmpty()).isTrue();
        assertThat(admin.get(LISTINGS + "/" + good + "/matches").required("content").isEmpty()).isTrue();

        String common = entries(admin.get("/api/admin/questionnaires/sections")).stream()
                .filter(section -> section.required("positionId").isNull()).findFirst().orElseThrow().required("id").asString();
        var questions = entries(admin.get("/api/admin/questionnaires/sections/" + common + "/questions"));
        Map<String, String> keys = new HashMap<>();
        questions.forEach(question -> keys.put(question.required("fieldKey").asString(), id(question)));
        Map<String, Object> answers = Map.of(
                keys.get("experience"), List.of("4"), keys.get("availability"), List.of("unsure"),
                keys.get("minimum_pay"), List.of("1000"), keys.get("pay_currency"), List.of("EUR"),
                keys.get("pay_period"), List.of("MONTHLY"), keys.get("maximum_weekly_hours"), List.of("45"),
                keys.get("hours_required"), List.of("true"), keys.get("positions"), List.of(waiter));
        Map<String, String> headers = Map.of("X-Questionnaire-Token", mailToken(email, "questionnaire"));
        finishQuestionnaire(admin, applicant, candidatePath, headers, answers);

        var all = entries(admin.get(matchPath).required("content"));
        assertThat(all).extracting(item -> item.required("listingId").asString())
                .containsExactlyInAnyOrder(good, equallyGood, differentCurrency);
        var goodPair = all.stream().filter(item -> item.required("listingId").asString().equals(good)).findFirst().orElseThrow();
        assertThat(entries(admin.get(LISTINGS + "/" + good + "/matches").required("content"))).contains(goodPair);
        assertThat(entries(goodPair.required("reasons"))).extracting(JsonNode::asString)
                .contains("POSITION_MATCH", "PAY_MATCH", "HOURS_MATCH");
        assertThat(all.getLast().required("listingId").asString()).isEqualTo(differentCurrency);
        assertThat(entries(all.getLast().required("reasons"))).extracting(JsonNode::asString).contains("PAY_UNKNOWN");
        assertThat(admin.get(matchPath + "?size=1&page=0").required("content").get(0)).isEqualTo(all.get(0));
        assertThat(admin.get(matchPath + "?size=1&page=1").required("content").get(0)).isEqualTo(all.get(1));
        assertThat(admin.get(LISTINGS + "/" + cheap + "/matches").required("content").isEmpty()).isTrue();
        assertThat(admin.get(LISTINGS + "/" + longHours + "/matches").required("content").isEmpty()).isTrue();

        String newApplication = application(applicant, email, Map.of("preferredPositionIds", List.of(bartender)));
        confirm(applicant, email, newApplication);
        admin.post(APPLICATIONS + "/" + newApplication + "/reviews", Map.of("status", "APPROVED"), 204);
        assertThat(admin.get(LISTINGS + "/" + differentRole + "/matches").required("content").isEmpty()).isTrue();
        assertThat(entries(admin.get(matchPath).required("content"))).contains(goodPair);
        finishQuestionnaire(admin, applicant, candidatePath, headers, Map.of());
        assertThat(entries(admin.get(matchPath).required("content")).stream()
                .map(item -> item.required("listingId").asString())).contains(differentRole);
        admin.put(LISTINGS + "/" + good + "/filled", Map.of("filled", true), 204);
        assertThat(admin.get(LISTINGS + "/" + good + "/matches").required("content").isEmpty()).isTrue();
    }

    private String opening(ApiSession admin, String employer, String position, String title,
                           int maximumPay, String currency, int hours) {
        String id = listing(admin, employer, position, title,
                Map.of("maximumPay", maximumPay, "currency", currency, "payPeriod", "MONTHLY"));
        admin.put(LISTINGS + "/" + id + "/matching-requirements", Map.of("weeklyHours", hours), 200);
        admin.post(LISTINGS + "/" + id + "/publish", Map.of(), 204);
        return id;
    }

    private static void finishQuestionnaire(ApiSession admin, ApiSession applicant, String candidatePath,
                                            Map<String, String> headers, Map<String, Object> answers) {
        String form = id(applicant.get("/api/questionnaire", headers, 200).required("active").required("questionnaire"));
        applicant.post("/api/questionnaire/" + form + "/submit", Map.of("answers", answers), headers, 204);
        admin.post(candidatePath + "/questionnaires/" + form + "/review", Map.of("approve", true), 204);
    }
}
