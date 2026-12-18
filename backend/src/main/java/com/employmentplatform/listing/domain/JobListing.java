package com.employmentplatform.listing.domain;

import java.time.Instant;
import java.util.UUID;

import com.employmentplatform.employer.domain.Employer;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class JobListing {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Employer employer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private JobPosition position;

    @Embedded
    private ListingDetails details;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ListingStatus status;

    @Column(length = 10000)
    private String internalNotes;

    private boolean filled;
    private boolean showEmployerName;
    private Instant createdAt;
    private Instant publishedAt;

    protected JobListing() {
    }

    public JobListing(Employer employer, JobPosition position, ListingDetails details,
                      boolean showEmployerName, Instant createdAt) {
        id = UUID.randomUUID();
        this.employer = employer;
        status = ListingStatus.DRAFT;
        this.createdAt = createdAt;
        update(position, details, showEmployerName);
    }

    public void update(JobPosition position, ListingDetails details, boolean showEmployerName) {
        this.position = position;
        this.details = details;
        this.showEmployerName = showEmployerName;
    }

    public void publish(Instant now) {
        status = ListingStatus.PUBLISHED;
        publishedAt = now;
    }

    public void close() {
        status = ListingStatus.CLOSED;
    }

    public void setInternalNotes(String internalNotes) {
        this.internalNotes = internalNotes;
    }

    public String getInternalNotes() {
        return internalNotes;
    }

    public void setFilled(boolean filled) {
        this.filled = filled;
    }

    public UUID getId() {
        return id;
    }

    public Employer getEmployer() {
        return employer;
    }

    public JobPosition getPosition() {
        return position;
    }

    public ListingDetails getDetails() {
        return details;
    }

    public ListingStatus getStatus() {
        return status;
    }

    public boolean isFilled() {
        return filled;
    }

    public boolean isShowEmployerName() {
        return showEmployerName;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }
}
