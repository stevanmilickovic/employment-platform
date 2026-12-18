package com.employmentplatform.candidate.controller;

import java.util.List;
import java.util.UUID;

import com.employmentplatform.candidate.domain.QuestionKind;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Question;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Section;
import com.employmentplatform.candidate.service.QuestionnaireSettings;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/questionnaires/sections")
public class QuestionnaireSettingsResource {

    private final QuestionnaireSettings settings;

    public QuestionnaireSettingsResource(QuestionnaireSettings settings) {
        this.settings = settings;
    }

    @GetMapping
    public List<Section> sections() {
        return settings.sections();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Saved createSection(@Valid @RequestBody SectionInput input) {
        return saveSection(null, input);
    }

    @PutMapping("/{id}")
    public Saved updateSection(@PathVariable UUID id, @Valid @RequestBody SectionInput input) {
        return saveSection(id, input);
    }

    @GetMapping("/{id}/questions")
    public List<Question> questions(@PathVariable UUID id) {
        return settings.questions(id);
    }

    @PostMapping("/{id}/questions")
    @ResponseStatus(HttpStatus.CREATED)
    public Saved createQuestion(@PathVariable UUID id, @Valid @RequestBody QuestionInput input) {
        return saveQuestion(id, null, input);
    }

    @PutMapping("/{id}/questions/{questionId}")
    public Saved updateQuestion(@PathVariable UUID id, @PathVariable UUID questionId, @Valid @RequestBody QuestionInput input) {
        return saveQuestion(id, questionId, input);
    }

    private Saved saveSection(UUID id, SectionInput input) {
        return new Saved(settings.saveSection(id, input.positionId(), input.titleEn(), input.titleSr(), input.active()));
    }

    private Saved saveQuestion(UUID id, UUID questionId, QuestionInput input) {
        return new Saved(settings.saveQuestion(id, questionId, input.labelEn(), input.labelSr(), input.kind(),
                input.required(), input.sortOrder(), input.active()));
    }

    public record Saved(UUID id) {
    }

    public record SectionInput(UUID positionId, @NotBlank @Size(max = 200) String titleEn,
                               @NotBlank @Size(max = 200) String titleSr, @NotNull Boolean active) {
    }

    public record QuestionInput(@NotBlank @Size(max = 500) String labelEn, @NotBlank @Size(max = 500) String labelSr,
                                @NotNull QuestionKind kind, @NotNull Boolean required,
                                @NotNull @Min(0) Integer sortOrder, @NotNull Boolean active) {
    }
}
