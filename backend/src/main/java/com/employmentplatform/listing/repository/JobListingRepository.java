package com.employmentplatform.listing.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import com.employmentplatform.listing.domain.JobListing;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JobListingRepository extends JpaRepository<JobListing, UUID> {

    String PUBLIC_LISTINGS = """
            from JobListing listing
            where listing.status = com.employmentplatform.listing.domain.ListingStatus.PUBLISHED
              and listing.employer.archived = false
              and (listing.details.applicationDeadline is null or listing.details.applicationDeadline > :now)
            """;

    @EntityGraph(attributePaths = {"employer", "position", "location.parent"})
    @Query("""
            select listing from JobListing listing
            where locate(lower(:title), lower(listing.details.title)) > 0
              and (:filled is null or listing.filled = :filled)
              and (:employerId is null or listing.employer.id = :employerId)
            """)
    Page<JobListing> search(@Param("title") String title, @Param("filled") Boolean filled,
                            @Param("employerId") UUID employerId, Pageable page);

    @Override
    @EntityGraph(attributePaths = {"employer", "position", "location.parent"})
    Optional<JobListing> findById(UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select listing from JobListing listing where listing.id = :id")
    Optional<JobListing> findForUpdate(@Param("id") UUID id);

    @EntityGraph(attributePaths = {"employer", "position", "location.parent"})
    @Query("select listing " + PUBLIC_LISTINGS)
    Page<JobListing> findPublicListings(@Param("now") Instant now, Pageable page);

    @EntityGraph(attributePaths = {"employer", "position", "location.parent"})
    @Query("select listing " + PUBLIC_LISTINGS + " and listing.id = :id")
    Optional<JobListing> findPublicListing(@Param("id") UUID id, @Param("now") Instant now);
}
