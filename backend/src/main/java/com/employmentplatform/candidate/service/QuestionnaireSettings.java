package com.employmentplatform.candidate.service;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import com.employmentplatform.candidate.domain.QuestionKind;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Question;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Section;
import com.employmentplatform.candidate.repository.QuestionnaireRepository;
import com.employmentplatform.catalog.domain.CatalogKind;
import com.employmentplatform.catalog.service.CatalogService;
import com.employmentplatform.shared.AdminOrder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class QuestionnaireSettings {

    private final QuestionnaireRepository questionnaires;
    private final CatalogService catalogs;

    public QuestionnaireSettings(QuestionnaireRepository questionnaires, CatalogService catalogs) {
        this.questionnaires = questionnaires;
        this.catalogs = catalogs;
    }

    public List<Section> sections(AdminOrder sort) {
        return questionnaires.sections(sort);
    }

    public List<Question> questions(UUID sectionId) {
        return questionnaires.questions(sectionId);
    }

    @Transactional
    public UUID saveEditor(UUID id, UUID positionId, String en, String sr, boolean active, List<QuestionEdit> changes) {
        UUID sectionId = saveSection(id, positionId, en, sr, active);
        var existing = new HashMap<UUID, Question>();
        if (changes.stream().anyMatch(change -> change.id() != null)) {
            questionnaires.questions(sectionId).forEach(question -> existing.put(question.id(), question));
        }

        for (QuestionEdit change : changes) {
            if (change.id() == null) {
                UUID questionId = UUID.randomUUID();
                questionnaires.createQuestion(questionId, sectionId, change.order(), change.active());
                questionnaires.addVersion(questionId, change.en().strip(), change.sr().strip(), change.kind(), change.required());
            } else {
                Question previous = existing.remove(change.id());
                if (previous == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or repeated question in this section");
                }
                updateQuestion(sectionId, previous, change.en(), change.sr(), change.kind(), change.required(),
                        change.order(), change.active());
            }
        }
        return sectionId;
    }

    public record QuestionEdit(UUID id, String en, String sr, QuestionKind kind, boolean required, int order, boolean active) {
    }

    @Transactional
    public UUID saveSection(UUID id, UUID positionId, String en, String sr, boolean active) {
        if (positionId != null) {
            UUID currentPosition = id == null ? null : questionnaires.sections(AdminOrder.NAME_ASC).stream()
                    .filter(section -> section.id().equals(id)).findFirst().map(Section::positionId).orElse(null);
            catalogs.select(positionId, currentPosition, CatalogKind.JOB_POSITION);
        }
        if (id == null) {
            UUID newId = UUID.randomUUID();
            questionnaires.createSection(newId, positionId, en.strip(), sr.strip(), active);
            return newId;
        } else if (!questionnaires.updateSection(id, positionId, en.strip(), sr.strip(), active)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Questionnaire section not found");
        }
        return id;
    }

    @Transactional
    public UUID saveQuestion(UUID sectionId, UUID id, String en, String sr, QuestionKind kind, boolean required,
                             int order, boolean active) {
        if (id == null) {
            if (!questionnaires.sectionExists(sectionId)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Questionnaire section not found");
            }
            UUID newId = UUID.randomUUID();
            questionnaires.createQuestion(newId, sectionId, order, active);
            questionnaires.addVersion(newId, en.strip(), sr.strip(), kind, required);
            return newId;
        } else {
            Question previous = questionnaires.questions(sectionId).stream().filter(q -> q.id().equals(id))
                    .findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Question not found"));
            updateQuestion(sectionId, previous, en, sr, kind, required, order, active);
            return id;
        }
    }

    private void updateQuestion(UUID sectionId, Question previous, String en, String sr, QuestionKind kind,
                                boolean required, int order, boolean active) {
        if (previous.fieldKey() != null && previous.kind() != kind) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The type of a profile field cannot be changed");
        }
        questionnaires.updateQuestion(previous.id(), sectionId, order, active);
        questionnaires.addVersion(previous.id(), en.strip(), sr.strip(), kind, required);
    }
}
