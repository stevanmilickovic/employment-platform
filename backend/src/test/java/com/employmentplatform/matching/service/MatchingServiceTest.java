package com.employmentplatform.matching.service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.employmentplatform.candidate.domain.QuestionnaireRecords.Candidate;
import com.employmentplatform.candidate.repository.QuestionnaireRepository;
import com.employmentplatform.catalog.service.CatalogService;
import com.employmentplatform.listing.repository.JobListingRepository;
import com.employmentplatform.matching.domain.MatchRecords.Recommendation;
import com.employmentplatform.matching.repository.MatchingRepository;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MatchingServiceTest {

    private final MatchingRepository matches = mock(MatchingRepository.class);
    private final QuestionnaireRepository candidates = mock(QuestionnaireRepository.class);
    private final JobListingRepository listings = mock(JobListingRepository.class);
    private final MatchingService service = new MatchingService(matches, candidates, listings,
            mock(CatalogService.class), JsonMapper.builder().build());

    @Test
    void givenCandidateAndListing_whenSearchingBothDirections_thenReturnsTheSameRecommendation() {
        UUID candidateId = UUID.randomUUID();
        UUID listingId = UUID.randomUUID();
        Recommendation match = new Recommendation(listingId, "Cook", "Studio", candidateId, "Example", UUID.randomUUID(),
                "Kuvar", true, 1, List.of("POSITION_MATCH", "PAY_UNKNOWN"));
        when(candidates.candidate(candidateId)).thenReturn(Optional.of(new Candidate(candidateId, "Example", "e@example.org")));
        when(listings.existsById(listingId)).thenReturn(true);
        when(matches.search(candidateId, null, 21, 0)).thenReturn(List.of(match));
        when(matches.search(null, listingId, 21, 0)).thenReturn(List.of(match));

        assertThat(service.openings(candidateId, 0, 20)).isEqualTo(service.candidates(listingId, 0, 20));
    }

    @Test
    void givenAnotherMatchBeyondPageSize_whenSearching_thenReturnsPageWithContinuation() {
        UUID listingId = UUID.randomUUID();
        UUID positionId = UUID.randomUUID();
        Recommendation first = new Recommendation(listingId, "Cook", "Studio", UUID.randomUUID(), "First", positionId,
                "Kuvar", false, 2, List.of("POSITION_MATCH", "PAY_MATCH"));
        Recommendation second = new Recommendation(listingId, "Cook", "Studio", UUID.randomUUID(), "Second", positionId,
                "Kuvar", false, 1, List.of("POSITION_MATCH"));
        when(listings.existsById(listingId)).thenReturn(true);
        when(matches.search(null, listingId, 2, 1)).thenReturn(List.of(first, second));

        var page = service.candidates(listingId, 1, 1);

        assertThat(page.content()).containsExactly(first);
        assertThat(page.hasNext()).isTrue();
    }
}
