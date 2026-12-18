package com.employmentplatform.application.service;

import java.util.UUID;

import com.employmentplatform.application.domain.ApplicationRecords.Email;
import com.employmentplatform.application.repository.ApplicationRepository;
import com.employmentplatform.mail.service.EmailService;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ApplicationEmailService {

    private final ApplicationRepository applications;
    private final EmailService emailService;

    public ApplicationEmailService(ApplicationRepository applications, EmailService emailService) {
        this.applications = applications;
        this.emailService = emailService;
    }

    @Transactional
    public void send(UUID applicationId, UUID emailId) {
        Email email = applications.lockEmail(applicationId, emailId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application email not found"));
        if (email.status().equals("SENT")) {
            return;
        }
        try {
            emailService.send(email.recipient(), email.subject(), email.body());
        } catch (MailException exception) {
            applications.finishEmail(email.id(), "FAILED");
            return;
        }
        applications.finishEmail(email.id(), "SENT");
    }
}
