package com.employmentplatform.candidate.domain;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.employmentplatform.application.domain.ApplicationRecords.Application;
import com.fasterxml.jackson.annotation.JsonRawValue;

public final class QuestionnaireRecords {

    private QuestionnaireRecords() {
    }

    public record Section(UUID id, UUID positionId, String titleEn, String titleSr, boolean active) {
    }

    public record Question(UUID id, UUID sectionId, UUID versionId, int version, String fieldKey, String labelEn,
                           String labelSr, QuestionKind kind, boolean required, boolean active, int sortOrder) {
    }

    public record Item(UUID questionId, UUID versionId, UUID sectionId, String sectionTitleEn, String sectionTitleSr,
                       String labelEn, String labelSr, QuestionKind kind, boolean required, @JsonRawValue String answer) {
    }

    public record Form(UUID id, UUID candidateId, UUID applicationId, String status, OffsetDateTime createdAt,
                       OffsetDateTime submittedAt, OffsetDateTime reviewedAt, UUID reviewerId, String feedback) {
    }

    public record Candidate(UUID id, String name, String email) {
    }

    public record ApprovedAnswer(UUID questionId, UUID versionId, String fieldKey, String labelEn, String labelSr,
                                 QuestionKind kind, @JsonRawValue String answer, OffsetDateTime approvedAt) {
    }

    public record Profile(Candidate candidate, List<ApprovedAnswer> approvedAnswers, List<Form> questionnaires,
                          List<Application> applications, List<Question> editableQuestions) {
    }

    public record Detail(Form questionnaire, List<Item> items) {
    }
}
