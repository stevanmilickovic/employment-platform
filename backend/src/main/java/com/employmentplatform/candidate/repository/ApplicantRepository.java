package com.employmentplatform.candidate.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ApplicantRepository {

    private final JdbcClient jdbc;

    public ApplicantRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public void addConfirmation(UUID applicationId, String hash) {
        jdbc.sql("""
                INSERT INTO application_confirmation (token_hash, application_id, expires_at)
                VALUES (?, ?, now() + interval '24 hours')
                """).params(hash, applicationId).update();
    }

    public Optional<Confirmation> lockConfirmation(String hash) {
        return jdbc.sql("""
                SELECT application_id, confirmed_at IS NOT NULL AS confirmed
                FROM application_confirmation
                WHERE token_hash = ? AND expires_at > now() FOR UPDATE
                """).param(hash).query(Confirmation.class).optional();
    }

    public void storeVerifiedAccount(String email, UUID candidateId) {
        jdbc.sql("""
                INSERT INTO applicant_account (email, candidate_id) VALUES (?, ?) ON CONFLICT (email) DO NOTHING
                """).params(email, candidateId).update();
    }

    public void lockEmailIdentity(String email) {
        // Serialize creation for simultaneous confirmations of the same email.
        jdbc.sql("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))")
                .param(email).query((rs, row) -> Boolean.TRUE).single();
    }

    public Optional<UUID> candidateByEmail(String email) {
        return jdbc.sql("SELECT candidate_id FROM applicant_account WHERE email = ?")
                .param(email).query(UUID.class).optional();
    }

    public void confirm(UUID applicationId, UUID candidateId) {
        jdbc.sql("UPDATE job_application SET status = 'NEW', candidate_id = ?, submitted_at = now() WHERE id = ?")
                .params(candidateId, applicationId).update();
        jdbc.sql("UPDATE application_confirmation SET confirmed_at = now() WHERE application_id = ?")
                .param(applicationId).update();
    }

    public record Confirmation(UUID applicationId, boolean confirmed) {
    }
}
