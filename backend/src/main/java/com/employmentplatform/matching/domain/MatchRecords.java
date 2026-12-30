package com.employmentplatform.matching.domain;

import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonRawValue;

public final class MatchRecords {

    private MatchRecords() {
    }

    public record Requirements(Integer weeklyHours, Integer weeklyDaysOff, Integer minimumExperience,
                               @JsonRawValue String requiredLanguages, @JsonRawValue String requiredSkills) {
    }

    public record Recommendation(UUID listingId, String listingTitle, String employerName, UUID candidateId, String candidateName,
                                 UUID positionId, String positionName, boolean needsReview, int score,
                                 List<String> reasons) {
    }

    public record Results(List<Recommendation> content, boolean hasNext) {
    }
}
