package com.employmentplatform.employer.domain;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class Employer {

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
        return workplaceType;
    }

    public String getCity() {
        return city;
    }

    public String getCountry() {
        return country;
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
