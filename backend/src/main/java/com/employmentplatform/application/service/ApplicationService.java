package com.employmentplatform.application.service;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import com.employmentplatform.account.repository.UserAccountRepository;
import com.employmentplatform.application.domain.ApplicationRecords.Application;
import com.employmentplatform.application.domain.ApplicationRecords.Cv;
import com.employmentplatform.application.domain.ApplicationRecords.Details;
import com.employmentplatform.application.domain.ApplicationStatus;
import com.employmentplatform.application.repository.ApplicationRepository;
import com.employmentplatform.catalog.domain.CatalogKind;
import com.employmentplatform.candidate.repository.ApplicantRepository;
import com.employmentplatform.candidate.service.CandidateLinks;
import com.employmentplatform.catalog.service.CatalogService;
import com.employmentplatform.employer.repository.EmployerRepository;
import com.employmentplatform.listing.domain.JobListing;
import com.employmentplatform.listing.repository.JobListingRepository;
import com.employmentplatform.shared.AdminOrder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class ApplicationService {

    private final ApplicationRepository applications;
    private final JobListingRepository listings;
    private final EmployerRepository employers;
    private final CatalogService catalogs;
    private final UserAccountRepository accounts;
    private final ApplicantRepository applicants;
    private final CandidateLinks links;

    public ApplicationService(ApplicationRepository applications, JobListingRepository listings,
                              EmployerRepository employers, CatalogService catalogs, UserAccountRepository accounts,
                              ApplicantRepository applicants, CandidateLinks links) {
        this.applications = applications;
        this.listings = listings;
        this.employers = employers;
        this.catalogs = catalogs;
        this.accounts = accounts;
        this.applicants = applicants;
        this.links = links;
    }

    @Transactional
    public Submission submit(UUID listingId, List<UUID> preferredPositions, String name, String email,
                             String phone, String message, Cv cv) {
        JobListing listing = null;
        List<UUID> positions = preferredPositions == null ? List.of() : preferredPositions.stream().distinct().toList();
        if (listingId != null) {
            if (!positions.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use preferred positions for open applications");
            }
            listing = acceptingListing(listingId);
        }
        catalogs.requireSelections(positions, CatalogKind.JOB_POSITION);
        UUID id = UUID.randomUUID();
        String contactPhone = optional(phone);
        applications.insert(id, listingId, listing == null ? null : listing.getPosition().getId(), listing == null ? null : listing.getPosition().getName(),
                listing == null ? null : listing.getDetails().title(), listing == null ? null : listing.getEmployer().getName(),
                name.strip(), email.strip().toLowerCase(Locale.ROOT),
                contactPhone, contactPhone == null ? null : optional(contactPhone.replaceAll("[^0-9]", "")),
                optional(message), cv, positions);
        String token = links.token();
        applicants.addConfirmation(id, links.hash(token));
        return new Submission(id, applications.queueEmail(id, "Confirm your application / Potvrdite prijavu",
                "Confirm your email to submit your application. / Potvrdite imejl da pošaljete prijavu.\n\n"
                        + links.url("confirm-application", token)));
    }

    @Transactional
    public Submission confirm(String token) {
        var confirmation = applicants.lockConfirmation(links.hash(token))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Confirmation link is invalid or expired"));
        UUID id = confirmation.applicationId();
        if (confirmation.confirmed()) {
            return new Submission(id, null);
        }
        Application application = applications.lock(id).orElseThrow(ApplicationService::notFound);
        if (application.listingId() != null) {
            acceptingListing(application.listingId());
        }
        applicants.lockEmailIdentity(application.email());
        UUID candidateId = applicants.candidateByEmail(application.email()).orElseGet(() -> {
            UUID candidate = application.candidateId() == null ? applications.createCandidate(id) : application.candidateId();
            applicants.storeVerifiedAccount(application.email(), candidate);
            return candidate;
        });
        applicants.confirm(id, candidateId);
        UUID receipt = applications.queueEmail(id, "Application received / Prijava primljena",
                "We received your application. / Primili smo vašu prijavu.\nReference / Broj prijave: " + id);
        return new Submission(id, receipt);
    }

    public List<Application> search(String query, ApplicationStatus status, UUID listingId, Boolean open, AdminOrder sort, int limit, long offset) {
        return applications.search(query.strip(), status == null ? null : status.name(), listingId, open, sort, limit, offset);
    }

    public Details get(UUID id) {
        Application application = applications.find(id).orElseThrow(ApplicationService::notFound);
        return new Details(application, applications.positions(id), applications.reviews(id),
                applications.deliveries(id), applications.possibleCandidates(id), applications.possibleApplications(id));
    }

    public Cv cv(UUID id) {
        return applications.findCv(id).orElseThrow(ApplicationService::notFound);
    }

    @Transactional
    public UUID review(UUID id, String reviewer, ApplicationStatus status, String note, String requestDetails) {
        Application application = applications.lock(id).orElseThrow(ApplicationService::notFound);
        if (application.status() == ApplicationStatus.PENDING_CONFIRMATION) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Applicant email is awaiting confirmation");
        }
        String internalNote = optional(note);
        String details = optional(requestDetails);
        if (status == null && internalNote == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide a decision or internal note");
        }
        if (status != null && !application.status().canChangeTo(status)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Application cannot move to that status");
        }
        if ((status == ApplicationStatus.NEEDS_INFORMATION) != (details != null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Provide a candidate-facing message when requesting more information");
        }
        UUID reviewerId = accounts.findByEmail(reviewer).orElseThrow().getId();
        applications.review(id, reviewerId, status, internalNote);
        return details == null ? null : applications.queueEmail(id, "More information needed for your application",
                details + "\n\nPlease reply with your application reference " + id + ".");
    }

    @Transactional
    public UUID linkCandidate(UUID id, UUID candidateId) {
        Application application = applications.lock(id).orElseThrow(ApplicationService::notFound);
        if (candidateId == null && application.candidateId() != null) {
            return application.candidateId();
        }
        UUID selected = candidateId == null ? applications.createCandidate(id) : candidateId;
        if (!applications.linkCandidate(id, selected)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidate not found");
        }
        return selected;
    }

    private JobListing acceptingListing(UUID listingId) {
        JobListing listing = listings.findForUpdate(listingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job listing not found"));
        boolean archived = employers.findForUpdate(listing.getEmployer().getId()).orElseThrow().isArchived();
        if (!listing.acceptsApplications(Instant.now(), archived)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This listing does not accept applications");
        }
        return listing;
    }

    private static String optional(String value) {
        return StringUtils.hasText(value) ? value.strip() : null;
    }

    private static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found");
    }

    public record Submission(UUID id, UUID receiptId) {
    }
}
