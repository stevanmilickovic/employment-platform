package com.employmentplatform.listing.controller;

import java.util.List;
import java.util.UUID;

import com.employmentplatform.listing.domain.ListingDetails;
import com.employmentplatform.listing.dto.ListingPage;
import com.employmentplatform.listing.dto.ListingViews.AdminListing;
import com.employmentplatform.listing.dto.ListingViews.Position;
import com.employmentplatform.listing.service.ListingService;
import com.employmentplatform.shared.AdminOrder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class AdminListingResource {

    private final ListingService listings;

    public AdminListingResource(ListingService listings) {
        this.listings = listings;
    }

    @GetMapping("/job-positions")
    public List<Position> positions() {
        return listings.listPositions();
    }

    @PostMapping("/job-positions")
    @ResponseStatus(HttpStatus.CREATED)
    public Position createPosition(@Valid @RequestBody PositionRequest request) {
        return listings.createPosition(request.name());
    }

    @GetMapping("/job-listings")
    public ListingPage<AdminListing> search(@RequestParam(defaultValue = "") @Size(max = 200) String title,
                                    @RequestParam(defaultValue = "NEWEST") AdminOrder sort,
                                           @RequestParam(required = false) Boolean filled,
                                           @RequestParam(required = false) UUID employerId,
                                           @RequestParam(defaultValue = "0") @Min(0) @Max(20_000_000) int page,
                                           @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ListingPage.from(listings.search(title, filled, employerId, PageRequest.of(page, size,
                sort.by("createdAt", "details.title"))));
    }

    @GetMapping("/job-listings/{id}")
    public AdminListing get(@PathVariable UUID id) {
        return listings.get(id);
    }

    @PostMapping("/job-listings")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminListing create(@Valid @RequestBody CreateListing request) {
        ListingInput listing = request.listing();
        return listings.create(request.employerId(), listing.positionId(), listing.locationId(), listing.details(), listing.showEmployerName());
    }

    @PutMapping("/job-listings/{id}")
    public AdminListing update(@PathVariable UUID id, @Valid @RequestBody ListingInput request) {
        return listings.update(id, request.positionId(), request.locationId(), request.details(), request.showEmployerName());
    }

    @PostMapping("/job-listings/{id}/publish")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void publish(@PathVariable UUID id) {
        listings.publish(id);
    }

    @PostMapping("/job-listings/{id}/close")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void close(@PathVariable UUID id) {
        listings.close(id);
    }

    @PutMapping("/job-listings/{id}/internal-notes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateInternalNotes(@PathVariable UUID id, @Valid @RequestBody NotesRequest request) {
        listings.updateInternalNotes(id, StringUtils.hasText(request.notes()) ? request.notes().strip() : null);
    }

    @PutMapping("/job-listings/{id}/filled")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setFilled(@PathVariable UUID id, @Valid @RequestBody FilledRequest request) {
        listings.setFilled(id, request.filled());
    }

    public record PositionRequest(@NotBlank @Size(max = 100) String name) {
    }

    public record CreateListing(@NotNull UUID employerId, @Valid @NotNull ListingInput listing) {
    }

    public record ListingInput(@NotNull UUID positionId, UUID locationId, @Valid @NotNull ListingDetails details,
                               Boolean showEmployerName) {

        public ListingInput {
            showEmployerName = Boolean.TRUE.equals(showEmployerName);
        }
    }

    public record NotesRequest(@Size(max = 10000) String notes) {
    }

    public record FilledRequest(@NotNull Boolean filled) {
    }
}
