package com.employmentplatform.candidate.service;

import java.util.Optional;
import java.util.UUID;

import com.employmentplatform.application.repository.ApplicationRepository;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Form;
import com.employmentplatform.candidate.repository.QuestionnaireRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class QuestionnaireInvitationTest {
    @Test
    void cannotResendAFormAwaitingReview() {
        var repository = mock(QuestionnaireRepository.class);
        var applications = mock(ApplicationRepository.class);
        var service = new QuestionnaireService(repository, null, applications, null, null, null, null);
        var candidate = UUID.randomUUID();
        var application = UUID.randomUUID();
        when(repository.lockCandidate(candidate)).thenReturn(Optional.of(candidate));
        when(repository.latestApprovedApplication(candidate)).thenReturn(Optional.of(application));
        when(repository.activeForm(candidate)).thenReturn(Optional.of(
                new Form(UUID.randomUUID(), candidate, application, "SUBMITTED", null, null, null, null, null)));

        assertThrows(ResponseStatusException.class, () -> service.invite(candidate, null, true));
        verifyNoInteractions(applications);
    }
}
