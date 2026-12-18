package com.employmentplatform.matching.controller;

import java.util.List;
import java.util.UUID;

import com.employmentplatform.matching.domain.MatchRecords.Requirements;
import com.employmentplatform.matching.domain.MatchRecords.Results;
import com.employmentplatform.matching.service.MatchingService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
public class MatchingResource {

    private final MatchingService matching;

    public MatchingResource(MatchingService matching) {
        this.matching = matching;
    }

    @GetMapping("/candidates/{id}/matches")
    public Results openings(@PathVariable UUID id, @RequestParam(defaultValue = "0") @Min(0) int page,
                            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return matching.openings(id, page, size);
    }

    @GetMapping("/job-listings/{id}/matches")
    public Results candidates(@PathVariable UUID id, @RequestParam(defaultValue = "0") @Min(0) int page,
                              @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return matching.candidates(id, page, size);
    }

    @GetMapping("/job-listings/{id}/matching-requirements")
    public Requirements requirements(@PathVariable UUID id) {
        return matching.requirements(id);
    }

    @PutMapping("/job-listings/{id}/matching-requirements")
    public Requirements updateRequirements(@PathVariable UUID id, @Valid @RequestBody RequirementsInput input) {
        return matching.updateRequirements(id, input.weeklyHours(), input.weeklyDaysOff(), input.minimumExperience(),
                input.requiredLanguages(), input.requiredSkills());
    }

    public record RequirementsInput(@Min(1) @Max(168) Integer weeklyHours, @Min(0) @Max(7) Integer weeklyDaysOff,
                                    @Min(0) @Max(999) Integer minimumExperience,
                                    @Size(max = 30) List<@NotNull UUID> requiredLanguages,
                                    @Size(max = 30) List<@NotNull UUID> requiredSkills) {
    }
}
