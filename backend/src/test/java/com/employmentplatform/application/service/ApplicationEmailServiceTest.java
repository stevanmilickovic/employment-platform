package com.employmentplatform.application.service;

import java.util.Optional;
import java.util.UUID;

import com.employmentplatform.application.domain.ApplicationRecords.Email;
import com.employmentplatform.application.repository.ApplicationRepository;
import com.employmentplatform.mail.service.EmailService;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ApplicationEmailServiceTest {

    private final ApplicationRepository applications = mock(ApplicationRepository.class);
    private final EmailService email = mock(EmailService.class);
    private final ApplicationEmailService service = new ApplicationEmailService(applications, email);

    @Test
    void givenFailedDelivery_whenRetried_thenStoresSentState() {
        UUID applicationId = UUID.randomUUID();
        Email pending = pending("FAILED");
        when(applications.lockEmail(applicationId, pending.id())).thenReturn(Optional.of(pending));

        service.send(applicationId, pending.id());

        verify(applications).finishEmail(pending.id(), "SENT");
    }

    @Test
    void givenSmtpFailure_whenSending_thenLeavesEmailRetryable() {
        UUID applicationId = UUID.randomUUID();
        Email pending = pending("PENDING");
        when(applications.lockEmail(applicationId, pending.id())).thenReturn(Optional.of(pending));
        doThrow(new MailSendException("Unavailable")).when(email).send(pending.recipient(), pending.subject(), pending.body());

        service.send(applicationId, pending.id());

        verify(applications).finishEmail(pending.id(), "FAILED");
    }

    @Test
    void givenSentEmail_whenRetried_thenDoesNotSendAgain() {
        UUID applicationId = UUID.randomUUID();
        Email pending = pending("SENT");
        when(applications.lockEmail(applicationId, pending.id())).thenReturn(Optional.of(pending));

        service.send(applicationId, pending.id());

        verifyNoInteractions(email);
    }

    private static Email pending(String status) {
        return new Email(UUID.randomUUID(), "candidate@example.org", "Receipt", "Application received", status);
    }
}
