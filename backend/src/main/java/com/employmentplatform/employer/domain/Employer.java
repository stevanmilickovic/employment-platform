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

    public UUID getDefaultContactId() {
        return defaultContactId;
    }
}
