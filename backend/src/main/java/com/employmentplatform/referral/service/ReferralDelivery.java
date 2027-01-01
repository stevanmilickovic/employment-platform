package com.employmentplatform.referral.service;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.employmentplatform.candidate.service.CandidateLinks;
import com.employmentplatform.employer.repository.EmployerContactRepository;
import com.employmentplatform.employer.repository.EmployerRepository;
import com.employmentplatform.listing.repository.JobListingRepository;
import com.employmentplatform.mail.service.EmailService;
import com.employmentplatform.referral.domain.ReferralRecords.EmailKind;
import com.employmentplatform.referral.domain.ReferralRecords.Outcome;
import com.employmentplatform.referral.domain.ReferralRecords.Side;
import com.employmentplatform.referral.repository.ReferralRepository;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ReferralDelivery {

    private final ReferralRepository referrals;
    private final EmailService emails;
    private final CandidateLinks links;
    private final JobListingRepository listings;
    private final EmployerRepository employers;
    private final EmployerContactRepository contacts;

    public ReferralDelivery(ReferralRepository referrals, EmailService emails, CandidateLinks links,
                            JobListingRepository listings, EmployerRepository employers, EmployerContactRepository contacts) {
        this.referrals = referrals;
        this.emails = emails;
        this.links = links;
        this.listings = listings;
        this.employers = employers;
        this.contacts = contacts;
    }

    @Transactional
    public Optional<UUID> send(UUID referralId, UUID emailId, UUID staffId) {
        var referral = referrals.lock(referralId).orElseThrow(ReferralDelivery::notFound);
        var email = referrals.lockEmail(referralId, emailId).orElseThrow(ReferralDelivery::notFound);
        if (!email.status().equals("PENDING") && !(staffId != null && email.status().equals("FAILED"))) {
            return Optional.empty();
        }
        boolean check = email.kind() == EmailKind.CANDIDATE_CHECK || email.kind() == EmailKind.EMPLOYER_CHECK;
        if (check && (referral.sentAt() == null || referral.outcome() == Outcome.HIRE_CONFIRMED
                || referral.outcome() == Outcome.CLOSED_WITHOUT_PLACEMENT
                || referrals.hasReply(referralId, email.kind() == EmailKind.CANDIDATE_CHECK ? Side.CANDIDATE : Side.EMPLOYER))) {
            referrals.recordAttempt(emailId, "SKIPPED", staffId);
            return Optional.empty();
        }
        if (email.kind() == EmailKind.DOCUMENTS) {
            var listing = listings.findForUpdate(referral.listingId()).orElseThrow(ReferralDelivery::notFound);
            var employer = employers.findForUpdate(referral.employerId()).orElseThrow(ReferralDelivery::notFound);
            var contact = contacts.findByEmployerIdAndId(referral.employerId(), referral.contactId());
            boolean sameAddress = contact.map(c -> c.getEmail() != null && email.email().equalsIgnoreCase(c.getEmail().strip()))
                    .orElse(false);
            if (referral.outcome() == Outcome.CLOSED_WITHOUT_PLACEMENT
                    || !listing.acceptsApplications(Instant.now(), employer.isArchived()) || !sameAddress) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Opening or recipient changed before delivery");
            }
        }
        String subject = switch (email.kind()) {
            case DOCUMENTS -> "Candidate referral / Preporuka kandidata";
            case CANDIDATE_LINK -> "Your referrals / Vaše preporuke";
            case EMPLOYER_CHECK, CANDIDATE_CHECK, EMPLOYER_REMINDER, CANDIDATE_REMINDER -> "Referral follow-up / Praćenje preporuke";
        };
        String prompt = switch (email.kind()) {
            case CANDIDATE_CHECK -> "Has the employer contacted you? / Da li vas je poslodavac kontaktirao?";
            case EMPLOYER_CHECK -> "Have you contacted the candidate? / Da li ste kontaktirali kandidata?";
            default -> "Use this link to view referrals and respond. / Otvorite link za pregled preporuka i odgovor.";
        };
        try {
            emails.send(email.email(), subject + " [STAR " + email.id() + "]", prompt + "\n\n"
                    + links.url("referrals", email.token()) + "\n\nCase / Predmet " + referralId);
        } catch (MailException exception) {
            referrals.recordAttempt(emailId, "FAILED", staffId);
            return Optional.empty();
        }
        referrals.recordAttempt(emailId, "SENT", staffId);
        if (email.kind() == EmailKind.DOCUMENTS) {
            referrals.markSent(referralId);
            return referrals.queueFirstCandidateLink(referralId, referral.candidatePortalId(), staffId);
        }
        return Optional.empty();
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Referral or email not found");
    }
}
