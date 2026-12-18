package com.employmentplatform.listing.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.employmentplatform.employer.domain.Employer;
import com.employmentplatform.employer.repository.EmployerRepository;
import com.employmentplatform.listing.domain.JobListing;
import com.employmentplatform.listing.domain.JobPosition;
import com.employmentplatform.listing.domain.ListingDetails;
import com.employmentplatform.listing.domain.ListingStatus;
import com.employmentplatform.listing.dto.ListingViews.AdminListing;
import com.employmentplatform.listing.dto.ListingViews.Position;
import com.employmentplatform.listing.dto.ListingViews.PublicListing;
import com.employmentplatform.listing.mapper.ListingMapper;
import com.employmentplatform.listing.repository.JobListingRepository;
import com.employmentplatform.listing.repository.JobPositionRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class ListingService {

    private final JobListingRepository listings;
    private final EmployerRepository employers;
    private final JobPositionRepository positions;
    private final ListingMapper mapper;

    public ListingService(JobListingRepository listings, EmployerRepository employers,
                          JobPositionRepository positions, ListingMapper mapper) {
        this.listings = listings;
        this.employers = employers;
        this.positions = positions;
        this.mapper = mapper;
    }

    public List<Position> listPositions() {
        return positions.findAll(Sort.by("name", "id")).stream().map(mapper::toPosition).toList();
    }

    @Transactional
    public Position createPosition(String name) {
        try {
            return mapper.toPosition(positions.saveAndFlush(new JobPosition(name)));
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Job position already exists", exception);
        }
    }

    public Page<AdminListing> search(String title, Boolean filled, Pageable page) {
        String searchTitle = title.strip();
        Page<JobListing> results = filled == null
                ? listings.findByDetailsTitleContainingIgnoreCase(searchTitle, page)
                : listings.findByDetailsTitleContainingIgnoreCaseAndFilled(searchTitle, filled, page);
        return results.map(mapper::toAdmin);
    }

    public AdminListing get(UUID id) {
        return mapper.toAdmin(listings.findById(id).orElseThrow(ListingService::listingNotFound));
    }

    public Page<PublicListing> publicListings(Pageable page) {
        return listings.findPublicListings(Instant.now(), page).map(mapper::toPublic);
    }

    public PublicListing publicListing(UUID id) {
        return listings.findPublicListing(id, Instant.now()).map(mapper::toPublic)
                .orElseThrow(ListingService::listingNotFound);
    }

    @Transactional
    public AdminListing create(UUID employerId, UUID positionId, ListingDetails details, boolean showEmployerName) {
        validateDetails(details);
        Employer employer = activeEmployerForUpdate(employerId);
        JobListing listing = new JobListing(employer, position(positionId), details, showEmployerName, Instant.now());
        return mapper.toAdmin(listings.save(listing));
    }

    @Transactional
    public AdminListing update(UUID id, UUID positionId, ListingDetails details, boolean showEmployerName) {
        JobListing listing = listingForUpdate(id);
        if (listing.getStatus() == ListingStatus.CLOSED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Listing is closed");
        }
        validateDetails(details);
        listing.update(position(positionId), details, showEmployerName);
        return mapper.toAdmin(listing);
    }

    @Transactional
    public void publish(UUID id) {
        JobListing listing = listingForUpdate(id);
        if (listing.getStatus() == ListingStatus.CLOSED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Listing is closed");
        }
        // Use the same employer lock as archiving to serialize the publication decision.
        activeEmployerForUpdate(listing.getEmployer().getId());
        Instant now = Instant.now();
        if (listing.getDetails().hasDeadlinePassed(now)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Application deadline has passed");
        }
        if (listing.getStatus() == ListingStatus.DRAFT) {
            listing.publish(now);
        }
    }

    @Transactional
    public void close(UUID id) {
        listingForUpdate(id).close();
    }

    @Transactional
    public void updateInternalNotes(UUID id, String notes) {
        listingForUpdate(id).setInternalNotes(notes);
    }

    @Transactional
    public void setFilled(UUID id, boolean filled) {
        listingForUpdate(id).setFilled(filled);
    }

    private JobListing listingForUpdate(UUID id) {
        return listings.findForUpdate(id).orElseThrow(ListingService::listingNotFound);
    }

    private JobPosition position(UUID id) {
        return positions.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job position not found"));
    }

    private Employer activeEmployerForUpdate(UUID id) {
        Employer employer = employers.findForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employer not found"));
        if (employer.isArchived()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Employer is archived");
        }
        return employer;
    }

    private static void validateDetails(ListingDetails details) {
        if (details.startDate() != null && details.endDate() != null && details.startDate().isAfter(details.endDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Start date must be on or before end date");
        }
        if (details.minimumPay() != null && details.maximumPay() != null
                && details.minimumPay().compareTo(details.maximumPay()) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Minimum pay exceeds maximum pay");
        }
        boolean hasPay = details.minimumPay() != null || details.maximumPay() != null;
        if (hasPay != (details.currency() != null) || hasPay != (details.payPeriod() != null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide pay, currency, and pay period together");
        }
    }

    private static ResponseStatusException listingNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Job listing not found");
    }
}
