package com.employmentplatform.employer.domain;

import java.time.Instant;
import java.util.UUID;

import com.employmentplatform.catalog.domain.CatalogEntry;
import com.employmentplatform.catalog.domain.CatalogKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.FetchType;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.JoinColumn;

@Entity
public class Employer {

    @Column(nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Id
    private UUID id;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 100)
    private String workplaceType;

    @Column(length = 100)
    private String city;

    @Column(length = 100)
    private String country;

    @Column(nullable = false)
    private boolean archived;

    @ManyToOne(fetch = FetchType.LAZY)
    private CatalogEntry location;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "workplace_type_id")
    private CatalogEntry workplaceTypeEntry;

    private UUID defaultContactId;

    @Column(length = 2048)
    private String websiteUrl;

    @Column(length = 10000)
    private String internalNotes;

    protected Employer() {
    }

    public Employer(String name, String workplaceType, String city, String country) {
        id = UUID.randomUUID();
        update(name, workplaceType, city, country);
    }

    public void update(String name, String workplaceType, String city, String country) {
        this.name = name;
        this.workplaceType = workplaceType;
        this.city = city;
        this.country = country;
    }

    public void setCatalogs(CatalogEntry workplaceType, CatalogEntry location) {
        workplaceTypeEntry = workplaceType;
        this.location = location;
    }

    public UUID getWorkplaceTypeId() {
        return workplaceTypeEntry == null ? null : workplaceTypeEntry.getId();
    }

    public UUID getLocationId() {
        return location == null ? null : location.getId();
    }

    public void setWebsiteUrl(String websiteUrl) {
        this.websiteUrl = websiteUrl;
    }

    public void setInternalNotes(String internalNotes) {
        this.internalNotes = internalNotes;
    }

    public void archive() {
        archived = true;
    }

    public void selectDefaultContact(UUID contactId) {
        defaultContactId = contactId;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getWorkplaceType() {
        return workplaceTypeEntry == null ? workplaceType : workplaceTypeEntry.getName();
    }

    public String getCity() {
        if (location == null) {
            return city;
        }
        return location.getKind() == CatalogKind.CITY ? location.getName() : null;
    }

    public String getCountry() {
        return location == null ? country : location.countryName();
    }

    public boolean isArchived() {
        return archived;
    }

    public String getWebsiteUrl() {
        return websiteUrl;
    }

    public String getInternalNotes() {
        return internalNotes;
    }

    public UUID getDefaultContactId() {
        return defaultContactId;
    }
}
