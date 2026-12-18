package com.employmentplatform.listing.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.employmentplatform.catalog.domain.CatalogEntry;
import com.employmentplatform.catalog.domain.CatalogKind;
import com.employmentplatform.catalog.service.CatalogService;
import com.employmentplatform.employer.domain.Employer;
import com.employmentplatform.employer.repository.EmployerRepository;
import com.employmentplatform.listing.domain.JobListing;
import com.employmentplatform.listing.domain.ListingDetails;
import com.employmentplatform.listing.domain.ListingStatus;
import com.employmentplatform.listing.dto.ListingViews.AdminListing;
import com.employmentplatform.listing.dto.ListingViews.Position;
import com.employmentplatform.listing.dto.ListingViews.PublicListing;
import com.employmentplatform.listing.mapper.ListingMapper;
import com.employmentplatform.listing.repository.JobListingRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.util.StringUtils;

@Service
@Transactional(readOnly = true)
public class ListingService {

    private final JobListingRepository listings;
    private final EmployerRepository employers;
    private final CatalogService catalogs;
    private final ListingMapper mapper;

    public ListingService(JobListingRepository listings, EmployerRepository employers,
                          CatalogService catalogs, ListingMapper mapper) {
        this.listings = listings;
        this.employers = employers;
        this.catalogs = catalogs;
        this.mapper = mapper;
    }

    public List<Position> listPositions() {
        return catalogs.search(CatalogKind.JOB_POSITION, "", null, false, Pageable.unpaged(Sort.by("name", "id")))
                .stream().map(entry -> new Position(entry.id(), entry.name())).toList();
    }

    @Transactional
    public Position createPosition(String name) {
        var entry = catalogs.create(CatalogKind.JOB_POSITION, name, null);
        return new Position(entry.id(), entry.name());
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
    public AdminListing create(UUID employerId, UUID positionId, UUID locationId, ListingDetails details,
                               boolean showEmployerName) {
        validateDetails(details);
        Employer employer = activeEmployerForUpdate(employerId);
        CatalogEntry location = location(locationId, null);
        JobListing listing = new JobListing(employer, catalogs.select(positionId, null, CatalogKind.JOB_POSITION),
                resolveDetails(details, location), showEmployerName, Instant.now());
        listing.setLocation(location);
        return mapper.toAdmin(listings.save(listing));
    }

    @Transactional
    public AdminListing update(UUID id, UUID positionId, UUID locationId, ListingDetails details, boolean showEmployerName) {
        JobListing listing = listingForUpdate(id);
        if (listing.getStatus() == ListingStatus.CLOSED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Listing is closed");
        }
        validateDetails(details);
        // Older clients round-trip location labels without a catalog ID.
        if (locationId == null && listing.getLocationId() != null
                && listing.getDetails().city().equals(details.city())
                && listing.getDetails().country().equals(details.country())) {
            locationId = listing.getLocationId();
        }
        CatalogEntry location = location(locationId, listing.getLocationId());
        CatalogEntry position = catalogs.select(positionId, listing.getPosition().getId(), CatalogKind.JOB_POSITION);
        listing.update(position, resolveDetails(details, location), showEmployerName);
        listing.setLocation(location);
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

    private CatalogEntry location(UUID id, UUID currentId) {
        return id == null ? null : catalogs.select(id, currentId, CatalogKind.CITY);
    }

    private static ListingDetails resolveDetails(ListingDetails details, CatalogEntry location) {
        if (location != null) {
            return details.withLocation(location.getName(), location.countryName());
        }
        if (!StringUtils.hasText(details.city()) || !StringUtils.hasText(details.country())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide a catalog city or a city and country");
        }
        return details;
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
