package com.employmentplatform.listing.domain;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class JobPosition {

    @Id
    private UUID id;

    @Column(nullable = false, length = 100)
    private String name;

    protected JobPosition() {
    }

    public JobPosition(String name) {
        id = UUID.randomUUID();
        this.name = name.strip();
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }
}
