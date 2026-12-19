package com.employmentplatform.candidate.service;

import java.util.List;
import java.util.UUID;

import com.employmentplatform.candidate.domain.QuestionKind;
import com.employmentplatform.candidate.domain.QuestionnaireRecords.Question;
import com.employmentplatform.candidate.repository.QuestionnaireRepository;
import com.employmentplatform.candidate.service.QuestionnaireSettings.QuestionEdit;
import com.employmentplatform.catalog.service.CatalogService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class QuestionnaireSettingsTest {

    private final QuestionnaireRepository repository = mock(QuestionnaireRepository.class);
    private final QuestionnaireSettings settings = new QuestionnaireSettings(repository, mock(CatalogService.class));
    private final UUID section = UUID.randomUUID();
    private final UUID question = UUID.randomUUID();

    @Test
    void givenExistingQuestion_whenEditing_thenAddsNewVersionUnderSameQuestion() {
        when(repository.questions(section)).thenReturn(List.of(
                new Question(question, section, UUID.randomUUID(), 1, null, "Old", "Staro",
                        QuestionKind.TEXT, false, true, 1)));

        settings.saveQuestion(section, question, "Updated", "Ažurirano", QuestionKind.TEXT, true, 2, true);

        verify(repository).updateQuestion(question, section, 2, true);
        verify(repository).addVersion(question, "Updated", "Ažurirano", QuestionKind.TEXT, true);
    }

    @Test
    void editorCanSaveSectionWithExistingAndNewQuestions() {
        when(repository.updateSection(section, null, "Section", "Odjeljak", true)).thenReturn(true);
        when(repository.questions(section)).thenReturn(List.of(
                new Question(question, section, UUID.randomUUID(), 1, null, "Old", "Staro",
                        QuestionKind.TEXT, false, true, 1)));

        settings.saveEditor(section, null, "Section", "Odjeljak", true, List.of(
                new QuestionEdit(question, "Updated", "Ažurirano", QuestionKind.TEXT, true, 2, true),
                new QuestionEdit(null, "New", "Novo", QuestionKind.BOOLEAN, false, 3, true)));

        verify(repository).updateQuestion(question, section, 2, true);
        verify(repository).addVersion(question, "Updated", "Ažurirano", QuestionKind.TEXT, true);
        verify(repository).createQuestion(any(UUID.class), eq(section), eq(3), eq(true));
        verify(repository).addVersion(any(UUID.class), eq("New"), eq("Novo"), eq(QuestionKind.BOOLEAN), eq(false));
    }

    @Test
    void editorRejectsAQuestionFromAnotherSection() {
        when(repository.updateSection(section, null, "Section", "Odjeljak", true)).thenReturn(true);
        when(repository.questions(section)).thenReturn(List.of());

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> settings.saveEditor(section, null, "Section", "Odjeljak", true,
                        List.of(new QuestionEdit(question, "Other", "Drugo", QuestionKind.TEXT, false, 1, true))))
                .matches(error -> error.getStatusCode() == HttpStatus.BAD_REQUEST);
    }

    @Test
    void givenSearchableProfileField_whenChangingType_thenRejectsEdit() {
        when(repository.questions(section)).thenReturn(List.of(
                new Question(question, section, UUID.randomUUID(), 1, "experience", "Experience", "Iskustvo",
                        QuestionKind.NUMBER, true, true, 1)));

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> settings.saveQuestion(section, question, "Experience", "Iskustvo",
                        QuestionKind.TEXT, true, 1, true))
                .matches(error -> error.getStatusCode() == HttpStatus.BAD_REQUEST);
    }
}
