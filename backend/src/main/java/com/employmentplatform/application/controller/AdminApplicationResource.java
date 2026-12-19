package com.employmentplatform.application.controller;

import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;
import java.util.UUID;

import com.employmentplatform.application.domain.ApplicationRecords.Application;
import com.employmentplatform.application.domain.ApplicationRecords.Details;
import com.employmentplatform.application.domain.ApplicationStatus;
import com.employmentplatform.application.service.ApplicationEmailService;
import com.employmentplatform.application.service.ApplicationService;
import com.employmentplatform.candidate.service.QuestionnaireService;
import com.employmentplatform.shared.AdminOrder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/applications")
public class AdminApplicationResource {

    private final ApplicationService applications;
    private final ApplicationEmailService emails;
    private final QuestionnaireService questionnaires;

    public AdminApplicationResource(ApplicationService applications, ApplicationEmailService emails,
                                    QuestionnaireService questionnaires) {
        this.applications = applications;
        this.emails = emails;
        this.questionnaires = questionnaires;
    }

    @GetMapping
    public ApplicationPage search(@RequestParam(defaultValue = "") @Size(max = 254) String q,
                                  @RequestParam(required = false) ApplicationStatus status,
                                  @RequestParam(required = false) UUID listingId,
                                  @RequestParam(required = false) Boolean open,
                                  @RequestParam(defaultValue = "NEWEST") AdminOrder sort,
                                @RequestParam(defaultValue = "0") @Min(0) int page,
                                  @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        List<Application> results = applications.search(q, status, listingId, open, sort, size + 1, (long) page * size);
        return new ApplicationPage(results.stream().limit(size).toList(), results.size() > size);
    }

    @GetMapping("/{id}")
    public Details get(@PathVariable UUID id) {
        return applications.get(id);
    }

    @GetMapping("/{id}/cv")
    public ResponseEntity<byte[]> cv(@PathVariable UUID id) {
        var cv = applications.cv(id);
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(cv.filename(), StandardCharsets.UTF_8).build().toString())
                .body(cv.content());
    }

    @PostMapping("/{id}/reviews")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void review(@PathVariable UUID id, @Valid @RequestBody ReviewRequest request, Principal reviewer) {
        UUID emailId = applications.review(id, reviewer.getName(), request.status(), request.note(), request.requestDetails());
        if (emailId != null) {
            emails.send(id, emailId);
        }
        if (request.status() == ApplicationStatus.APPROVED) {
            invite(id);
        }
    }

    @PutMapping("/{id}/candidate")
    public CandidateLink link(@PathVariable UUID id, @RequestBody CandidateLink request) {
        UUID candidateId = applications.linkCandidate(id, request.candidateId());
        invite(id);
        return new CandidateLink(candidateId);
    }

    @PostMapping("/{id}/emails/{emailId}/retry")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retry(@PathVariable UUID id, @PathVariable UUID emailId) {
        emails.send(id, emailId);
    }

    private void invite(UUID applicationId) {
        var notice = questionnaires.applicationApproved(applicationId);
        if (notice != null) {
            emails.send(notice.applicationId(), notice.emailId());
        }
    }

    public record ApplicationPage(List<Application> content, boolean hasNext) {
    }

    public record ReviewRequest(ApplicationStatus status, @Size(max = 10000) String note,
                                @Size(max = 10000) String requestDetails) {
    }

    public record CandidateLink(UUID candidateId) {
    }
}
