package com.employmentplatform.referral.repository;

import java.time.Instant;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.employmentplatform.referral.domain.ReferralRecords.Attempt;
import com.employmentplatform.referral.domain.ReferralRecords.Availability;
import com.employmentplatform.referral.domain.ReferralRecords.Case;
import com.employmentplatform.referral.domain.ReferralRecords.CaseUpdate;
import com.employmentplatform.referral.domain.ReferralRecords.Delivery;
import com.employmentplatform.referral.domain.ReferralRecords.Draft;
import com.employmentplatform.referral.domain.ReferralRecords.Email;
import com.employmentplatform.referral.domain.ReferralRecords.EmailKind;
import com.employmentplatform.referral.domain.ReferralRecords.Event;
import com.employmentplatform.referral.domain.ReferralRecords.Inbound;
import com.employmentplatform.referral.domain.ReferralRecords.IncomingMail;
import com.employmentplatform.referral.domain.ReferralRecords.Outcome;
import com.employmentplatform.referral.domain.ReferralRecords.Portal;
import com.employmentplatform.referral.domain.ReferralRecords.PortalCase;
import com.employmentplatform.referral.domain.ReferralRecords.QueueRow;
import com.employmentplatform.referral.domain.ReferralRecords.Reply;
import com.employmentplatform.referral.domain.ReferralRecords.ReplyStatus;
import com.employmentplatform.referral.domain.ReferralRecords.Side;
import com.employmentplatform.referral.domain.ReferralRecords.Source;
import com.employmentplatform.referral.domain.ReferralRecords.Terms;
import com.employmentplatform.shared.AdminOrder;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ReferralRepository {

    private final JdbcClient jdbc;

    public ReferralRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<QueueRow> search(String query, UUID agentId, UUID employerId, UUID candidateId, Outcome outcome, Boolean attention,
                                 String delivery, AdminOrder sort, int limit, long offset) {
        return jdbc.sql("""
                WITH queue AS (
                    SELECT r.id, r.candidate_id, r.candidate_name, r.employer_id, r.employer_name, r.listing_id,
                           r.listing_title, r.recipient_name, r.agent_id, r.outcome, r.sent_at, r.next_action, r.created_at,
                           candidate.status AS candidate_reply, employer.status AS employer_reply,
                           coalesce(candidate.start_date <> employer.start_date OR candidate.salary <> employer.salary
                               OR candidate.currency <> employer.currency OR candidate.pay_period <> employer.pay_period,
                               false) AS terms_differ,
                           coalesce(mail.status, 'DRAFT') AS delivery_status,
                           (EXISTS (SELECT 1 FROM referral_email failed WHERE failed.referral_id = r.id AND failed.status = 'FAILED')
                            OR (r.outcome NOT IN ('HIRE_CONFIRMED', 'CLOSED_WITHOUT_PLACEMENT') AND (
                               (candidate.status IS NOT NULL AND employer.status IS NOT NULL AND coalesce((
                                   candidate.status <> employer.status OR candidate.start_date <> employer.start_date
                                   OR candidate.salary <> employer.salary OR candidate.currency <> employer.currency
                                   OR candidate.pay_period <> employer.pay_period), false))
                               OR (r.sent_at IS NOT NULL AND r.sent_at <= now() - interval '7 days' AND (candidate.status IS NULL OR employer.status IS NULL))
                               OR r.outcome = 'FOLLOW_UP_NEEDED'
                            ))) AS needs_attention
                    FROM referral r
                    LEFT JOIN LATERAL (SELECT * FROM referral_reply WHERE referral_id = r.id AND side = 'CANDIDATE'
                                       ORDER BY recorded_at DESC, id DESC LIMIT 1) candidate ON true
                    LEFT JOIN LATERAL (SELECT * FROM referral_reply WHERE referral_id = r.id AND side = 'EMPLOYER'
                                       ORDER BY recorded_at DESC, id DESC LIMIT 1) employer ON true
                    LEFT JOIN referral_email mail ON mail.referral_id = r.id AND mail.kind = 'DOCUMENTS'
                    WHERE (:query = '' OR strpos(lower(r.candidate_name), lower(:query)) > 0
                            OR strpos(lower(r.employer_name), lower(:query)) > 0
                            OR strpos(lower(r.listing_title), lower(:query)) > 0 OR r.id::text = :query)
                      AND (CAST(:agentId AS uuid) IS NULL OR r.agent_id = :agentId)
                      AND (CAST(:employerId AS uuid) IS NULL OR r.employer_id = :employerId)
                      AND (CAST(:candidateId AS uuid) IS NULL OR r.candidate_id = :candidateId)
                      AND r.outcome = coalesce(:outcome, r.outcome)
                )
                SELECT * FROM queue
                WHERE needs_attention = coalesce(:attention, needs_attention)
                  AND delivery_status = coalesce(:delivery, delivery_status)
                ORDER BY %s LIMIT :limit OFFSET :offset
                """.formatted(sort.sql("created_at", "candidate_name", "id"))).param("query", query).param("agentId", agentId).param("employerId", employerId).param("candidateId", candidateId)
                .param("outcome", outcome == null ? null : outcome.name()).param("attention", attention)
                .param("delivery", delivery).param("limit", limit).param("offset", offset).query(QueueRow.class).list();
    }

    public Optional<Case> find(UUID id) {
        return jdbc.sql("SELECT * FROM referral WHERE id = ?").param(id).query(Case.class).optional();
    }

    public Optional<Case> lock(UUID id) {
        return jdbc.sql("SELECT * FROM referral WHERE id = ? FOR UPDATE").param(id).query(Case.class).optional();
    }

    public boolean alreadyReferred(UUID candidateId, UUID listingId) {
        return jdbc.sql("""
                SELECT EXISTS (SELECT 1 FROM referral WHERE candidate_id = ? AND listing_id = ?
                    AND (sent_at IS NOT NULL OR outcome <> 'CLOSED_WITHOUT_PLACEMENT'))
                """).params(candidateId, listingId).query(Boolean.class).single();
    }

    public void create(Draft referral) {
        jdbc.sql("""
                INSERT INTO referral (id, candidate_id, application_id, listing_id, employer_id, contact_id,
                    candidate_name, listing_title, employer_name, recipient_name, candidate_email, recipient_email,
                    shared_email, shared_phone, shared_summary, shared_message, agent_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """).params(referral.id(), referral.candidateId(), referral.applicationId(), referral.listingId(),
                referral.employerId(), referral.contactId(), referral.candidateName(), referral.listingTitle(),
                referral.employerName(), referral.recipientName(), referral.candidateEmail(), referral.recipientEmail(),
                referral.sharedEmail(), referral.sharedPhone(), referral.sharedSummary(), referral.sharedMessage(), referral.agentId()).update();
    }

    public void prepareDelivery(UUID id, UUID staffId, UUID employerPortal, UUID candidatePortal) {
        jdbc.sql("UPDATE referral SET sent_by = ?, employer_portal_id = ?, candidate_portal_id = ? WHERE id = ?")
                .params(staffId, employerPortal, candidatePortal, id).update();
    }

    public void markSent(UUID id) {
        jdbc.sql("UPDATE referral SET sent_at = coalesce(sent_at, now()) WHERE id = ?").param(id).update();
    }

    public List<Reply> replies(UUID id) {
        return jdbc.sql("SELECT * FROM referral_reply WHERE referral_id = ? ORDER BY recorded_at DESC, id DESC")
                .param(id).query(Reply.class).list();
    }

    public UUID reply(UUID id, Side side, ReplyStatus status, Source source, String note, UUID staffId, Terms terms) {
        UUID replyId = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO referral_reply (id, referral_id, side, status, source, note, recorded_by,
                    start_date, salary, currency, pay_period)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """).params(replyId, id, side.name(), status.name(), source.name(), note, staffId,
                        terms.startDate(), terms.salary(), terms.currency() == null ? null : terms.currency().getCurrencyCode(),
                        terms.payPeriod() == null ? null : terms.payPeriod().name()).update();
        return replyId;
    }

    public Inbound receive(IncomingMail mail) {
        // A general link may cover several cases. A targeted reminder identifies a single case.
        jdbc.sql("""
                INSERT INTO referral_inbound (id, message_id, sender, received_at, body, reference,
                                              multiple_cases, referral_id, side)
                SELECT ?, ?, ?, ?, ?, ?, ?, target.referral_id, target.side
                FROM (SELECT 1) input
                LEFT JOIN (
                    SELECT e.referral_id, p.side
                    FROM referral_email e
                    JOIN referral_portal p ON p.id = e.portal_id
                    JOIN referral r ON r.id = e.referral_id
                    WHERE e.id = ? AND e.status = 'SENT' AND r.sent_at IS NOT NULL
                      AND lower(p.email) = lower(?) AND NOT ?
                      AND (e.kind <> 'CANDIDATE_LINK' OR NOT EXISTS (
                          SELECT FROM referral other WHERE other.candidate_portal_id = p.id
                              AND other.sent_at IS NOT NULL AND other.id <> r.id))
                ) target ON true
                ON CONFLICT (message_id) DO NOTHING
                """).params(UUID.randomUUID(), mail.messageId(), mail.sender(), mail.receivedAt(), mail.body(),
                        mail.reference(), mail.multipleCases(), mail.reference(), mail.sender(), mail.multipleCases()).update();
        return jdbc.sql("SELECT * FROM referral_inbound WHERE message_id = ?")
                .param(mail.messageId()).query(Inbound.class).single();
    }

    public List<Inbound> inbox(String query, Boolean resolved, AdminOrder order, int limit, long offset) {
        return jdbc.sql("""
                SELECT * FROM referral_inbound
                WHERE (:q = '' OR strpos(lower(sender), lower(:q)) > 0 OR message_id = :q)
                  AND (CAST(:resolved AS boolean) IS NULL OR (reply_id IS NOT NULL) = :resolved)
                ORDER BY %s LIMIT :limit OFFSET :offset
                """.formatted(order.sql("received_at", "sender", "id")))
                .param("q", query).param("resolved", resolved).param("limit", limit).param("offset", offset)
                .query(Inbound.class).list();
    }

    public List<Inbound> messages(UUID referralId) {
        return jdbc.sql("SELECT * FROM referral_inbound WHERE referral_id = ? ORDER BY received_at DESC, id")
                .param(referralId).query(Inbound.class).list();
    }

    public boolean resolve(UUID message, UUID referral, Side side, UUID reply) {
        return jdbc.sql("""
                UPDATE referral_inbound SET referral_id = ?, side = ?, reply_id = ?
                WHERE id = ? AND reply_id IS NULL
                """).params(referral, side.name(), reply, message).update() == 1;
    }

    public List<Event> events(UUID id) {
        return jdbc.sql("SELECT * FROM referral_event WHERE referral_id = ? ORDER BY recorded_at DESC, id DESC")
                .param(id).query(Event.class).list();
    }

    public void event(UUID id, String kind, UUID staffId, String note) {
        jdbc.sql("INSERT INTO referral_event (id, referral_id, kind, staff_id, note) VALUES (?, ?, ?, ?, ?)")
                .params(UUID.randomUUID(), id, kind, staffId, note).update();
    }

    public void updateCase(UUID id, UUID staffId, CaseUpdate update) {
        String period = update.payPeriod() == null ? null : update.payPeriod().name();
        jdbc.sql("""
                UPDATE referral SET agent_id = ?, outcome = ?, next_action = ?, confirmation_date = ?, start_date = ?,
                    salary = ?, currency = ?, pay_period = ? WHERE id = ?
                """).params(update.agentId(), update.outcome().name(), update.nextAction(), update.confirmationDate(),
                update.startDate(), update.salary(), update.currency(), period, id).update();
        jdbc.sql("""
                INSERT INTO referral_event (id, referral_id, kind, staff_id, note, outcome, next_action, confirmation_date,
                    start_date, salary, currency, pay_period)
                VALUES (?, ?, 'CASE_UPDATED', ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """).params(UUID.randomUUID(), id, staffId, update.note(), update.outcome().name(), update.nextAction(),
                update.confirmationDate(), update.startDate(), update.salary(), update.currency(), period).update();
    }

    public Portal getOrCreatePortal(Side side, UUID ownerId, String email, String token) {
        return jdbc.sql("""
                INSERT INTO referral_portal (id, side, owner_id, email, token) VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (side, owner_id, email) DO UPDATE SET email = excluded.email
                RETURNING *
                """).params(UUID.randomUUID(), side.name(), ownerId, email, token).query(Portal.class).single();
    }

    public void rotatePortal(UUID id, String token) {
        jdbc.sql("UPDATE referral_portal SET token = ? WHERE id = ?").params(token, id).update();
    }

    public Optional<Portal> portal(String token) {
        return jdbc.sql("SELECT * FROM referral_portal WHERE token = ?").param(token).query(Portal.class).optional();
    }

    public Availability availability(UUID candidateId) {
        return jdbc.sql("SELECT available, availability_confirmed_at FROM candidate WHERE id = ?")
                .param(candidateId).query(Availability.class).single();
    }

    public boolean confirmAvailability(Portal portal, boolean available) {
        return jdbc.sql("""
                UPDATE candidate SET available = ?, availability_confirmed_at = clock_timestamp()
                WHERE id = ? AND EXISTS (
                    SELECT 1 FROM referral r JOIN referral_portal p ON p.id = r.candidate_portal_id
                    WHERE p.id = ? AND p.token = ? AND r.candidate_id = candidate.id AND r.sent_at IS NOT NULL)
                """).params(available, portal.ownerId(), portal.id(), portal.token()).update() == 1;
    }

    public List<PortalCase> portalCases(Portal portal, int limit, long offset) {
        return jdbc.sql("""
                SELECT r.id, r.listing_title, r.employer_name,
                    CASE WHEN :employer THEN r.candidate_name END AS candidate_name,
                    CASE WHEN :employer THEN r.shared_email END AS shared_email,
                    CASE WHEN :employer THEN r.shared_phone END AS shared_phone,
                    CASE WHEN :employer THEN r.shared_summary END AS shared_summary,
                    CASE WHEN :employer THEN r.shared_message END AS shared_message,
                    r.sent_at, reply.status AS reply, :employer AS cv_available, c.available, c.availability_confirmed_at,
                    reply.recorded_at AS replied_at, reply.start_date, reply.salary, reply.currency, reply.pay_period
                FROM referral r JOIN candidate c ON c.id = r.candidate_id
                LEFT JOIN LATERAL (SELECT * FROM referral_reply WHERE referral_id = r.id AND side = :side
                                   ORDER BY recorded_at DESC, id DESC LIMIT 1) reply ON true
                WHERE r.sent_at IS NOT NULL AND :portal = CASE WHEN :employer THEN r.employer_portal_id
                                                               ELSE r.candidate_portal_id END
                ORDER BY r.sent_at DESC, r.id LIMIT :limit OFFSET :offset
                """).param("employer", portal.side() == Side.EMPLOYER).param("side", portal.side().name())
                .param("portal", portal.id()).param("limit", limit).param("offset", offset).query(PortalCase.class).list();
    }

    public List<Delivery> deliveries(UUID id) {
        return jdbc.sql("SELECT * FROM referral_email WHERE referral_id = ? ORDER BY created_at, id")
                .param(id).query(Delivery.class).list();
    }

    public List<Attempt> attempts(UUID id) {
        return jdbc.sql("""
                SELECT attempt.* FROM referral_email_attempt attempt JOIN referral_email email ON email.id = attempt.email_id
                WHERE email.referral_id = ? ORDER BY attempted_at DESC, attempt.id DESC
                """).param(id).query(Attempt.class).list();
    }

    public void queueDueChecks(Instant cutoff) {
        jdbc.sql("""
                INSERT INTO referral_email (id, referral_id, portal_id, kind)
                SELECT gen_random_uuid(), r.id, recipient.portal, recipient.kind
                FROM referral r
                CROSS JOIN LATERAL (VALUES ('CANDIDATE', r.candidate_portal_id, 'CANDIDATE_CHECK'),
                                           ('EMPLOYER', r.employer_portal_id, 'EMPLOYER_CHECK'))
                    AS recipient(side, portal, kind)
                WHERE r.sent_at <= ? AND r.outcome NOT IN ('HIRE_CONFIRMED', 'CLOSED_WITHOUT_PLACEMENT')
                  AND NOT EXISTS (SELECT 1 FROM referral_reply WHERE referral_id = r.id AND side = recipient.side)
                  AND NOT EXISTS (SELECT 1 FROM referral_email WHERE referral_id = r.id AND kind = recipient.kind)
                ORDER BY r.sent_at, r.id, recipient.side LIMIT 100
                ON CONFLICT DO NOTHING
                """).param(Timestamp.from(cutoff)).update();
    }

    public record PendingCheck(UUID id, UUID referralId) {}

    public List<PendingCheck> pendingChecks() {
        return jdbc.sql("""
                SELECT id, referral_id FROM referral_email
                WHERE kind IN ('CANDIDATE_CHECK', 'EMPLOYER_CHECK') AND status = 'PENDING'
                ORDER BY created_at, id LIMIT 100
                """).query(PendingCheck.class).list();
    }

    public boolean hasReply(UUID id, Side side) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM referral_reply WHERE referral_id = ? AND side = ?)")
                .params(id, side.name()).query(Boolean.class).single();
    }

    public UUID queue(UUID id, UUID portalId, EmailKind kind, UUID staffId) {
        UUID emailId = UUID.randomUUID();
        jdbc.sql("INSERT INTO referral_email (id, referral_id, portal_id, kind, requested_by) VALUES (?, ?, ?, ?, ?)")
                .params(emailId, id, portalId, kind.name(), staffId).update();
        return emailId;
    }

    public Optional<UUID> queueFirstCandidateLink(UUID id, UUID portalId, UUID staffId) {
        // Serialize the initial notice across different referrals for the same candidate.
        jdbc.sql("SELECT id FROM referral_portal WHERE id = ? FOR UPDATE").param(portalId).query(UUID.class).single();
        boolean alreadyQueued = jdbc.sql("""
                SELECT EXISTS (SELECT 1 FROM referral_email
                WHERE portal_id = ? AND kind = 'CANDIDATE_LINK' AND status IN ('PENDING', 'SENT'))
                """).param(portalId).query(Boolean.class).single();
        return alreadyQueued ? Optional.empty() : Optional.of(queue(id, portalId, EmailKind.CANDIDATE_LINK, staffId));
    }

    public Optional<Email> lockEmail(UUID id, UUID emailId) {
        return jdbc.sql("""
                SELECT email.id, email.referral_id, email.kind, email.status, portal.email, portal.token
                FROM referral_email email JOIN referral_portal portal ON portal.id = email.portal_id
                WHERE email.id = ? AND email.referral_id = ? FOR UPDATE OF email
                """).params(emailId, id).query(Email.class).optional();
    }

    public void recordAttempt(UUID id, String status, UUID staffId) {
        jdbc.sql("UPDATE referral_email SET status = ? WHERE id = ?").params(status, id).update();
        jdbc.sql("INSERT INTO referral_email_attempt (id, email_id, status, staff_id) VALUES (?, ?, ?, ?)")
                .params(UUID.randomUUID(), id, status, staffId).update();
    }
}
