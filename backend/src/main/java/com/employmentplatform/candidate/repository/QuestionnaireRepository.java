package com.employmentplatform.candidate.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.employmentplatform.candidate.domain.QuestionnaireRecords.ApprovedAnswer;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Candidate;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Form;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Item;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Question;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Section;
import com.employmentplatform.candidate.domain.QuestionKind;
import com.employmentplatform.shared.AdminOrder;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class QuestionnaireRepository {

    private static final String LATEST_QUESTIONS = """
            SELECT q.*, v.id AS version_id, v.version, v.label_en, v.label_sr, v.kind, v.required
            FROM questionnaire_question q JOIN LATERAL (
                SELECT * FROM questionnaire_question_version WHERE question_id = q.id ORDER BY version DESC LIMIT 1
            ) v ON true
            """;

    private final JdbcClient jdbc;

    public QuestionnaireRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Section> sections(AdminOrder sort) {
        return jdbc.sql("SELECT id, position_id, title_en, title_sr, active FROM questionnaire_section ORDER BY "
                + sort.sql("created_at", "title_en", "id")).query(Section.class).list();
    }

    public List<Question> questions(UUID sectionId) {
        return jdbc.sql(LATEST_QUESTIONS + " WHERE q.section_id = ? ORDER BY q.sort_order, q.id")
                .param(sectionId).query(Question.class).list();
    }

    public void createSection(UUID id, UUID positionId, String en, String sr, boolean active) {
        jdbc.sql("INSERT INTO questionnaire_section (id, position_id, title_en, title_sr, active) VALUES (?, ?, ?, ?, ?)")
                .params(id, positionId, en, sr, active).update();
    }

    public boolean updateSection(UUID id, UUID positionId, String en, String sr, boolean active) {
        return jdbc.sql("UPDATE questionnaire_section SET position_id = ?, title_en = ?, title_sr = ?, active = ? WHERE id = ?")
                .params(positionId, en, sr, active, id).update() == 1;
    }

    public boolean sectionExists(UUID id) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM questionnaire_section WHERE id = ?)")
                .param(id).query(Boolean.class).single();
    }

    public void createQuestion(UUID id, UUID sectionId, int order, boolean active) {
        jdbc.sql("INSERT INTO questionnaire_question (id, section_id, sort_order, active) VALUES (?, ?, ?, ?)")
                .params(id, sectionId, order, active).update();
    }

    public boolean updateQuestion(UUID id, UUID sectionId, int order, boolean active) {
        return jdbc.sql("UPDATE questionnaire_question SET sort_order = ?, active = ? WHERE id = ? AND section_id = ?")
                .params(order, active, id, sectionId).update() == 1;
    }

    public void addVersion(UUID questionId, String en, String sr, QuestionKind kind, boolean required) {
        jdbc.sql("""
                INSERT INTO questionnaire_question_version (id, question_id, version, label_en, label_sr, kind, required)
                SELECT ?, ?, coalesce(max(version), 0) + 1, ?, ?, ?, ?
                FROM questionnaire_question_version WHERE question_id = ?
                """).params(UUID.randomUUID(), questionId, en, sr, kind.name(), required, questionId).update();
    }

    public Optional<UUID> lockCandidate(UUID candidateId) {
        return jdbc.sql("SELECT id FROM candidate WHERE id = ? FOR UPDATE").param(candidateId).query(UUID.class).optional();
    }

    public Optional<Candidate> candidate(UUID id) {
        return jdbc.sql("SELECT id, name, email FROM candidate WHERE id = ?").param(id).query(Candidate.class).optional();
    }

    public List<Candidate> search(String query, UUID position, UUID location, UUID language, Integer experience,
                                  String availableBy, String questionnaireStatus, AdminOrder sort, int limit, long offset) {
        return jdbc.sql("""
                SELECT c.id, c.name, c.email FROM candidate c
                WHERE (:q = '' OR strpos(lower(c.name), lower(:q)) > 0
                    OR strpos(lower(c.email), lower(:q)) > 0 OR c.id::text = :q)
                  AND (CAST(:status AS text) IS NULL OR :status = (
                    SELECT CASE WHEN status = 'OPEN' AND feedback IS NOT NULL THEN 'CHANGES_REQUESTED' ELSE status END
                    FROM candidate_questionnaire WHERE candidate_id = c.id
                    ORDER BY created_at DESC, id LIMIT 1))
                  AND (CAST(:position AS text) IS NULL OR EXISTS (
                    SELECT 1 FROM candidate_approved_answer a JOIN questionnaire_question q ON q.id = a.question_id
                    WHERE a.candidate_id = c.id AND q.field_key = 'positions' AND jsonb_exists(a.answer, :position)))
                  AND (CAST(:location AS text) IS NULL OR EXISTS (
                    SELECT 1 FROM candidate_approved_answer a JOIN questionnaire_question q ON q.id = a.question_id
                    WHERE a.candidate_id = c.id AND q.field_key = 'locations' AND jsonb_exists(a.answer, :location)))
                  AND (CAST(:language AS text) IS NULL OR EXISTS (
                    SELECT 1 FROM candidate_approved_answer a JOIN questionnaire_question q ON q.id = a.question_id
                    WHERE a.candidate_id = c.id AND q.field_key = 'languages' AND jsonb_exists(a.answer, :language)))
                  AND (CAST(:experience AS int) IS NULL OR EXISTS (
                    SELECT 1 FROM candidate_approved_answer a JOIN questionnaire_question q ON q.id = a.question_id
                    WHERE a.candidate_id = c.id AND q.field_key = 'experience'
                      AND CASE WHEN a.answer->>0 ~ '^[0-9]{1,3}$' THEN CAST(a.answer->>0 AS int) END >= :experience))
                  AND (CAST(:availableBy AS text) IS NULL OR EXISTS (
                    SELECT 1 FROM candidate_approved_answer a JOIN questionnaire_question q ON q.id = a.question_id
                    WHERE a.candidate_id = c.id AND q.field_key = 'availability'
                      AND a.answer->>0 <> 'unsure' AND a.answer->>0 <= :availableBy))
                ORDER BY %s LIMIT :limit OFFSET :offset
                """.formatted(sort.sql("c.created_at", "c.name", "c.id"))).param("q", query).param("position", string(position)).param("location", string(location))
                .param("status", questionnaireStatus).param("language", string(language)).param("experience", experience).param("availableBy", availableBy)
                .param("limit", limit).param("offset", offset).query(Candidate.class).list();
    }

    public List<ApprovedAnswer> answers(UUID candidateId) {
        return jdbc.sql("""
                SELECT a.question_id, a.version_id, q.field_key, v.label_en, v.label_sr, v.kind,
                       a.answer::text AS answer, a.approved_at
                FROM candidate_approved_answer a JOIN questionnaire_question q ON q.id = a.question_id
                JOIN questionnaire_question_version v ON v.id = a.version_id
                WHERE a.candidate_id = ? ORDER BY q.section_id, q.sort_order, q.id
                """).param(candidateId).query(ApprovedAnswer.class).list();
    }

    public List<Form> forms(UUID candidateId) {
        return jdbc.sql("SELECT * FROM candidate_questionnaire WHERE candidate_id = ? ORDER BY created_at DESC, id")
                .param(candidateId).query(Form.class).list();
    }

    public Optional<Form> form(UUID id) {
        return jdbc.sql("SELECT * FROM candidate_questionnaire WHERE id = ?").param(id).query(Form.class).optional();
    }

    public Optional<Form> activeForm(UUID candidateId) {
        return jdbc.sql("""
                SELECT * FROM candidate_questionnaire WHERE candidate_id = ? AND status IN ('OPEN', 'SUBMITTED')
                """).param(candidateId).query(Form.class).optional();
    }

    public Optional<UUID> latestApprovedApplication(UUID candidateId) {
        return jdbc.sql("""
                SELECT id FROM job_application WHERE candidate_id = ? AND status = 'APPROVED'
                ORDER BY submitted_at DESC, id LIMIT 1
                """).param(candidateId).query(UUID.class).optional();
    }

    public Optional<UUID> latestApplication(String email) {
        return jdbc.sql("""
                SELECT id FROM job_application WHERE email = ? AND status <> 'PENDING_CONFIRMATION'
                ORDER BY submitted_at DESC, id LIMIT 1
                """).param(email).query(UUID.class).optional();
    }

    public List<Question> applicable(UUID candidateId, boolean missingOnly) {
        return jdbc.sql(LATEST_QUESTIONS + """
                JOIN questionnaire_section s ON s.id = q.section_id
                WHERE q.active AND s.active AND (s.position_id IS NULL OR EXISTS (
                    SELECT 1 FROM candidate_approved_answer a
                    JOIN questionnaire_question preference ON preference.id = a.question_id
                    WHERE a.candidate_id = :candidate AND preference.field_key = 'positions'
                      AND jsonb_exists(a.answer, s.position_id::text)
                ) OR EXISTS (
                    SELECT 1 FROM job_application a
                    WHERE a.candidate_id = :candidate AND a.status = 'APPROVED'
                      AND (a.submitted_position_id = s.position_id OR EXISTS (
                        SELECT 1 FROM application_position p WHERE p.application_id = a.id AND p.position_id = s.position_id))
                ))
                AND (NOT :missingOnly OR NOT EXISTS (
                    SELECT 1 FROM candidate_approved_answer answer
                    WHERE answer.candidate_id = :candidate AND answer.question_id = q.id
                ))
                ORDER BY s.position_id NULLS FIRST, s.title_en, q.sort_order, q.id
                """).param("candidate", candidateId).param("missingOnly", missingOnly).query(Question.class).list();
    }

    public void createForm(UUID id, UUID candidateId, UUID applicationId) {
        jdbc.sql("INSERT INTO candidate_questionnaire (id, candidate_id, application_id, status) VALUES (?, ?, ?, 'OPEN')")
                .params(id, candidateId, applicationId).update();
    }

    public void addItems(UUID formId, List<Question> questions) {
        for (Question question : questions) {
            jdbc.sql("""
                    INSERT INTO candidate_questionnaire_item (questionnaire_id, question_id, version_id,
                        section_id, section_title_en, section_title_sr, sort_order, answer)
                    SELECT :formId, :questionId, :versionId, s.id, s.title_en, s.title_sr, :ordering,
                        CASE WHEN previous_version.kind = current_version.kind THEN a.answer END
                    FROM questionnaire_section s
                    JOIN questionnaire_question_version current_version ON current_version.id = :versionId
                    JOIN candidate_questionnaire form ON form.id = :formId
                    LEFT JOIN candidate_approved_answer a ON a.candidate_id = form.candidate_id AND a.question_id = :questionId
                    LEFT JOIN questionnaire_question_version previous_version ON previous_version.id = a.version_id
                    WHERE s.id = :sectionId
                    ON CONFLICT DO NOTHING
                    """).param("formId", formId).param("questionId", question.id()).param("versionId", question.versionId())
                    .param("ordering", question.sortOrder()).param("sectionId", question.sectionId()).update();
        }
    }

    public List<Item> items(UUID formId) {
        return jdbc.sql("""
                SELECT i.question_id, i.version_id, i.section_id, i.section_title_en, i.section_title_sr,
                       v.label_en, v.label_sr, v.kind, v.required, i.answer::text AS answer
                FROM candidate_questionnaire_item i JOIN questionnaire_question_version v ON v.id = i.version_id
                WHERE i.questionnaire_id = ? ORDER BY i.section_title_en, i.sort_order, i.question_id
                """).param(formId).query(Item.class).list();
    }

    public void answer(UUID formId, UUID questionId, String answer) {
        jdbc.sql("UPDATE candidate_questionnaire_item SET answer = CAST(? AS jsonb) WHERE questionnaire_id = ? AND question_id = ?")
                .params(answer, formId, questionId).update();
    }

    public void submit(UUID formId) {
        jdbc.sql("UPDATE candidate_questionnaire SET status = 'SUBMITTED', submitted_at = now() WHERE id = ?")
                .param(formId).update();
    }

    public void review(Form form, UUID reviewerId, boolean approve) {
        jdbc.sql("UPDATE candidate_questionnaire SET status = ?, reviewed_at = now(), reviewer_id = ? WHERE id = ?")
                .params(approve ? "APPROVED" : "CHANGES_REQUESTED", reviewerId, form.id()).update();
        if (approve) {
            jdbc.sql("""
                    INSERT INTO candidate_approved_answer (candidate_id, question_id, version_id, answer)
                    SELECT ?, question_id, version_id, answer FROM candidate_questionnaire_item WHERE questionnaire_id = ?
                    ON CONFLICT (candidate_id, question_id) DO UPDATE SET version_id = excluded.version_id,
                        answer = excluded.answer, approved_at = now()
                    """).params(form.candidateId(), form.id()).update();
        }
    }

    public void setFeedback(UUID formId, String feedback) {
        jdbc.sql("UPDATE candidate_questionnaire SET feedback = ? WHERE id = ?")
                .params(feedback, formId).update();
    }

    public void copyForm(UUID source, UUID target) {
        jdbc.sql("""
                INSERT INTO candidate_questionnaire_item (questionnaire_id, question_id, version_id,
                    section_id, section_title_en, section_title_sr, sort_order, answer)
                SELECT ?, question_id, version_id, section_id, section_title_en, section_title_sr, sort_order, answer
                FROM candidate_questionnaire_item WHERE questionnaire_id = ?
                """).params(target, source).update();
    }

    public void createAccess(String hash, UUID candidateId) {
        jdbc.sql("""
                INSERT INTO candidate_questionnaire_access (token_hash, candidate_id, expires_at)
                VALUES (?, ?, now() + interval '30 days')
                """).params(hash, candidateId).update();
    }

    public Optional<UUID> candidateByAccess(String hash) {
        return jdbc.sql("SELECT candidate_id FROM candidate_questionnaire_access WHERE token_hash = ? AND expires_at > now()")
                .param(hash).query(UUID.class).optional();
    }

    private static String string(UUID value) {
        return value == null ? null : value.toString();
    }
}
