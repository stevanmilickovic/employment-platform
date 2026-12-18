package com.employmentplatform.employer.service;

import java.util.List;
import java.util.UUID;

import com.employmentplatform.employer.domain.Employer;
import com.employmentplatform.employer.domain.EmployerContact;
import com.employmentplatform.employer.repository.EmployerContactRepository;
import com.employmentplatform.employer.repository.EmployerRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class EmployerService {

    private final EmployerRepository employers;
    private final EmployerContactRepository contacts;

    public EmployerService(EmployerRepository employers, EmployerContactRepository contacts) {
        this.employers = employers;
        this.contacts = contacts;
    }

    public Page<Employer> search(String name, boolean archived, Pageable page) {
        return name.isBlank() ? employers.findByArchived(archived, page)
                : employers.findByArchivedAndNameContainingIgnoreCase(archived, name.strip(), page);
    }

    public Page<Employer> possibleDuplicates(String name, String city, String country, Pageable page) {
        return employers.findPossibleDuplicates(name, city, country, page);
    }

    public Employer get(UUID id) {
        return employers.findById(id).orElseThrow(EmployerService::employerNotFound);
    }

    @Transactional
    public Employer create(String name, String workplaceType, String city, String country, String websiteUrl) {
        Employer employer = new Employer(name, workplaceType, city, country);
        employer.setWebsiteUrl(websiteUrl);
        return employers.save(employer);
    }

    @Transactional
    public Employer update(UUID id, String name, String workplaceType, String city, String country, String websiteUrl) {
        Employer employer = activeEmployerForUpdate(id);
        employer.update(name, workplaceType, city, country);
        employer.setWebsiteUrl(websiteUrl);
        return employer;
    }

    @Transactional
    public void updateInternalNotes(UUID id, String notes) {
        activeEmployerForUpdate(id).setInternalNotes(notes);
    }

    @Transactional
    public void archive(UUID id) {
        employers.findForUpdate(id).orElseThrow(EmployerService::employerNotFound).archive();
    }

    public List<EmployerContact> listContacts(UUID employerId) {
        get(employerId);
        return contacts.findByEmployerIdOrderByNameAscIdAsc(employerId);
    }

    @Transactional
    public EmployerContact addContact(UUID employerId, String name, String email, String phone) {
        Employer employer = activeEmployerForUpdate(employerId);
        requireContactChannel(email, phone);
        EmployerContact contact = contacts.save(new EmployerContact(employerId, name, email, phone));
        if (employer.getDefaultContactId() == null) {
            employer.selectDefaultContact(contact.getId());
        }
        return contact;
    }

    @Transactional
    public EmployerContact updateContact(UUID employerId, UUID contactId, String name, String email, String phone) {
        activeEmployerForUpdate(employerId);
        EmployerContact contact = getContact(employerId, contactId);
        requireContactChannel(email, phone);
        contact.update(name, email, phone);
        return contact;
    }

    @Transactional
    public void selectDefaultContact(UUID employerId, UUID contactId) {
        Employer employer = activeEmployerForUpdate(employerId);
        employer.selectDefaultContact(getContact(employerId, contactId).getId());
    }

    private Employer activeEmployerForUpdate(UUID id) {
        Employer employer = employers.findForUpdate(id).orElseThrow(EmployerService::employerNotFound);
        if (employer.isArchived()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Employer is archived");
        }
        return employer;
    }

    private EmployerContact getContact(UUID employerId, UUID contactId) {
        return contacts.findByEmployerIdAndId(employerId, contactId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employer contact not found"));
    }

    private static void requireContactChannel(String email, String phone) {
        if (email == null && phone == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide an email or phone number");
        }
    }

    private static ResponseStatusException employerNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Employer not found");
    }
}
