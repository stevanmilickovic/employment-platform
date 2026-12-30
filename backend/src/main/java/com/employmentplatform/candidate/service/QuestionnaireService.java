package com.employmentplatform.candidate.service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Currency;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.employmentplatform.account.repository.UserAccountRepository;
import com.employmentplatform.application.domain.ApplicationStatus;
import com.employmentplatform.application.repository.ApplicationRepository;
import com.employmentplatform.candidate.domain.QuestionKind;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.ApprovedAnswer;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Candidate;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Detail;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Form;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Item;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Profile;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Question;
import com.employmentplatform.candidate.repository.ApplicantRepository;
import com.employmentplatform.candidate.repository.QuestionnaireRepository;
import com.employmentplatform.catalog.domain.CatalogKind;
import com.employmentplatform.catalog.service.CatalogService;
import com.employmentplatform.listing.domain.PayPeriod;
import com.employmentplatform.shared.AdminOrder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

@Service
@Transactional(readOnly = true)
public class QuestionnaireService {

    private final QuestionnaireRepository questionnaires;
    private final ApplicantRepository applicants;
    private final ApplicationRepository applications;
    private final CandidateLinks links;
    private final CatalogService catalogs;
    private final UserAccountRepository staff;
    private final JsonMapper json;

    public QuestionnaireService(QuestionnaireRepository questionnaires, ApplicantRepository applicants,
                                ApplicationRepository applications, CandidateLinks links, CatalogService catalogs,
                                UserAccountRepository staff, JsonMapper json) {
        this.questionnaires = questionnaires;
        this.applicants = applicants;
        this.applications = applications;
        this.links = links;
        this.catalogs = catalogs;
        this.staff = staff;
        this.json = json;
    }

    public Profile profile(UUID candidateId) {
        Candidate candidate = questionnaires.candidate(candidateId).orElseThrow(QuestionnaireService::notFound);
        return new Profile(candidate, questionnaires.answers(candidateId), questionnaires.forms(candidateId),
                applications.findByCandidate(candidateId), questionnaires.applicable(candidateId, false));
    }

    public List<Candidate> search(String query, UUID position, UUID location, UUID language, Integer experience,
                                  LocalDate availableBy, String questionnaireStatus, AdminOrder sort, int limit, long offset) {
        return questionnaires.search(query.strip(), position, location, language, experience,
                availableBy == null ? null : availableBy.toString(), questionnaireStatus, sort, limit, offset);
    }

    public Detail detail(UUID candidateId, UUID formId) {
        Form form = questionnaires.form(formId).filter(candidateForm -> candidateForm.candidateId().equals(candidateId))
                .orElseThrow(QuestionnaireService::notFound);
        return new Detail(form, questionnaires.items(formId));
    }

    @Transactional
    public Notice applicationApproved(UUID applicationId) {
        var application = applications.find(applicationId).orElseThrow(QuestionnaireService::notFound);
        if (application.status() != ApplicationStatus.APPROVED || application.candidateId() == null) {
            return null;
        }
        return inviteMissing(application.candidateId(), applicationId);
    }

