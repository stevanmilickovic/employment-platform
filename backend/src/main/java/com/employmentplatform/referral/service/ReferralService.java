package com.employmentplatform.referral.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.employmentplatform.account.repository.UserAccountRepository;
import com.employmentplatform.application.domain.ApplicationRecords.Cv;
import com.employmentplatform.application.domain.ApplicationStatus;
import com.employmentplatform.application.repository.ApplicationRepository;
import com.employmentplatform.candidate.service.CandidateLinks;
import com.employmentplatform.employer.domain.Employer;
import com.employmentplatform.employer.domain.EmployerContact;
import com.employmentplatform.employer.repository.EmployerContactRepository;
import com.employmentplatform.employer.repository.EmployerRepository;
import com.employmentplatform.listing.domain.JobListing;
import com.employmentplatform.listing.repository.JobListingRepository;
import com.employmentplatform.referral.domain.ReferralRecords.Case;
import com.employmentplatform.referral.domain.ReferralRecords.CaseUpdate;
import com.employmentplatform.referral.domain.ReferralRecords.Detail;
import com.employmentplatform.referral.domain.ReferralRecords.Draft;
import com.employmentplatform.referral.domain.ReferralRecords.EmailKind;
import com.employmentplatform.referral.domain.ReferralRecords.Inbound;
import com.employmentplatform.referral.domain.ReferralRecords.Inbox;
import com.employmentplatform.referral.domain.ReferralRecords.IncomingMail;
import com.employmentplatform.referral.domain.ReferralRecords.Outcome;
import com.employmentplatform.referral.domain.ReferralRecords.Portal;
import com.employmentplatform.referral.domain.ReferralRecords.PortalPage;
import com.employmentplatform.referral.domain.ReferralRecords.QueueItem;
import com.employmentplatform.referral.domain.ReferralRecords.QueuePage;
import com.employmentplatform.referral.domain.ReferralRecords.QueueRow;
import com.employmentplatform.referral.domain.ReferralRecords.Reply;
import com.employmentplatform.referral.domain.ReferralRecords.ReplyComparison;
import com.employmentplatform.referral.domain.ReferralRecords.ReplyStatus;
import com.employmentplatform.referral.domain.ReferralRecords.Side;
import com.employmentplatform.referral.domain.ReferralRecords.Source;
import com.employmentplatform.referral.domain.ReferralRecords.Terms;
import com.employmentplatform.referral.repository.ReferralRepository;
import com.employmentplatform.shared.AdminOrder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class ReferralService {

    private final ReferralRepository referrals;
    private final ApplicationRepository applications;
    private final JobListingRepository listings;
    private final EmployerRepository employers;
    private final EmployerContactRepository contacts;
    private final UserAccountRepository accounts;
    private final CandidateLinks links;

    public ReferralService(ReferralRepository referrals, ApplicationRepository applications, JobListingRepository listings,
                           EmployerRepository employers, EmployerContactRepository contacts, UserAccountRepository accounts,
                           CandidateLinks links) {
        this.referrals = referrals;
        this.applications = applications;
        this.listings = listings;
        this.employers = employers;
        this.contacts = contacts;
        this.accounts = accounts;
        this.links = links;
    }

    public QueuePage search(String query, UUID agentId, UUID employerId, UUID candidateId, Outcome outcome, Boolean attention,
                            String delivery, AdminOrder sort, int page, int size) {
        List<QueueRow> rows = referrals.search(query.strip(), agentId, employerId, candidateId, outcome, attention, delivery, sort,
                size + 1, (long) page * size);
        return new QueuePage(rows.stream().limit(size).map(row -> new QueueItem(row.id(), row, row.comparison())).toList(), rows.size() > size);
    }

    public Detail get(UUID id) {
        Case referral = referrals.find(id).orElseThrow(ReferralService::notFound);
        List<Reply> replies = referrals.replies(id);
        return new Detail(referral, ReplyComparison.reports(latest(replies, Side.CANDIDATE), latest(replies, Side.EMPLOYER)),
                replies, referrals.events(id), referrals.deliveries(id), referrals.attempts(id), referrals.messages(id),
                referrals.availability(referral.candidateId()));
    }

    @Transactional
    public UUID prepare(UUID applicationId, UUID listingId, UUID contactId, UUID agentId, boolean shareEmail,
                        boolean sharePhone, String summary, boolean allowRepeat, boolean shareMessage, UUID requestId, String username) {
        var application = applications.find(applicationId).orElseThrow(ReferralService::notFound);
        if (application.status() != ApplicationStatus.APPROVED || application.candidateId() == null) {
            throw conflict("An approved, linked application is required");
        }
        JobListing listing = listings.findForUpdate(listingId).orElseThrow(ReferralService::notFound);
        // A repeated preparation after a lost response must resolve to the saved preview.
        if (requestId != null) {
            var existing = referrals.find(requestId);
            if (existing.isPresent()) {
                Case saved = existing.get();
                if (!saved.applicationId().equals(applicationId) || !saved.listingId().equals(listingId)) {
                    throw conflict("Request already used for a different referral");
                }
                return saved.id();
            }
        }
        Employer employer = employers.findForUpdate(listing.getEmployer().getId()).orElseThrow(ReferralService::notFound);
        requireOpenListing(listing, employer);
        UUID selectedContact = contactId == null ? employer.getDefaultContactId() : contactId;
        if (selectedContact == null) {
            throw conflict("Choose an employer contact with an email address");
        }
        EmployerContact contact = contact(employer.getId(), selectedContact);
        if (!allowRepeat && referrals.alreadyReferred(application.candidateId(), listingId)) {
            throw conflict("A referral already exists for this candidate and opening");
        }
        UUID staffId = staff(username);
        UUID assigned = agentId == null ? staffId : enabledAgent(agentId);
        UUID id = requestId == null ? UUID.randomUUID() : requestId;
        referrals.create(new Draft(id, application.candidateId(), applicationId, listingId, employer.getId(),
                contact.getId(), application.name(), listing.getDetails().title(), employer.getName(), contact.getName(),
                application.email(), contact.getEmail().strip().toLowerCase(Locale.ROOT),
                shareEmail ? application.email() : null, sharePhone ? application.phone() : null, optional(summary),
                shareMessage ? application.coverMessage() : null, assigned));
        referrals.event(id, "PREPARED", staffId, allowRepeat ? "Repeat referral explicitly allowed" : null);
        return id;
    }

    @Transactional
    public UUID confirm(UUID id, String username) {
        Case referral = lock(id);
        if (referral.sentAt() == null && referral.outcome() == Outcome.CLOSED_WITHOUT_PLACEMENT) {
            throw conflict("Referral draft is closed");
        }
        var existing = referrals.deliveries(id).stream().filter(delivery -> delivery.kind() == EmailKind.DOCUMENTS).findFirst();
        if (existing.isPresent()) {
            return existing.get().id();
        }
        JobListing listing = listings.findForUpdate(referral.listingId()).orElseThrow(ReferralService::notFound);
        Employer employer = employers.findForUpdate(referral.employerId()).orElseThrow(ReferralService::notFound);
        requireOpenListing(listing, employer);
        EmployerContact current = contact(employer.getId(), referral.contactId());
        if (!referral.recipientEmail().equalsIgnoreCase(current.getEmail().strip())) {
            throw conflict("Employer contact email changed. Prepare a new referral.");
        }
        UUID staffId = staff(username);
        Portal employerPortal = referrals.getOrCreatePortal(Side.EMPLOYER, referral.contactId(), referral.recipientEmail(), links.token());
        Portal candidatePortal = referrals.getOrCreatePortal(Side.CANDIDATE, referral.candidateId(), referral.candidateEmail(), links.token());
        referrals.prepareDelivery(id, staffId, employerPortal.id(), candidatePortal.id());
        referrals.event(id, "SEND_CONFIRMED", staffId, null);
        return referrals.queue(id, employerPortal.id(), EmailKind.DOCUMENTS, staffId);
    }

    @Transactional
    public UUID reminder(UUID id, Side side, String username) {
        Case referral = lock(id);
        requireSent(referral);
        if (referral.outcome() == Outcome.HIRE_CONFIRMED || referral.outcome() == Outcome.CLOSED_WITHOUT_PLACEMENT) {
            throw conflict("Referral has a final outcome");
        }
        UUID staffId = staff(username);
        return side == Side.EMPLOYER
                ? referrals.queue(id, referral.employerPortalId(), EmailKind.EMPLOYER_REMINDER, staffId)
                : referrals.queue(id, referral.candidatePortalId(), EmailKind.CANDIDATE_REMINDER, staffId);
    }

    @Transactional
    public UUID replaceLink(UUID id, Side side, String username) {
        Case referral = lock(id);
        requireSent(referral);
        UUID staffId = staff(username);
        UUID portalId = side == Side.EMPLOYER ? referral.employerPortalId() : referral.candidatePortalId();
        referrals.rotatePortal(portalId, links.token());
        referrals.event(id, "PORTAL_LINK_REPLACED", staffId, side.name());
        return referrals.queue(id, portalId,
                side == Side.EMPLOYER ? EmailKind.EMPLOYER_REMINDER : EmailKind.CANDIDATE_REMINDER, staffId);
    }

    @Transactional
    public UUID recordReply(UUID id, Side side, ReplyStatus status, Source source, String note, Terms terms, String username) {
        if (source == Source.PORTAL) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose the source of the reply");
        }
        requireSent(lock(id));
        return referrals.reply(id, side, status, source, optional(note), staff(username), validateTerms(status, terms));
    }

    @Transactional
    public Inbound receive(IncomingMail mail) {
        return referrals.receive(mail);
    }

    public Inbox inbox(String query, Boolean resolved, AdminOrder order, int page, int size) {
        var messages = referrals.inbox(query.strip(), resolved, order, size + 1, (long) page * size);
        return new Inbox(messages.stream().limit(size).toList(), messages.size() > size);
    }

    @Transactional
    public void resolve(UUID message, UUID referral, Side side, ReplyStatus status, String note, Terms terms, String username) {
        UUID reply = recordReply(referral, side, status, Source.EMAIL, note, terms, username);
        // A concurrent confirmation must roll back its reply along with the failed assignment.
        if (!referrals.resolve(message, referral, side, reply)) {
            throw conflict("Message unavailable or already assigned");
        }
    }

    @Transactional
    public void update(UUID id, CaseUpdate update, String username) {
        Case referral = lock(id);
        if (referral.sentAt() == null && update.outcome() != Outcome.OPEN && update.outcome() != Outcome.CLOSED_WITHOUT_PLACEMENT) {
            throw conflict("Send the referral before recording an outcome");
        }
        boolean hired = update.outcome() == Outcome.HIRE_CONFIRMED;
        boolean salaryTerms = update.salary() != null || update.currency() != null || update.payPeriod() != null;
        if (salaryTerms && (update.salary() == null || update.currency() == null || update.payPeriod() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide salary, currency, and pay period together");
        }
        if (!hired && (salaryTerms || update.confirmationDate() != null || update.startDate() != null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Hiring terms require a confirmed hire");
        }
        LocalDate confirmed = update.confirmationDate();
        if (hired && confirmed == null) {
            confirmed = referral.confirmationDate() == null ? LocalDate.now(ZoneOffset.UTC) : referral.confirmationDate();
        }
        referrals.updateCase(id, staff(username), new CaseUpdate(enabledAgent(update.agentId()), update.outcome(),
                optional(update.nextAction()), optional(update.note()), confirmed, update.startDate(), update.salary(),
                update.currency(), update.payPeriod()));
    }

    @Transactional
    public void note(UUID id, String note, String username) {
        lock(id);
        referrals.event(id, "NOTE", staff(username), note.strip());
    }

    public PortalPage portalCases(String token, int limit, long offset) {
        Portal recipient = portal(token);
        var cases = referrals.portalCases(recipient, limit + 1, offset);
        return new PortalPage(recipient.side(), cases.stream().limit(limit).toList(), cases.size() > limit);
    }

    @Transactional
    public void confirmAvailability(String token, boolean available) {
        Portal recipient = portal(token);
        if (recipient.side() != Side.CANDIDATE || !referrals.confirmAvailability(recipient, available)) {
            throw notFound();
        }
    }

    @Transactional
    public void portalReply(String token, UUID id, ReplyStatus status, String note, Terms terms) {
        Portal portal = portal(token);
        Case referral = lock(id);
        requirePortalCase(portal, referral);
        referrals.reply(id, portal.side(), status, Source.PORTAL, optional(note), null, validateTerms(status, terms));
    }

    private static Terms validateTerms(ReplyStatus status, Terms terms) {
        if (terms == null) {
            return new Terms(null, null, null, null);
        }
        if (status != ReplyStatus.HIRED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only hired replies accept terms");
        }
        boolean anyPay = terms.salary() != null || terms.currency() != null || terms.payPeriod() != null;
        if (anyPay && (terms.salary() == null || terms.currency() == null || terms.payPeriod() == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide salary, currency and pay period together");
        }
        return terms;
    }

    public Cv portalCv(String token, UUID id) {
        Portal portal = portal(token);
        Case referral = referrals.find(id).orElseThrow(ReferralService::notFound);
        requirePortalCase(portal, referral);
        if (portal.side() != Side.EMPLOYER) {
            throw notFound();
        }
        return applications.findCv(referral.applicationId()).orElseThrow(ReferralService::notFound);
    }

    public UUID staff(String username) {
        return accounts.findByEmail(username).filter(account -> account.isEnabled())
                .orElseThrow(ReferralService::notFound).getId();
    }

    private UUID enabledAgent(UUID id) {
        return accounts.findById(id).filter(account -> account.isEnabled())
                .orElseThrow(ReferralService::notFound).getId();
    }

    private EmployerContact contact(UUID employerId, UUID contactId) {
        return contacts.findByEmployerIdAndId(employerId, contactId).filter(contact -> StringUtils.hasText(contact.getEmail()))
                .orElseThrow(() -> conflict("Choose an employer contact with an email address"));
    }

    private Case lock(UUID id) {
        return referrals.lock(id).orElseThrow(ReferralService::notFound);
    }

    private Portal portal(String token) {
        return referrals.portal(token).orElseThrow(ReferralService::notFound);
    }

    private static void requirePortalCase(Portal portal, Case referral) {
        UUID expected = portal.side() == Side.EMPLOYER ? referral.employerPortalId() : referral.candidatePortalId();
        if (referral.sentAt() == null || !portal.id().equals(expected)) {
            throw notFound();
        }
    }

    private static void requireSent(Case referral) {
        if (referral.sentAt() == null) {
            throw conflict("Send the referral first");
        }
    }

    private static void requireOpenListing(JobListing listing, Employer employer) {
        if (!listing.acceptsApplications(Instant.now(), employer.isArchived())) {
            throw conflict("This opening is not available for referral");
        }
    }

    private static Reply latest(List<Reply> replies, Side side) {
        return replies.stream().filter(reply -> reply.side() == side).findFirst().orElse(null);
    }

    private static String optional(String value) {
        return StringUtils.hasText(value) ? value.strip() : null;
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Referral or associated record not found");
    }
}
