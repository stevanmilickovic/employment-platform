--liquibase formatted sql

--changeset employment:006-contact-checks
ALTER TABLE referral_email ALTER COLUMN requested_by DROP NOT NULL;
ALTER TABLE referral_email_attempt ALTER COLUMN staff_id DROP NOT NULL;
CREATE UNIQUE INDEX referral_contact_check_idx ON referral_email (referral_id, kind)
    WHERE kind IN ('CANDIDATE_CHECK', 'EMPLOYER_CHECK');
CREATE INDEX referral_open_sent_idx ON referral (sent_at, id)
    WHERE sent_at IS NOT NULL AND outcome NOT IN ('HIRE_CONFIRMED', 'CLOSED_WITHOUT_PLACEMENT');
