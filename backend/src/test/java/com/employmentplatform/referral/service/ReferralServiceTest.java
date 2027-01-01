package com.employmentplatform.referral.service;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import com.employmentplatform.account.domain.UserAccount;
import com.employmentplatform.account.repository.UserAccountRepository;
import com.employmentplatform.application.repository.ApplicationRepository;
import com.employmentplatform.candidate.service.CandidateLinks;
import com.employmentplatform.employer.domain.Employer;
import com.employmentplatform.employer.domain.EmployerContact;
import com.employmentplatform.employer.repository.EmployerContactRepository;
import com.employmentplatform.employer.repository.EmployerRepository;
import com.employmentplatform.listing.domain.JobListing;
import com.employmentplatform.listing.domain.PayPeriod;
import com.employmentplatform.listing.repository.JobListingRepository;
import com.employmentplatform.mail.service.EmailService;
import com.employmentplatform.referral.domain.ReferralRecords.Case;
import com.employmentplatform.referral.domain.ReferralRecords.Email;
import com.employmentplatform.referral.domain.ReferralRecords.EmailKind;
import com.employmentplatform.referral.domain.ReferralRecords.Outcome;
import com.employmentplatform.referral.domain.ReferralRecords.Portal;
import com.employmentplatform.referral.domain.ReferralRecords.Reply;
import com.employmentplatform.referral.domain.ReferralRecords.ReplyComparison;
import com.employmentplatform.referral.domain.ReferralRecords.ReplyStatus;
import com.employmentplatform.referral.domain.ReferralRecords.Side;
import com.employmentplatform.referral.domain.ReferralRecords.Source;
import com.employmentplatform.referral.domain.ReferralRecords.Terms;
import com.employmentplatform.referral.repository.ReferralRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailSendException;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ReferralServiceTest {

    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final ApplicationRepository applications = mock(ApplicationRepository.class);
    private final ReferralRepository repository = mock(ReferralRepository.class);
    private final ReferralService service = new ReferralService(repository, applications, mock(JobListingRepository.class),
            mock(EmployerRepository.class), mock(EmployerContactRepository.class),
            accounts, mock(CandidateLinks.class));

    @Test
    void givenDifferentPartyReports_whenComparing_thenShowsDisagreement() {
        assertThat(ReplyComparison.compare(ReplyStatus.NO_CONTACT, ReplyStatus.CONTACT_MADE))
                .isEqualTo(ReplyComparison.DISAGREE);
    }

    @Test
    void givenMissingCandidateReply_whenComparing_thenKeepsItSeparateFromNoContact() {
        assertThat(ReplyComparison.compare(null, ReplyStatus.NO_CONTACT))
                .isEqualTo(ReplyComparison.AWAITING_CANDIDATE);
    }

    @Test
    void givenContactFromAnotherReferral_whenDownloadingCv_thenDeniesAccess() {
        Case referral = sentCase();
        Portal anotherContact = new Portal(UUID.randomUUID(), Side.EMPLOYER, UUID.randomUUID(), "other@example.org", "other");
        when(repository.portal("other")).thenReturn(Optional.of(anotherContact));
        when(repository.find(referral.id())).thenReturn(Optional.of(referral));

        assertThatExceptionOfType(ResponseStatusException.class).isThrownBy(() -> service.portalCv("other", referral.id()))
                .matches(exception -> exception.getStatusCode() == HttpStatus.NOT_FOUND);
        verifyNoInteractions(applications);
    }

    @Test
    void givenCandidateLink_whenDownloadingEmployerPackage_thenDeniesAccess() {
        Case referral = sentCase();
        Portal candidate = new Portal(referral.candidatePortalId(), Side.CANDIDATE, referral.candidateId(),
                referral.candidateEmail(), "candidate");
        when(repository.portal("candidate")).thenReturn(Optional.of(candidate));
        when(repository.find(referral.id())).thenReturn(Optional.of(referral));

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.portalCv("candidate", referral.id()))
                .matches(exception -> exception.getStatusCode() == HttpStatus.NOT_FOUND);
        verifyNoInteractions(applications);
    }

    @Test
    void retryingMixedDeliveriesSkipsTheSuccessfulRecipients() {
        var mail = mock(EmailService.class);
        var listings = mock(JobListingRepository.class);
        var employers = mock(EmployerRepository.class);
        var contacts = mock(EmployerContactRepository.class);
        var delivery = new ReferralDelivery(repository, mail, new CandidateLinks("http://localhost"),
                listings, employers, contacts);
        UUID staff = UUID.randomUUID();
        for (int index = 0; index < 3; index++) {
            var referral = sentCase();
            var emailId = UUID.randomUUID();
            var listing = mock(JobListing.class);
            var address = "contact" + index + "@example.invalid";
            when(repository.lock(referral.id())).thenReturn(Optional.of(referral));
            when(listings.findForUpdate(referral.listingId())).thenReturn(Optional.of(listing));
            when(listing.acceptsApplications(any(), eq(false))).thenReturn(true);
            when(employers.findForUpdate(referral.employerId())).thenReturn(Optional.of(mock(Employer.class)));
            when(contacts.findByEmployerIdAndId(referral.employerId(), referral.contactId()))
                    .thenReturn(Optional.of(new EmployerContact(referral.employerId(), "Demo", address, null)));
            boolean failed = index == 1;
            if (failed) {
                doThrow(new MailSendException("temporary")).doNothing().when(mail).send(eq(address), contains(emailId.toString()), contains(referral.id().toString()));
            }
            when(repository.lockEmail(referral.id(), emailId))
                    .thenReturn(Optional.of(new Email(emailId, referral.id(), EmailKind.DOCUMENTS, "PENDING", address, "token")))
                    .thenReturn(Optional.of(new Email(emailId, referral.id(), EmailKind.DOCUMENTS, failed ? "FAILED" : "SENT", address, "token")));
            delivery.send(referral.id(), emailId, staff);
            delivery.send(referral.id(), emailId, staff);
            verify(mail, times(failed ? 2 : 1)).send(eq(address), contains(emailId.toString()), contains(referral.id().toString()));
            verify(repository).markSent(referral.id());
            if (failed) verify(repository).recordAttempt(emailId, "FAILED", staff);
        }
    }

    @Test
    void hiringReportsCompareKnownPayAndAllowMissingTerms() {
        Reply first = hired(Side.CANDIDATE, BigDecimal.TEN);
        assertThat(ReplyComparison.reports(first, hired(Side.EMPLOYER, BigDecimal.ONE))).isEqualTo(ReplyComparison.DISAGREE);
        assertThat(ReplyComparison.reports(first, hired(Side.EMPLOYER, null))).isEqualTo(ReplyComparison.AGREE);
    }

    private static Reply hired(Side side, BigDecimal salary) {
        return new Reply(UUID.randomUUID(), side, ReplyStatus.HIRED, Source.PORTAL, null, null,
                OffsetDateTime.now(), null, salary, salary == null ? null : "EUR", salary == null ? null : PayPeriod.HOURLY);
    }

    @Test
    void portalRejectsIncompletePayAndTermsForNonHires() {
        Case referral = sentCase();
        Portal portal = new Portal(referral.candidatePortalId(), Side.CANDIDATE, referral.candidateId(), "a@example.org", "key");
        when(repository.portal("key")).thenReturn(Optional.of(portal));
        when(repository.lock(referral.id())).thenReturn(Optional.of(referral));
        for (ReplyStatus status : new ReplyStatus[]{ReplyStatus.HIRED, ReplyStatus.NO_CONTACT}) {
            assertThatExceptionOfType(ResponseStatusException.class).isThrownBy(() ->
                    service.portalReply("key", referral.id(), status, null, new Terms(null, BigDecimal.ONE, null, null)))
                    .matches(error -> error.getStatusCode() == HttpStatus.BAD_REQUEST);
        }
    }

    @Test
    void staffConfirmationLinksAnEmailReplyAndRejectsAnAlreadyProcessedMessage() {
        Case referral = sentCase();
        UUID message = UUID.randomUUID();
        UUID reply = UUID.randomUUID();
        UUID staff = UUID.randomUUID();
        UserAccount account = mock(UserAccount.class);
        when(account.isEnabled()).thenReturn(true);
        when(account.getId()).thenReturn(staff);
        when(accounts.findByEmail("admin")).thenReturn(Optional.of(account));
        when(repository.lock(referral.id())).thenReturn(Optional.of(referral));
        when(repository.reply(referral.id(), Side.EMPLOYER, ReplyStatus.CONTACT_MADE, Source.EMAIL, null, staff,
                new Terms(null, null, null, null))).thenReturn(reply);
        when(repository.resolve(message, referral.id(), Side.EMPLOYER, reply)).thenReturn(true, false);

        service.resolve(message, referral.id(), Side.EMPLOYER, ReplyStatus.CONTACT_MADE, null, null, "admin");
        assertThatExceptionOfType(ResponseStatusException.class).isThrownBy(() ->
                service.resolve(message, referral.id(), Side.EMPLOYER, ReplyStatus.CONTACT_MADE, null, null, "admin"))
                .matches(error -> error.getStatusCode() == HttpStatus.CONFLICT);
        verify(repository, never()).updateCase(any(), any(), any());
    }

    @Test
    void checksSkipAnEarlyReplyAndOnlyStaffCanRetryAFailure() {
        var mail = mock(EmailService.class);
        var delivery = new ReferralDelivery(repository, mail, new CandidateLinks("http://localhost"),
                mock(JobListingRepository.class), mock(EmployerRepository.class), mock(EmployerContactRepository.class));
        var referral = sentCase();
        var id = referral.id();
        var candidate = UUID.randomUUID();
        var employer = UUID.randomUUID();
        when(repository.lock(id)).thenReturn(Optional.of(referral));
        when(repository.hasReply(id, Side.CANDIDATE)).thenReturn(true);
        when(repository.lockEmail(id, candidate)).thenReturn(Optional.of(new Email(candidate, id,
                EmailKind.CANDIDATE_CHECK, "PENDING", referral.candidateEmail(), "private")));
        when(repository.lockEmail(id, employer))
                .thenReturn(Optional.of(new Email(employer, id, EmailKind.EMPLOYER_CHECK, "PENDING", referral.recipientEmail(), "link")))
                .thenReturn(Optional.of(new Email(employer, id, EmailKind.EMPLOYER_CHECK, "FAILED", referral.recipientEmail(), "link")));
        doThrow(new MailSendException("offline")).doNothing().when(mail).send(any(), any(), any());

        delivery.send(id, candidate, null);
        verify(repository).recordAttempt(candidate, "SKIPPED", null);
        verifyNoInteractions(mail);
        delivery.send(id, employer, null);
        verify(repository).recordAttempt(employer, "FAILED", null);
        delivery.send(id, employer, null);
        delivery.send(id, employer, referral.agentId());
        verify(mail, times(2)).send(eq(referral.recipientEmail()), any(), contains("referrals#token=link"));
        verify(repository).recordAttempt(employer, "SENT", referral.agentId());
    }

    @Test
    void cancelsQueuedCheckWhenStaffCloseTheCase() {
        var referral = sentCase(Outcome.HIRE_CONFIRMED);
        UUID checkId = UUID.randomUUID();
        when(repository.lock(referral.id())).thenReturn(Optional.of(referral));
        when(repository.lockEmail(referral.id(), checkId)).thenReturn(Optional.of(new Email(
                checkId, referral.id(), EmailKind.EMPLOYER_CHECK, "PENDING", "staff@example.org", "link")));
        new ReferralDelivery(repository, null, null, null, null, null).send(referral.id(), checkId, null);
        verify(repository).recordAttempt(checkId, "SKIPPED", null);
    }

    @Test
    void onlyACandidateWithASentReferralCanReconfirmAvailability() {
        var candidate = new Portal(UUID.randomUUID(), Side.CANDIDATE, UUID.randomUUID(), "a@example.org", "key");
        var employer = new Portal(UUID.randomUUID(), Side.EMPLOYER, UUID.randomUUID(), "b@example.org", "other");
        when(repository.portal("key")).thenReturn(Optional.of(candidate));
        when(repository.portal("other")).thenReturn(Optional.of(employer));
        when(repository.confirmAvailability(candidate, true)).thenReturn(true, true, false);

        service.confirmAvailability("key", true);
        service.confirmAvailability("key", true);
        verify(repository, times(2)).confirmAvailability(candidate, true);
        assertThatExceptionOfType(ResponseStatusException.class).isThrownBy(() -> service.confirmAvailability("key", true));
        assertThatExceptionOfType(ResponseStatusException.class).isThrownBy(() -> service.confirmAvailability("other", false));
        verify(repository, never()).confirmAvailability(eq(employer), anyBoolean());
    }

    private static Case sentCase() {
        return sentCase(Outcome.OPEN);
    }

    private static Case sentCase(Outcome outcome) {
        OffsetDateTime now = OffsetDateTime.now();
        return new Case(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), "Example Candidate", "Cook", "Example Hotel", "Hiring Desk",
                "candidate@example.org", "employer@example.org", null, null, null, null, UUID.randomUUID(), UUID.randomUUID(),
                now, now, UUID.randomUUID(), UUID.randomUUID(), outcome, null, null, null, null, null, null);
    }
}
