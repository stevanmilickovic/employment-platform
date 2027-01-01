package com.employmentplatform.catalog.service;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.employmentplatform.catalog.domain.CatalogEntry;
import com.employmentplatform.catalog.domain.CatalogKind;
import com.employmentplatform.catalog.repository.CatalogRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class CatalogService {

    private final CatalogRepository entries;

    public CatalogService(CatalogRepository entries) {
        this.entries = entries;
    }

    public Slice<Entry> search(CatalogKind kind, String name, UUID parentId, boolean includeRetired, Pageable page) {
        return entries.search(kind, name.strip(), parentId, includeRetired, page).map(Entry::from);
    }

    public List<Entry> selection(List<UUID> ids) {
        return entries.findByIdIn(ids).stream().map(Entry::from).toList();
    }

    @Transactional
    public Entry create(CatalogKind kind, String name, UUID parentId) {
        if ((kind == CatalogKind.CITY) != (parentId != null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only cities require a parent country");
        }
        CatalogEntry parent = parentId == null ? null : select(parentId, null, CatalogKind.COUNTRY);
        return save(new CatalogEntry(kind, name, parent));
    }

    public Set<UUID> relatedPositions(UUID id) {
        return entries.findById(id).filter(entry -> entry.getKind() == CatalogKind.JOB_POSITION)
                .orElseThrow(CatalogService::entryNotFound).getRelatedPositions();
    }

    @Transactional
    public Entry update(CatalogKind kind, UUID id, String name, boolean retired, Set<UUID> relatedPositions) {
        CatalogEntry entry = entries.findForUpdate(id, kind).orElseThrow(CatalogService::entryNotFound);
        if (relatedPositions != null) {
            if (kind != CatalogKind.JOB_POSITION || relatedPositions.contains(id)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose other job positions");
            }
            requireSelections(List.copyOf(relatedPositions), CatalogKind.JOB_POSITION);
            entry.replaceRelatedPositions(relatedPositions);
        }
        entry.rename(name);
        entry.setRetired(retired);
        return save(entry);
    }

    public void requireSelections(List<UUID> ids, CatalogKind kind) {
        if (ids.isEmpty()) {
            return;
        }
        List<CatalogEntry> selected = entries.findAllById(ids);
        if (selected.size() != ids.size() || selected.stream().anyMatch(entry -> entry.getKind() != kind)) {
            throw entryNotFound();
        }
        selected.forEach(entry -> requireSelectable(entry, null));
    }

    public CatalogEntry select(UUID id, UUID currentId, CatalogKind kind) {
        CatalogEntry entry = entries.findById(id).filter(candidate -> candidate.getKind() == kind)
                .orElseThrow(CatalogService::entryNotFound);
        requireSelectable(entry, currentId);
        return entry;
    }

    public void requireLocations(List<UUID> ids) {
        List<CatalogEntry> selected = entries.findAllById(ids);
        if (selected.size() != ids.stream().distinct().count()
                || selected.stream().anyMatch(entry -> entry.getKind() != CatalogKind.CITY && entry.getKind() != CatalogKind.COUNTRY)) {
            throw entryNotFound();
        }
        selected.forEach(entry -> requireSelectable(entry, null));
    }

    public CatalogEntry selectEmployerLocation(UUID id, UUID currentId) {
        CatalogEntry entry = entries.findById(id)
                .filter(candidate -> candidate.getKind() == CatalogKind.CITY || candidate.getKind() == CatalogKind.COUNTRY)
                .orElseThrow(CatalogService::entryNotFound);
        requireSelectable(entry, currentId);
        return entry;
    }

    private Entry save(CatalogEntry entry) {
        try {
            return Entry.from(entries.saveAndFlush(entry));
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Catalog name already exists", exception);
        }
    }

    private static void requireSelectable(CatalogEntry entry, UUID currentId) {
        if (!entry.getId().equals(currentId) && !entry.isSelectable()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Catalog entry is retired");
        }
    }

    private static ResponseStatusException entryNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Catalog entry not found");
    }

    public record Entry(UUID id, CatalogKind kind, String name, UUID parentId, String parentName, boolean retired, boolean selectable) {

        private static Entry from(CatalogEntry entry) {
            CatalogEntry parent = entry.getParent();
            return new Entry(entry.getId(), entry.getKind(), entry.getName(), parent == null ? null : parent.getId(),
                    parent == null ? null : parent.getName(), entry.isRetired(), entry.isSelectable());
        }
    }
}
