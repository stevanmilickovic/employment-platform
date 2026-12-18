package com.employmentplatform.employer.domain;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;

@Entity
public class EmployerContact {

    @Id
    private UUID id;

    @Column(nullable = false, updatable = false)
    private UUID employerId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(length = 254)
    private String email;

    @Column(length = 50)
    private String phone;

    protected EmployerContact() {
    }

    public EmployerContact(UUID employerId, String name, String email, String phone) {
        id = UUID.randomUUID();
        this.employerId = employerId;
        update(name, email, phone);
    }

    public void update(String name, String email, String phone) {
        this.name = name;
        this.email = email;
        this.phone = phone;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }
}
