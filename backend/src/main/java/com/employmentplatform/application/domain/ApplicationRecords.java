package com.employmentplatform.application.domain;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class ApplicationRecords {

    private ApplicationRecords() {
    }

    public record Application(UUID id, UUID listingId, String submittedPosition, String submittedListingTitle,
                              String submittedEmployerName, UUID candidateId, String name, String email, String phone, String coverMessage,
                              ApplicationStatus status, OffsetDateTime submittedAt) {
    }

    public record Details(Application application, List<Position> preferredPositions, List<Review> reviews,
                          List<Delivery> deliveries, List<CandidateMatch> possibleCandidates,
                          List<PriorApplication> possibleApplications) {
    }

    public record Position(UUID id, String name) {
    }

    public record Review(UUID id, UUID reviewerId, ApplicationStatus status, String note, OffsetDateTime recordedAt) {
    }

    public record Delivery(UUID id, String subject, String body, String status, OffsetDateTime attemptedAt) {
    }

    public record Email(UUID id, String recipient, String subject, String body, String status) {
    }

    public record CandidateMatch(UUID id, String name, String email) {
    }

    public record PriorApplication(UUID id, UUID candidateId, String name, OffsetDateTime submittedAt) {
    }

    public record Cv(String filename, byte[] content) {
    }
}
