package com.employmentplatform.candidate.controller;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.employmentplatform.application.service.ApplicationEmailService;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Candidate;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Detail;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Profile;
import com.employmentplatform.candidate.service.QuestionnaireService;
import com.employmentplatform.shared.AdminOrder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/candidates")
public class AdminCandidateResource {

    private final QuestionnaireService questionnaires;
    private final ApplicationEmailService emails;

    public AdminCandidateResource(QuestionnaireService questionnaires, ApplicationEmailService emails) {
        this.questionnaires = questionnaires;
        this.emails = emails;
    }

    @GetMapping
    public CandidatePage search(@RequestParam(defaultValue = "") @Size(max = 254) String q,
                                @RequestParam(required = false) UUID position,
                                @RequestParam(required = false) UUID location,
                                @RequestParam(required = false) UUID language,
                                @RequestParam(required = false) @Min(0) @Max(999) Integer experience,
                                @RequestParam(required = false) LocalDate availableBy,
                                @RequestParam(required = false) @Size(max = 20) String questionnaireStatus,
                                @RequestParam(defaultValue = "NEWEST") AdminOrder sort,
                                @RequestParam(defaultValue = "0") @Min(0) int page,
                                @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        List<Candidate> candidates = questionnaires.search(q, position, location, language, experience, availableBy,
                questionnaireStatus, sort, size + 1, (long) page * size);
        return new CandidatePage(candidates.stream().limit(size).toList(), candidates.size() > size);
    }

    @GetMapping("/{id}")
    public Profile profile(@PathVariable UUID id) {
        return questionnaires.profile(id);
    }

    @GetMapping("/{id}/questionnaires/{formId}")
    public Detail detail(@PathVariable UUID id, @PathVariable UUID formId) {
        return questionnaires.detail(id, formId);
    }

    @PostMapping("/{id}/questionnaires/invite")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void invite(@PathVariable UUID id, @Valid @RequestBody Invitation request) {
        send(questionnaires.invite(id, request.refreshQuestions(), Boolean.TRUE.equals(request.resend())));
    }

    @PostMapping("/{id}/questionnaires/{formId}/review")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void review(@PathVariable UUID id, @PathVariable UUID formId, @Valid @RequestBody Review request,
                       Principal reviewer) {
        send(questionnaires.review(id, formId, reviewer.getName(), request.approve(), request.feedback()));
    }

    private void send(QuestionnaireService.Notice notice) {
        if (notice != null) {
            emails.send(notice.applicationId(), notice.emailId());
        }
    }

    public record CandidatePage(List<Candidate> content, boolean hasNext) {
    }

    public record Invitation(@Size(max = 100) Set<@NotNull UUID> refreshQuestions, Boolean resend) {
    }

    public record Review(@NotNull Boolean approve, @Size(max = 10000) String feedback) {
    }
}
