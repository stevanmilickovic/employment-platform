package com.employmentplatform.candidate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.employmentplatform.integration.support.PlatformWebITSupport;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CandidateQuestionnaireIT extends PlatformWebITSupport {

    private static final String SECTIONS = "/api/admin/questionnaires/sections";

    @Test
    void givenApprovedCommonAnswers_whenAddingRoleAndRefreshing_thenOnlyMissingOrSelectedQuestionsAreAsked() {
        var admin = admin();
        var applicant = session();
        applicant.csrf();
        String email = email("questionnaire");
        String firstPosition = id(admin.post("/api/admin/job-positions", Map.of("name", "First " + suffix), 201));
        String firstSection = id(admin.post(SECTIONS, Map.of("positionId", firstPosition, "titleEn", "First role",
                "titleSr", "Prva uloga", "active", true), 201));
        String firstQuestion = id(admin.post(SECTIONS + "/" + firstSection + "/questions",
                question("Original prompt", "Prvobitno pitanje"), 201));
        String firstApplication = application(applicant, email, Map.of("preferredPositionIds", List.of(firstPosition)));
        confirm(applicant, email, firstApplication);
        String candidate = admin.get(APPLICATIONS + "/" + firstApplication).required("application").required("candidateId").asString();
        admin.post(APPLICATIONS + "/" + firstApplication + "/reviews", Map.of("status", "APPROVED"), 204);
        String token = mailToken(email, "questionnaire");
        Map<String, String> headers = Map.of("X-Questionnaire-Token", token);
        var active = applicant.get("/api/questionnaire", headers, 200).required("active");
        String form = id(active.required("questionnaire"));
        String availability = idFromKind(active.required("items"), "AVAILABILITY");
        String experience = idFromKind(active.required("items"), "NUMBER");
        admin.put(SECTIONS + "/" + firstSection + "/questions/" + firstQuestion,
                question("Edited prompt", "Izmenjeno pitanje"), 200);

        applicant.post("/api/questionnaire/" + form + "/submit", Map.of("answers", Map.of()), headers, 400);
        applicant.post("/api/questionnaire/" + form + "/submit", Map.of("answers", Map.of(
                availability, List.of("2030-05-01"), experience, List.of("4"), firstQuestion, List.of("Example"))), headers, 204);
        String candidatePath = CANDIDATES + "/" + candidate;
        var firstDetail = admin.get(candidatePath + "/questionnaires/" + form);
        var original = entries(firstDetail.required("items")).stream()
                .filter(item -> item.required("questionId").asString().equals(firstQuestion)).findFirst().orElseThrow();
        assertThat(original.required("labelEn").asString()).isEqualTo("Original prompt");
        assertThat(original.required("labelSr").asString()).isEqualTo("Prvobitno pitanje");
        admin.post(candidatePath + "/questionnaires/" + form + "/review", Map.of("approve", true), 204);
        assertThat(entries(admin.get(CANDIDATES + "?q=" + candidate + "&experience=4").required("content")))
                .extracting(CandidateQuestionnaireIT::id).containsExactly(candidate);

        String secondPosition = id(admin.post("/api/admin/job-positions", Map.of("name", "Second " + suffix), 201));
        String secondSection = id(admin.post(SECTIONS, Map.of("positionId", secondPosition, "titleEn", "Second role",
                "titleSr", "Druga uloga", "active", true), 201));
        String secondQuestion = id(admin.post(SECTIONS + "/" + secondSection + "/questions",
                question("New role question", "Pitanje za novu ulogu"), 201));
        String secondApplication = application(applicant, email, Map.of("preferredPositionIds", List.of(secondPosition)));
        confirm(applicant, email, secondApplication);
        admin.post(APPLICATIONS + "/" + secondApplication + "/reviews", Map.of("status", "APPROVED"), 204);
        var second = applicant.get("/api/questionnaire", headers, 200).required("active");
        assertThat(entries(second.required("items"))).extracting(item -> item.required("questionId").asString())
                .containsExactly(secondQuestion);
        String secondForm = id(second.required("questionnaire"));
        applicant.post("/api/questionnaire/" + secondForm + "/submit",
                Map.of("answers", Map.of(secondQuestion, List.of("Answered"))), headers, 204);
        admin.post(candidatePath + "/questionnaires/" + secondForm + "/review",
                Map.of("approve", false, "feedback", "Please give one example."), 204);
        var correction = applicant.get("/api/questionnaire", headers, 200).required("active");
        assertThat(entries(correction.required("items"))).extracting(item -> item.required("questionId").asString())
                .containsExactly(secondQuestion);
        String correctionId = id(correction.required("questionnaire"));
        applicant.post("/api/questionnaire/" + correctionId + "/submit",
                Map.of("answers", Map.of(secondQuestion, List.of("Second example"))), headers, 204);
        admin.post(candidatePath + "/questionnaires/" + correctionId + "/review", Map.of("approve", true), 204);

        admin.post(candidatePath + "/questionnaires/invite", Map.of("refreshQuestions", List.of(experience)), 204);
        var refresh = applicant.get("/api/questionnaire", headers, 200).required("active");
        assertThat(entries(refresh.required("items"))).extracting(item -> item.required("questionId").asString())
                .containsExactly(experience);
        String refreshId = id(refresh.required("questionnaire"));
        applicant.post("/api/questionnaire/" + refreshId + "/submit",
                Map.of("answers", Map.of(experience, List.of("6"))), headers, 204);
        assertThat(admin.get(CANDIDATES + "?q=" + candidate + "&experience=6").required("content").isEmpty()).isTrue();
        admin.post(candidatePath + "/questionnaires/" + refreshId + "/review", Map.of("approve", true), 204);
        assertThat(entries(admin.get(CANDIDATES + "?q=" + candidate + "&experience=6").required("content")))
                .extracting(CandidateQuestionnaireIT::id).containsExactly(candidate);
        String update = id(applicant.post("/api/questionnaire/updates", Map.of("questions", List.of(availability)), headers, 200));
        applicant.post("/api/questionnaire/" + update + "/submit",
                Map.of("answers", Map.of(availability, List.of("unsure"))), headers, 204);
    }

    private static String idFromKind(tools.jackson.databind.JsonNode items, String kind) {
        return entries(items).stream().filter(item -> item.required("kind").asString().equals(kind)).findFirst()
                .orElseThrow().required("questionId").asString();
    }

    private static Map<String, Object> question(String english, String serbian) {
        return Map.of("labelEn", english, "labelSr", serbian, "kind", "TEXT", "required", true,
                "sortOrder", 1, "active", true);
    }
}
