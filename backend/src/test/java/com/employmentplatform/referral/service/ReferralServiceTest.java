package com.employmentplatform.referral.service;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import com.employmentplatform.account.repository.UserAccountRepository;
import com.employmentplatform.application.repository.ApplicationRepository;
import com.employmentplatform.candidate.service.CandidateLinks;
import com.employmentplatform.employer.repository.EmployerContactRepository;
import com.employmentplatform.employer.repository.EmployerRepository;
import com.employmentplatform.listing.repository.JobListingRepository;
import com.employmentplatform.referral.domain.ReferralRecords.Case;
import com.employmentplatform.referral.domain.ReferralRecords.Outcome;
import com.employmentplatform.referral.domain.ReferralRecords.Portal;
import com.employmentplatform.referral.domain.ReferralRecords.ReplyComparison;
import com.employmentplatform.referral.domain.ReferralRecords.ReplyStatus;
import com.employmentplatform.referral.domain.ReferralRecords.Side;
import com.employmentplatform.referral.repository.ReferralRepository;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ReferralServiceTest {

    private final ApplicationRepository applications = mock(ApplicationRepository.class);
    private final ReferralRepository repository = mock(ReferralRepository.class);
    private final ReferralService service = new ReferralService(repository, applications, mock(JobListingRepository.class),
            mock(EmployerRepository.class), mock(EmployerContactRepository.class),
            mock(UserAccountRepository.class), mock(CandidateLinks.class));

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

    private static Case sentCase() {
        OffsetDateTime now = OffsetDateTime.now();
        return new Case(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), "Example Candidate", "Cook", "Example Hotel", "Hiring Desk",
                "candidate@example.org", "employer@example.org", null, null, null, UUID.randomUUID(), UUID.randomUUID(),
                now, now, UUID.randomUUID(), UUID.randomUUID(), Outcome.OPEN, null, null, null, null, null, null);
    }
}
