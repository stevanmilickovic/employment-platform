package com.employmentplatform.candidate.controller;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.employmentplatform.application.service.ApplicationEmailService;
import com.employmentplatform.candidate.service.QuestionnaireService;
import com.employmentplatform.catalog.domain.CatalogKind;
import com.employmentplatform.catalog.service.CatalogService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/questionnaire")
public class PublicQuestionnaireResource {

    private final QuestionnaireService questionnaires;
    private final ApplicationEmailService emails;
    private final CatalogService catalogs;

    public PublicQuestionnaireResource(QuestionnaireService questionnaires, ApplicationEmailService emails,
                                       CatalogService catalogs) {
        this.questionnaires = questionnaires;
        this.emails = emails;
        this.catalogs = catalogs;
    }

    @PostMapping("/access")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void access(@Valid @RequestBody AccessRequest request) {
        var notice = questionnaires.requestAccess(request.email());
        if (notice != null) {
            emails.send(notice.applicationId(), notice.emailId());
        }
    }

    @GetMapping
    public ResponseEntity<QuestionnaireService.Portal> get(@RequestHeader("X-Questionnaire-Token") String token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(questionnaires.portal(token));
    }

    @GetMapping("/options/{kind}")
    public Options options(@RequestHeader("X-Questionnaire-Token") String token, @PathVariable CatalogKind kind,
                           @RequestParam(defaultValue = "") @Size(max = 100) String q,
                           @RequestParam(required = false) UUID parentId,
                           @RequestParam(defaultValue = "0") @Min(0) @Max(20_000_000) int page) {
        questionnaires.authorize(token);
        var options = catalogs.search(kind, q, parentId, false, PageRequest.of(page, 20, Sort.by("name", "id")));
        return new Options(options.getContent(), options.hasNext());
    }

    @PostMapping("/updates")
    public Started update(@RequestHeader("X-Questionnaire-Token") String token, @Valid @RequestBody UpdateRequest request) {
        return new Started(questionnaires.startUpdate(token, request.questions()));
    }

    @PostMapping("/{id}/submit")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void submit(@RequestHeader("X-Questionnaire-Token") String token, @PathVariable UUID id,
                       @Valid @RequestBody Answers request) {
        questionnaires.submit(token, id, request.answers());
    }

    public record AccessRequest(@NotBlank @Email @Size(max = 254) String email) {
    }

    public record UpdateRequest(@NotNull @Size(min = 1, max = 100) Set<@NotNull UUID> questions) {
    }

    public record Answers(@NotNull Map<@NotNull UUID, @NotNull List<String>> answers) {
    }

    public record Options(List<CatalogService.Entry> content, boolean hasNext) {
    }

    public record Started(UUID id) {
    }
}
