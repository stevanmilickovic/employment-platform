package com.employmentplatform.listing.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.employmentplatform.catalog.domain.CatalogEntry;
import com.employmentplatform.catalog.domain.CatalogKind;
import com.employmentplatform.catalog.service.CatalogService;
import com.employmentplatform.employer.domain.Employer;
import com.employmentplatform.employer.repository.EmployerRepository;
import com.employmentplatform.listing.domain.JobListing;
import com.employmentplatform.listing.domain.ListingDetails;
import com.employmentplatform.listing.domain.ListingStatus;
import com.employmentplatform.listing.mapper.ListingMapper;
import com.employmentplatform.listing.repository.JobListingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ListingServiceTest {

    @Mock
    private JobListingRepository listings;
    @Mock
    private EmployerRepository employers;
    @Mock
    private CatalogService catalogs;
    @Mock
    private ListingMapper mapper;
    @InjectMocks
    private ListingService service;

    private final Employer employer = new Employer("Example Hotel", "Hotel", "Budva", "Montenegro");
    private final CatalogEntry position = new CatalogEntry(CatalogKind.JOB_POSITION, "Cook", null);

    @Test
    void givenActiveEmployerAndDraft_whenPublishing_thenPublishes() {
        JobListing listing = draft(null);
        when(employers.findForUpdate(employer.getId())).thenReturn(Optional.of(employer));

        service.publish(listing.getId());

        assertThat(listing.getStatus()).isEqualTo(ListingStatus.PUBLISHED);
        assertThat(listing.getPublishedAt()).isNotNull();
    }

    @Test
    void givenArchivedEmployer_whenPublishing_thenKeepsDraft() {
        JobListing listing = draft(null);
        employer.archive();
        when(employers.findForUpdate(employer.getId())).thenReturn(Optional.of(employer));

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.publish(listing.getId()))
                .matches(error -> error.getStatusCode() == HttpStatus.CONFLICT);
        assertThat(listing.getStatus()).isEqualTo(ListingStatus.DRAFT);
    }

    @Test
    void givenExpiredDeadline_whenPublishing_thenKeepsDraft() {
        JobListing listing = draft(Instant.EPOCH);
        when(employers.findForUpdate(employer.getId())).thenReturn(Optional.of(employer));

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.publish(listing.getId()))
                .matches(error -> error.getStatusCode() == HttpStatus.CONFLICT);
        assertThat(listing.getStatus()).isEqualTo(ListingStatus.DRAFT);
    }

    @Test
    void givenClosedListing_whenPublishing_thenKeepsClosed() {
        JobListing listing = draft(null);
        service.close(listing.getId());

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.publish(listing.getId()))
                .matches(error -> error.getStatusCode() == HttpStatus.CONFLICT);
        assertThat(listing.getStatus()).isEqualTo(ListingStatus.CLOSED);
    }

    @Test
    void givenFilledListing_whenMarkedFilled_thenPublicationStateStaysSeparate() {
        JobListing listing = draft(null);

        service.setFilled(listing.getId(), true);

        assertThat(listing.isFilled()).isTrue();
        assertThat(listing.getStatus()).isEqualTo(ListingStatus.DRAFT);
    }

    @Test
    void givenInvertedPayRange_whenCreating_thenRejectsBeforeWriting() {
        ListingDetails details = details(null, new BigDecimal("2000"), new BigDecimal("1000"));

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.create(employer.getId(), position.getId(), null, details, false))
                .matches(error -> error.getStatusCode() == HttpStatus.BAD_REQUEST);
        verifyNoInteractions(listings, employers, catalogs);
    }

    @Test
    void givenDeadlineAtCurrentInstant_whenCheckingDeadline_thenCountsAsExpired() {
        Instant deadline = Instant.parse("2030-01-01T00:00:00Z");

        assertThat(details(deadline, null, null).hasDeadlinePassed(deadline)).isTrue();
        assertThat(details(deadline, null, null).hasDeadlinePassed(deadline.minusNanos(1))).isFalse();
    }

    @Test
    void filtersEmployerHistoryBeforePaging() {
        var page = PageRequest.of(1, 10);
        var employer = UUID.randomUUID();
        when(listings.search("", null, employer, page)).thenReturn(Page.empty(page));
        assertThat(service.search("", null, employer, page)).isEmpty();
    }

    @Test
    void givenUnfilledFilter_whenSearching_thenFiltersInsteadOfTreatingFalseAsAbsent() {
        var page = PageRequest.of(0, 20);
        when(listings.search("cook", false, null, page))
                .thenReturn(Page.empty(page));

        assertThat(service.search(" cook ", false, null, page)).isEmpty();
    }

    @Test
    void givenNoFilledFilter_whenSearching_thenUsesTitleOnly() {
        var page = PageRequest.of(0, 20);
        when(listings.search("cook", null, null, page)).thenReturn(Page.empty(page));

        assertThat(service.search("cook", null, null, page)).isEmpty();
    }

    @Test
    void givenClosedListing_whenUpdatingInternalNotes_thenPreservesStatusAndRecordsNotes() {
        JobListing listing = draft(null);
        service.close(listing.getId());

        service.updateInternalNotes(listing.getId(), "Follow up next season");

        assertThat(listing.getInternalNotes()).isEqualTo("Follow up next season");
        assertThat(listing.getStatus()).isEqualTo(ListingStatus.CLOSED);
    }

    @Test
    void givenPublicListing_whenFilledOrEmployerArchived_thenStopsAcceptingApplications() {
        Instant now = Instant.parse("2030-01-01T00:00:00Z");
        JobListing listing = new JobListing(employer, position, details(now.plusSeconds(10), null, null), false, now);
        listing.publish(now);

        assertThat(listing.acceptsApplications(now, false)).isTrue();
        assertThat(listing.acceptsApplications(now, true)).isFalse();
        assertThat(listing.acceptsApplications(now.plusSeconds(10), false)).isFalse();

        listing.setFilled(true);
        assertThat(listing.acceptsApplications(now, false)).isFalse();
        assertThat(listing.getStatus()).isEqualTo(ListingStatus.PUBLISHED);

        listing.setFilled(false);
        listing.close();
        assertThat(listing.acceptsApplications(now, false)).isFalse();
    }

    private JobListing draft(Instant deadline) {
        JobListing listing = new JobListing(employer, position, details(deadline, null, null), false, Instant.EPOCH);
        when(listings.findForUpdate(listing.getId())).thenReturn(Optional.of(listing));
        return listing;
    }

    private static ListingDetails details(Instant deadline, BigDecimal minimumPay, BigDecimal maximumPay) {
        return new ListingDetails("Cook", "Seasonal opening", "Budva", "Montenegro", 1,
                null, deadline, null, null, minimumPay, maximumPay, null, null,
                null, null, null, null);
    }
}
