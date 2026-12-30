package com.employmentplatform.referral.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.employmentplatform.listing.domain.PayPeriod;

public final class ReferralRecords {

    private ReferralRecords() {
    }

    public enum Side { CANDIDATE, EMPLOYER }

    public enum ReplyStatus { NO_CONTACT, CONTACT_MADE, IN_NEGOTIATION, HIRED, NOT_PROCEEDING }

    public enum Source { PORTAL, EMAIL, PHONE, OTHER }

    public enum Outcome { OPEN, FOLLOW_UP_NEEDED, IN_NEGOTIATION, HIRE_CONFIRMED, CLOSED_WITHOUT_PLACEMENT }

    public enum ReplyComparison {
        AWAITING_BOTH, AWAITING_CANDIDATE, AWAITING_EMPLOYER, AGREE, DISAGREE;

        public static ReplyComparison compare(ReplyStatus candidate, ReplyStatus employer) {
            if (candidate == null) {
                return employer == null ? AWAITING_BOTH : AWAITING_CANDIDATE;
            }
            if (employer == null) {
                return AWAITING_EMPLOYER;
            }
            return candidate == employer ? AGREE : DISAGREE;
        }
    }

    public enum EmailKind { DOCUMENTS, CANDIDATE_LINK, EMPLOYER_REMINDER, CANDIDATE_REMINDER }

    public record Draft(UUID id, UUID candidateId, UUID applicationId, UUID listingId, UUID employerId, UUID contactId,
                        String candidateName, String listingTitle, String employerName, String recipientName,
                        String candidateEmail, String recipientEmail, String sharedEmail, String sharedPhone,
                        String sharedSummary, String sharedMessage, UUID agentId) {
    }

    public record Case(UUID id, UUID candidateId, UUID applicationId, UUID listingId, UUID employerId, UUID contactId,
                       String candidateName, String listingTitle, String employerName, String recipientName,
                       String candidateEmail, String recipientEmail, String sharedEmail, String sharedPhone,
                       String sharedSummary, String sharedMessage, UUID agentId, UUID sentBy, OffsetDateTime createdAt, OffsetDateTime sentAt,
                       UUID employerPortalId, UUID candidatePortalId, Outcome outcome, String nextAction,
                       LocalDate confirmationDate, LocalDate startDate, BigDecimal salary, String currency,
                       PayPeriod payPeriod) {
    }

    public record QueueRow(UUID id, UUID candidateId, String candidateName, UUID employerId, String employerName,
                           UUID listingId, String listingTitle, UUID agentId, Outcome outcome, OffsetDateTime sentAt,
                           String nextAction, ReplyStatus candidateReply, ReplyStatus employerReply,
                           String deliveryStatus, boolean needsAttention) {
        public ReplyComparison comparison() {
            return ReplyComparison.compare(candidateReply, employerReply);
        }
    }

    public record QueueItem(QueueRow referral, ReplyComparison comparison) {
    }

    public record QueuePage(List<QueueItem> content, boolean hasNext) {
    }

    public record Reply(UUID id, Side side, ReplyStatus status, Source source, String note, UUID recordedBy,
                        OffsetDateTime recordedAt) {
    }

    public record Event(UUID id, String kind, UUID staffId, String note, Outcome outcome, String nextAction,
                        LocalDate confirmationDate, LocalDate startDate, BigDecimal salary, String currency,
                        PayPeriod payPeriod, OffsetDateTime recordedAt) {
    }

    public record Delivery(UUID id, EmailKind kind, String status, UUID requestedBy, OffsetDateTime createdAt) {
    }

    public record Attempt(UUID id, UUID emailId, String status, UUID staffId, OffsetDateTime attemptedAt) {
    }

    public record Detail(Case referral, ReplyComparison comparison, List<Reply> replies, List<Event> timeline,
                         List<Delivery> deliveries, List<Attempt> attempts) {
    }

    public record Portal(UUID id, Side side, UUID ownerId, String email, String token) {
    }

    public record PortalCase(UUID id, String listingTitle, String employerName, String candidateName, String sharedEmail,
                             String sharedPhone, String sharedSummary, String sharedMessage, OffsetDateTime sentAt, ReplyStatus reply,
                             boolean cvAvailable) {
    }

    public record Email(UUID id, UUID referralId, EmailKind kind, String status, String email, String token) {
    }

    public record CaseUpdate(UUID agentId, Outcome outcome, String nextAction, String note, LocalDate confirmationDate,
                             LocalDate startDate, BigDecimal salary, String currency, PayPeriod payPeriod) {
    }
}
