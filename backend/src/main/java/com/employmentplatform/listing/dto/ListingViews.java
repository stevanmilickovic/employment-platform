package com.employmentplatform.listing.dto;

import java.time.Instant;
import java.util.UUID;

import com.employmentplatform.listing.domain.ListingDetails;
import com.employmentplatform.listing.domain.ListingStatus;

public final class ListingViews {

    private ListingViews() {
    }

    public record Position(UUID id, String name) {
    }

    public record AdminListing(UUID id, UUID employerId, String employerName, Position position, UUID locationId,
                               ListingDetails details, ListingStatus status, boolean filled,
                               boolean showEmployerName, Instant createdAt, Instant publishedAt,
                               String internalNotes) {
    }

    public record PublicListing(UUID id, String employerName, Position position, ListingDetails details,
                                Instant publishedAt, boolean acceptingApplications) {
    }
}
