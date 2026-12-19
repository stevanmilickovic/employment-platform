package com.employmentplatform.application.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.employmentplatform.application.domain.ApplicationRecords.Application;
import com.employmentplatform.application.domain.ApplicationRecords.CandidateMatch;
import com.employmentplatform.application.domain.ApplicationRecords.Cv;
import com.employmentplatform.application.domain.ApplicationRecords.Delivery;
import com.employmentplatform.application.domain.ApplicationRecords.Email;
import com.employmentplatform.application.domain.ApplicationRecords.Position;
import com.employmentplatform.application.domain.ApplicationRecords.PriorApplication;
import com.employmentplatform.application.domain.ApplicationRecords.Review;
import com.employmentplatform.application.domain.ApplicationStatus;
import com.employmentplatform.shared.AdminOrder;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ApplicationRepository {

    private final JdbcClient jdbc;

    public ApplicationRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void insert(UUID id, UUID listingId, UUID positionId, String position, String title, String employer, String name, String email,
                       String phone, String normalizedPhone, String coverMessage, Cv cv, List<UUID> positionIds) {
        jdbc.sql("""
                INSERT INTO job_application
                    (id, listing_id, submitted_position_id, submitted_position, submitted_listing_title, submitted_employer_name,
                     name, email, phone, normalized_phone,
                     cover_message, status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING_CONFIRMATION')
                """).params(id, listingId, positionId, position, title, employer, name, email, phone, normalizedPhone, coverMessage).update();
        jdbc.sql("INSERT INTO application_cv (application_id, filename, content) VALUES (?, ?, ?)")
                .params(id, cv.filename(), cv.content()).update();
        for (UUID preferredPositionId : positionIds) {
            jdbc.sql("INSERT INTO application_position (application_id, position_id) VALUES (?, ?)")
                    .params(id, preferredPositionId).update();
        }
    }

    public List<Application> search(String query, String status, UUID listingId, Boolean open, AdminOrder sort, int limit, long offset) {
        return jdbc.sql("""
                SELECT * FROM job_application
                WHERE status = coalesce(:status, status) AND (status <> 'PENDING_CONFIRMATION' OR :status = 'PENDING_CONFIRMATION')
                  AND (:q = '' OR strpos(lower(name), lower(:q)) > 0 OR strpos(lower(email), lower(:q)) > 0 OR id::text = :q)
                  AND (CAST(:listingId AS uuid) IS NULL OR listing_id = :listingId)
                  AND (CAST(:open AS boolean) IS NULL OR (listing_id IS NULL) = :open)
                ORDER BY %s
                LIMIT :limit OFFSET :offset
                """.formatted(sort.sql("submitted_at", "name", "id"))).param("q", query).param("status", status).param("listingId", listingId).param("open", open)
                .param("limit", limit).param("offset", offset).query(Application.class).list();
    }

    public List<Application> findByCandidate(UUID candidateId) {
        return jdbc.sql("SELECT * FROM job_application WHERE candidate_id = ? ORDER BY submitted_at DESC, id")
                .param(candidateId).query(Application.class).list();
    }

    public Optional<Application> find(UUID id) {
        return jdbc.sql("SELECT * FROM job_application WHERE id = ?").param(id).query(Application.class).optional();
    }

    public Optional<Application> lock(UUID id) {
        return jdbc.sql("SELECT * FROM job_application WHERE id = ? FOR UPDATE")
                .param(id).query(Application.class).optional();
    }

    public Optional<Cv> findCv(UUID id) {
        return jdbc.sql("SELECT filename, content FROM application_cv WHERE application_id = ?")
                .param(id).query(Cv.class).optional();
    }

    public List<Position> positions(UUID id) {
        return jdbc.sql("""
                SELECT entry.id, entry.name FROM application_position position
                JOIN catalog_entry entry ON entry.id = position.position_id
                WHERE position.application_id = ? ORDER BY entry.name, entry.id
                """).param(id).query(Position.class).list();
    }

    public List<Review> reviews(UUID id) {
        return jdbc.sql("""
                SELECT * FROM application_review WHERE application_id = ? ORDER BY recorded_at, id
                """).param(id).query(Review.class).list();
    }

    public void review(UUID id, UUID reviewerId, ApplicationStatus status, String note) {
        String statusName = status == null ? null : status.name();
        if (status != null) {
            jdbc.sql("UPDATE job_application SET status = ? WHERE id = ?").params(statusName, id).update();
        }
        jdbc.sql("""
                INSERT INTO application_review (id, application_id, reviewer_id, status, note) VALUES (?, ?, ?, ?, ?)
                """).params(UUID.randomUUID(), id, reviewerId, statusName, note).update();
    }

    public List<CandidateMatch> possibleCandidates(UUID id) {
        return jdbc.sql("""
                SELECT c.id, c.name, c.email FROM candidate c CROSS JOIN job_application current_application
                WHERE current_application.id = :id AND (
                    c.email = current_application.email OR c.normalized_phone = current_application.normalized_phone
                    OR EXISTS (
                        SELECT 1 FROM job_application previous
                        WHERE previous.candidate_id = c.id AND (previous.email = current_application.email
                            OR previous.normalized_phone = current_application.normalized_phone)
                    )
                )
                ORDER BY c.name, c.id LIMIT 25
                """).param("id", id).query(CandidateMatch.class).list();
    }

    public List<PriorApplication> possibleApplications(UUID id) {
        return jdbc.sql("""
                SELECT previous.id, previous.candidate_id, previous.name, previous.submitted_at
                FROM job_application previous CROSS JOIN job_application current_application
                WHERE current_application.id = :id AND previous.id <> :id AND previous.status <> 'PENDING_CONFIRMATION'
                  AND (previous.email = current_application.email
                      OR previous.normalized_phone = current_application.normalized_phone)
                ORDER BY previous.submitted_at DESC, previous.id LIMIT 25
                """).param("id", id).query(PriorApplication.class).list();
    }

    public UUID createCandidate(UUID applicationId) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO candidate (id, name, email, normalized_phone)
                SELECT ?, name, email, normalized_phone FROM job_application WHERE id = ?
                """).params(id, applicationId).update();
        return id;
    }

    public boolean linkCandidate(UUID applicationId, UUID candidateId) {
        return jdbc.sql("""
                UPDATE job_application SET candidate_id = :candidateId
                WHERE id = :id AND EXISTS (SELECT 1 FROM candidate WHERE id = :candidateId)
                """).param("id", applicationId).param("candidateId", candidateId).update() == 1;
    }

    public UUID queueEmail(UUID applicationId, String subject, String body) {
        UUID id = UUID.randomUUID();
        jdbc.sql("INSERT INTO application_email (id, application_id, subject, body) VALUES (?, ?, ?, ?)")
                .params(id, applicationId, subject, body).update();
        return id;
    }

    public List<Delivery> deliveries(UUID id) {
        return jdbc.sql("""
                SELECT id, subject, body, status, attempted_at FROM application_email WHERE application_id = ?
                ORDER BY attempted_at DESC NULLS LAST, id
                """).param(id).query(Delivery.class).list();
    }

    public Optional<Email> lockEmail(UUID applicationId, UUID emailId) {
        return jdbc.sql("""
                SELECT mail.id, application.email AS recipient, mail.subject, mail.body, mail.status
                FROM application_email mail JOIN job_application application ON application.id = mail.application_id
                WHERE mail.id = ? AND mail.application_id = ? FOR UPDATE OF mail
                """).params(emailId, applicationId).query(Email.class).optional();
    }

    public void finishEmail(UUID id, String status) {
        jdbc.sql("UPDATE application_email SET status = ?, attempted_at = now() WHERE id = ?")
                .params(status, id).update();
    }
}
