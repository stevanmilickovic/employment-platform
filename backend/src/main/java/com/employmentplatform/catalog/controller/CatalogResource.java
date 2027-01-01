package com.employmentplatform.catalog.controller;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.employmentplatform.catalog.domain.CatalogKind;
import com.employmentplatform.catalog.service.CatalogService;
import com.employmentplatform.catalog.service.CatalogService.Entry;
import com.employmentplatform.shared.AdminOrder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/catalogs")
public class CatalogResource {

    private final CatalogService catalogs;

    public CatalogResource(CatalogService catalogs) {
        this.catalogs = catalogs;
    }

    @GetMapping({"", "/{kind}"})
    public SearchResult search(@PathVariable(required = false) CatalogKind kind,
                               @RequestParam(defaultValue = "NEWEST") AdminOrder sort,
                               @RequestParam(defaultValue = "") @Size(max = 100) String q,
                               @RequestParam(required = false) UUID parentId,
                               @RequestParam(defaultValue = "false") boolean includeRetired,
                               @RequestParam(defaultValue = "0") @Min(0) @Max(20_000_000) int page,
                               @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        Slice<Entry> results = catalogs.search(kind, q, parentId, includeRetired,
                PageRequest.of(page, size, sort.by("createdAt", "name")));
        return new SearchResult(results.getContent(), results.getNumber(), results.hasNext());
    }

    @GetMapping("/selection")
    public List<Entry> selection(@RequestParam @Size(min = 1, max = 100) List<UUID> ids) {
        return catalogs.selection(ids);
    }

    @PostMapping("/{kind}")
    @ResponseStatus(HttpStatus.CREATED)
    public Entry create(@PathVariable CatalogKind kind, @Valid @RequestBody CreateEntry request) {
        return catalogs.create(kind, request.name(), request.parentId());
    }

    @GetMapping("/JOB_POSITION/{id}/related")
    public Set<UUID> relatedPositions(@PathVariable UUID id) {
        return catalogs.relatedPositions(id);
    }

    @PutMapping("/{kind}/{id}")
    public Entry update(@PathVariable CatalogKind kind, @PathVariable UUID id, @Valid @RequestBody UpdateEntry request) {
        return catalogs.update(kind, id, request.name(), request.retired(), request.relatedPositions());
    }

    public record CreateEntry(@NotBlank @Size(max = 100) String name, UUID parentId) {
    }

    public record UpdateEntry(@NotBlank @Size(max = 100) String name, @NotNull Boolean retired,
                              @Size(max = 100) Set<@NotNull UUID> relatedPositions) {
    }

    public record SearchResult(List<Entry> content, int page, boolean hasNext) {
    }
}
