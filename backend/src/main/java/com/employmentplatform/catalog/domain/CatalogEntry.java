package com.employmentplatform.catalog.domain;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

@Entity
public class CatalogEntry {

    @Column(nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24, updatable = false)
    private CatalogKind kind;

    @Column(nullable = false, length = 100)
    private String name;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id", updatable = false)
    private CatalogEntry parent;

    private boolean retired;

    @ElementCollection
    @CollectionTable(name = "related_position", joinColumns = @JoinColumn(name = "source_id"))
    @Column(name = "target_id")
    private Set<UUID> relatedPositions = new HashSet<>();

    public Set<UUID> getRelatedPositions() {
        return Set.copyOf(relatedPositions);
    }

    public void replaceRelatedPositions(Set<UUID> positions) {
        relatedPositions.clear();
        relatedPositions.addAll(positions);
    }

    protected CatalogEntry() {
    }

    public CatalogEntry(CatalogKind kind, String name, CatalogEntry parent) {
        id = UUID.randomUUID();
        this.kind = kind;
        this.parent = parent;
        rename(name);
    }

    public void rename(String name) {
        this.name = name.strip();
    }

    public void setRetired(boolean retired) {
        this.retired = retired;
    }

    public UUID getId() {
        return id;
    }

    public CatalogKind getKind() {
        return kind;
    }

    public String getName() {
        return name;
    }

    public CatalogEntry getParent() {
        return parent;
    }

    public boolean isRetired() {
        return retired;
    }

    public boolean isSelectable() {
        return !isRetired() && (getParent() == null || !getParent().isRetired());
    }

    public String countryName() {
        return getKind() == CatalogKind.COUNTRY ? getName() : getParent().getName();
    }
}
