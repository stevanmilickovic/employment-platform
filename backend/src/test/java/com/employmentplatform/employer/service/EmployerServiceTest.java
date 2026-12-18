package com.employmentplatform.employer.service;

import java.util.Optional;
import java.util.UUID;

import com.employmentplatform.catalog.service.CatalogService;
import com.employmentplatform.employer.domain.Employer;
import com.employmentplatform.employer.domain.EmployerContact;
import com.employmentplatform.employer.repository.EmployerContactRepository;
import com.employmentplatform.employer.repository.EmployerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmployerServiceTest {

    @Mock
    private EmployerRepository employers;
    @Mock
    private EmployerContactRepository contacts;
    @Mock
    private CatalogService catalogs;
    @InjectMocks
    private EmployerService service;

    private final Employer employer = new Employer("Example Hotel", "Hotel", "Budva", "Montenegro");

    @Test
    void givenNoContacts_whenAddingOne_thenMakesItDefault() {
        when(employers.findForUpdate(employer.getId())).thenReturn(Optional.of(employer));
        when(contacts.save(any(EmployerContact.class))).thenAnswer(invocation -> invocation.getArgument(0));

        EmployerContact contact = service.addContact(employer.getId(), "Hiring desk", "jobs@example.org", null);

        assertThat(employer.getDefaultContactId()).isEqualTo(contact.getId());
    }

    @Test
    void givenExistingDefault_whenAddingContact_thenPreservesDefault() {
        UUID defaultContact = UUID.randomUUID();
        employer.selectDefaultContact(defaultContact);
        when(employers.findForUpdate(employer.getId())).thenReturn(Optional.of(employer));
        when(contacts.save(any(EmployerContact.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.addContact(employer.getId(), "Hiring desk", null, "+382 00 000 000");

        assertThat(employer.getDefaultContactId()).isEqualTo(defaultContact);
    }

    @Test
    void givenAnotherEmployersContact_whenSelectingDefault_thenRejectsIt() {
        UUID foreignContact = UUID.randomUUID();
        when(employers.findForUpdate(employer.getId())).thenReturn(Optional.of(employer));
        when(contacts.findByEmployerIdAndId(employer.getId(), foreignContact)).thenReturn(Optional.empty());

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.selectDefaultContact(employer.getId(), foreignContact))
                .matches(error -> error.getStatusCode() == HttpStatus.NOT_FOUND);
        assertThat(employer.getDefaultContactId()).isNull();
    }

    @Test
    void givenOwnedContact_whenSelectingDefault_thenUpdatesEmployer() {
        EmployerContact contact = new EmployerContact(employer.getId(), "Hiring desk", "jobs@example.org", null);
        when(employers.findForUpdate(employer.getId())).thenReturn(Optional.of(employer));
        when(contacts.findByEmployerIdAndId(employer.getId(), contact.getId())).thenReturn(Optional.of(contact));

        service.selectDefaultContact(employer.getId(), contact.getId());

        assertThat(employer.getDefaultContactId()).isEqualTo(contact.getId());
    }

    @Test
    void givenNoContactChannel_whenAddingContact_thenRejectsIt() {
        when(employers.findForUpdate(employer.getId())).thenReturn(Optional.of(employer));

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.addContact(employer.getId(), "Hiring desk", null, null))
                .matches(error -> error.getStatusCode() == HttpStatus.BAD_REQUEST);
        verifyNoInteractions(contacts);
    }

    @Test
    void givenArchivedEmployer_whenEditingContacts_thenRejectsWrite() {
        when(employers.findForUpdate(employer.getId())).thenReturn(Optional.of(employer));
        service.archive(employer.getId());

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.addContact(employer.getId(), "Hiring desk", "jobs@example.org", null))
                .matches(error -> error.getStatusCode() == HttpStatus.CONFLICT);
        assertThat(employer.isArchived()).isTrue();
        verifyNoInteractions(contacts);
    }
}