    @Transactional
    public Notice invite(UUID candidateId, Set<UUID> refreshQuestions, boolean resend) {
        lockCandidate(candidateId);
        UUID applicationId = approvedApplication(candidateId);
        if (refreshQuestions != null && !refreshQuestions.isEmpty()) {
            prepareUpdate(candidateId, applicationId, refreshQuestions);
            return accessNotice(candidateId, applicationId);
        }
        if (resend) {
            if (questionnaires.activeForm(candidateId).filter(form -> "OPEN".equals(form.status())).isEmpty()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "There is no questionnaire waiting for answers");
            }
            return accessNotice(candidateId, applicationId);
        }
        return inviteMissing(candidateId, applicationId);
    }

    @Transactional
    public Notice requestAccess(String email) {
        String normalized = email.strip().toLowerCase(Locale.ROOT);
        UUID candidateId = applicants.candidateByEmail(normalized).orElse(null);
        UUID applicationId = questionnaires.latestApplication(normalized).orElse(null);
        if (candidateId == null || applicationId == null
                || questionnaires.latestApprovedApplication(candidateId).isEmpty()) {
            return null;
        }
        return accessNotice(candidateId, applicationId);
    }

    public UUID authorize(String token) {
        return questionnaires.candidateByAccess(links.hash(token)).orElseThrow(QuestionnaireService::notFound);
    }

    public Portal portal(String token) {
        UUID candidateId = authorize(token);
        Detail active = questionnaires.activeForm(candidateId).map(form -> detail(candidateId, form.id())).orElse(null);
        return new Portal(active, questionnaires.answers(candidateId), questionnaires.applicable(candidateId, false));
    }

    @Transactional
    public UUID startUpdate(String token, Set<UUID> questionIds) {
        UUID candidateId = authorize(token);
        lockCandidate(candidateId);
        return prepareUpdate(candidateId, approvedApplication(candidateId), questionIds);
    }

    @Transactional
    public void submit(String token, UUID formId, Map<UUID, List<String>> answers) {
        UUID candidateId = authorize(token);
        lockCandidate(candidateId);
        Detail detail = detail(candidateId, formId);
        if (!detail.questionnaire().status().equals("OPEN")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Questionnaire is not open");
        }
        Set<UUID> allowed = detail.items().stream().map(Item::questionId).collect(Collectors.toSet());
        if (!allowed.containsAll(answers.keySet())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Answer only questions in this questionnaire");
        }
        for (Item item : detail.items()) {
            List<String> answer = answers.get(item.questionId());
            if (answer == null && item.answer() != null) {
                answer = json.readerForListOf(String.class).readValue(item.answer());
            }
            List<String> checked = validate(item, answer == null ? List.of() : answer);
            questionnaires.answer(formId, item.questionId(), checked.isEmpty() ? null : json.writeValueAsString(checked));
        }
        questionnaires.submit(formId);
    }

    @Transactional
    public Notice review(UUID candidateId, UUID formId, String username, boolean approve, String feedback) {
        lockCandidate(candidateId);
        Detail detail = detail(candidateId, formId);
        Form form = detail.questionnaire();
        if (!form.status().equals("SUBMITTED")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Questionnaire has not been submitted");
        }
        if (!approve && (feedback == null || feedback.isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide feedback for the requested changes");
        }
        UUID reviewer = staff.findByEmail(username).orElseThrow().getId();
        questionnaires.review(form, reviewer, approve);
        if (approve) {
            UUID applicationId = questionnaires.latestApprovedApplication(candidateId).orElse(form.applicationId());
            return inviteMissing(candidateId, applicationId);
        }
        UUID replacement = UUID.randomUUID();
        questionnaires.createForm(replacement, candidateId, form.applicationId());
        questionnaires.copyForm(formId, replacement);
        questionnaires.setFeedback(replacement, feedback.strip());
        String token = links.token();
        questionnaires.createAccess(links.hash(token), candidateId);
        return new Notice(form.applicationId(), applications.queueEmail(form.applicationId(),
                "Questionnaire changes requested / Potrebna dopuna upitnika",
                feedback.strip() + "\n\n" + links.url("questionnaire", token)));
    }

    private Notice inviteMissing(UUID candidateId, UUID applicationId) {
        lockCandidate(candidateId);
        List<Question> missing = questionnaires.applicable(candidateId, true);
        if (missing.isEmpty()) {
            return null;
        }
        var active = questionnaires.activeForm(candidateId);
        if (active.isPresent() && active.get().status().equals("SUBMITTED")) {
            return null;
        }
        UUID formId = openForm(candidateId, applicationId);
        Set<UUID> existing = questionnaires.items(formId).stream().map(Item::questionId).collect(Collectors.toSet());
        List<Question> additions = missing.stream().filter(question -> !existing.contains(question.id())).toList();
        if (additions.isEmpty()) {
            return null;
        }
        questionnaires.addItems(formId, additions);
        return accessNotice(candidateId, applicationId);
    }

    private UUID prepareUpdate(UUID candidateId, UUID applicationId, Set<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select questions to update");
        }
        List<Question> selected = questionnaires.applicable(candidateId, false).stream()
                .filter(question -> ids.contains(question.id())).toList();
        if (selected.size() != ids.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select active questions for this candidate");
        }
        UUID formId = openForm(candidateId, applicationId);
        questionnaires.addItems(formId, selected);
        return formId;
    }

    private UUID openForm(UUID candidateId, UUID applicationId) {
        return questionnaires.activeForm(candidateId).map(form -> {
            if (!form.status().equals("OPEN")) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "A questionnaire is awaiting staff review");
            }
            return form.id();
        }).orElseGet(() -> {
            UUID formId = UUID.randomUUID();
            questionnaires.createForm(formId, candidateId, applicationId);
            return formId;
        });
    }

    private Notice accessNotice(UUID candidateId, UUID applicationId) {
        String token = links.token();
        questionnaires.createAccess(links.hash(token), candidateId);
        return new Notice(applicationId, applications.queueEmail(applicationId, "Candidate questionnaire / Upitnik za kandidata",
                "Open your questionnaire or update your answers. / Otvorite upitnik ili ažurirajte odgovore.\n\n"
                        + links.url("questionnaire", token)));
    }

    private UUID approvedApplication(UUID candidateId) {
        return questionnaires.latestApprovedApplication(candidateId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "An approved application is required"));
    }

    private void lockCandidate(UUID candidateId) {
        questionnaires.lockCandidate(candidateId).orElseThrow(QuestionnaireService::notFound);
    }

    private List<String> validate(Item item, List<String> values) {
        if (values.size() > 30 || values.stream().anyMatch(value -> value == null || value.length() > 5000)) {
            throw invalidAnswer();
        }
        List<String> normalized = values.stream().map(String::strip).filter(value -> !value.isEmpty()).distinct().toList();
        if (normalized.isEmpty()) {
            if (item.required()) {
                throw invalidAnswer();
            }
            return normalized;
        }
        switch (item.kind()) {
            case POSITIONS, LANGUAGES, SKILLS, LOCATIONS, WORKPLACE_TYPES -> {
                return validateCatalog(item.kind(), normalized);
            }
            default -> validateScalar(item.kind(), normalized);
        }
        return normalized;
    }

    private List<String> validateCatalog(QuestionKind kind, List<String> values) {
        try {
            List<UUID> ids = values.stream().map(UUID::fromString).distinct().toList();
            switch (kind) {
                case POSITIONS -> catalogs.requireSelections(ids, CatalogKind.JOB_POSITION);
                case LANGUAGES -> catalogs.requireSelections(ids, CatalogKind.LANGUAGE);
                case SKILLS -> catalogs.requireSelections(ids, CatalogKind.SKILL);
                case WORKPLACE_TYPES -> catalogs.requireSelections(ids, CatalogKind.WORKPLACE_TYPE);
                case LOCATIONS -> catalogs.requireLocations(ids);
                default -> throw invalidAnswer();
            }
            return ids.stream().map(UUID::toString).toList();
        } catch (IllegalArgumentException exception) {
            throw invalidAnswer();
        }
    }

    private static void validateScalar(QuestionKind kind, List<String> values) {
        if (values.size() != 1) {
            throw invalidAnswer();
        }
        String value = values.getFirst();
        switch (kind) {
            case NUMBER -> {
                if (!value.matches("[0-9]{1,3}")) {
                    throw invalidAnswer();
                }
            }
            case PAY_AMOUNT -> {
                if (!value.matches("[0-9]{1,10}(\\.[0-9]{1,2})?")) {
                    throw invalidAnswer();
                }
            }
            case WEEKLY_HOURS -> validateIntegerRange(value, 1, 168);
            case WEEKLY_DAYS_OFF -> validateIntegerRange(value, 0, 7);
            case CURRENCY -> {
                try {
                    Currency.getInstance(value);
                } catch (IllegalArgumentException exception) {
                    throw invalidAnswer();
                }
            }
            case PAY_PERIOD -> {
                try {
                    PayPeriod.valueOf(value);
                } catch (IllegalArgumentException exception) {
                    throw invalidAnswer();
                }
            }
            case BOOLEAN -> {
                if (!Set.of("true", "false").contains(value)) {
                    throw invalidAnswer();
                }
            }
            case DATE, AVAILABILITY -> {
                if (kind == QuestionKind.AVAILABILITY && value.equals("unsure")) {
                    return;
                }
                try {
                    if (!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
                        throw invalidAnswer();
                    }
                    LocalDate.parse(value);
                } catch (DateTimeParseException exception) {
                    throw invalidAnswer();
                }
            }
            default -> { }
        }
    }

    private static void validateIntegerRange(String value, int minimum, int maximum) {
        if (!value.matches("[0-9]{1,3}") || Integer.parseInt(value) < minimum || Integer.parseInt(value) > maximum) {
            throw invalidAnswer();
        }
    }

    private static ResponseStatusException invalidAnswer() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "A questionnaire answer is missing or invalid");
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidate, questionnaire, or access link not found");
    }

    public record Notice(UUID applicationId, UUID emailId) {
    }

    public record Portal(Detail active, List<ApprovedAnswer> answers,
                         List<Question> editableQuestions) {
    }
}
