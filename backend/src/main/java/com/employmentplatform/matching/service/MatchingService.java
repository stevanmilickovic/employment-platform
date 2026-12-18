package com.employmentplatform.matching.service;

import java.util.List;
import java.util.UUID;

import com.employmentplatform.candidate.repository.QuestionnaireRepository;
import com.employmentplatform.catalog.domain.CatalogKind;
import com.employmentplatform.catalog.service.CatalogService;
import com.employmentplatform.listing.domain.ListingStatus;
import com.employmentplatform.listing.repository.JobListingRepository;
import com.employmentplatform.matching.domain.MatchRecords.Recommendation;
import com.employmentplatform.matching.domain.MatchRecords.Requirements;
import com.employmentplatform.matching.domain.MatchRecords.Results;
import com.employmentplatform.matching.repository.MatchingRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

@Service
@Transactional(readOnly = true)
public class MatchingService {

    private final MatchingRepository matches;
    private final QuestionnaireRepository candidates;
    private final JobListingRepository listings;
    private final CatalogService catalogs;
    private final JsonMapper json;

    public MatchingService(MatchingRepository matches, QuestionnaireRepository candidates, JobListingRepository listings,
                           CatalogService catalogs, JsonMapper json) {
        this.matches = matches;
        this.candidates = candidates;
        this.listings = listings;
        this.catalogs = catalogs;
        this.json = json;
    }

    public Results openings(UUID candidateId, int page, int size) {
        if (candidates.candidate(candidateId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Candidate not found");
        }
        return result(matches.search(candidateId, null, size + 1, (long) page * size), size);
    }

    public Results candidates(UUID listingId, int page, int size) {
        requireListing(listingId);
        return result(matches.search(null, listingId, size + 1, (long) page * size), size);
    }

    public Requirements requirements(UUID listingId) {
        requireListing(listingId);
        return matches.requirements(listingId);
    }

    @Transactional
    public Requirements updateRequirements(UUID listingId, Integer hours, Integer daysOff, Integer experience,
                                           List<UUID> languages, List<UUID> skills) {
        var listing = listings.findForUpdate(listingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Job listing not found"));
        if (listing.getStatus() == ListingStatus.CLOSED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Listing is closed");
        }
        List<UUID> requiredLanguages = languages == null ? List.of() : languages.stream().distinct().toList();
        List<UUID> requiredSkills = skills == null ? List.of() : skills.stream().distinct().toList();
        catalogs.requireSelections(requiredLanguages, CatalogKind.LANGUAGE);
        catalogs.requireSelections(requiredSkills, CatalogKind.SKILL);
        String languageJson = json.writeValueAsString(requiredLanguages);
        String skillJson = json.writeValueAsString(requiredSkills);
        matches.saveRequirements(listingId, hours, daysOff, experience, languageJson, skillJson);
        return new Requirements(hours, daysOff, experience, languageJson, skillJson);
    }

    private void requireListing(UUID listingId) {
        if (!listings.existsById(listingId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Job listing not found");
        }
    }

    private static Results result(List<Recommendation> recommendations, int size) {
        return new Results(recommendations.stream().limit(size).toList(), recommendations.size() > size);
    }
}
