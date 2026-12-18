package com.employmentplatform.employer.repository;

import java.util.Optional;
import java.util.UUID;

import com.employmentplatform.employer.domain.Employer;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmployerRepository extends JpaRepository<Employer, UUID> {

    @EntityGraph(attributePaths = {"workplaceTypeEntry", "location.parent"})
    Page<Employer> findByArchivedAndNameContainingIgnoreCase(boolean archived, String name, Pageable page);

    @EntityGraph(attributePaths = {"workplaceTypeEntry", "location.parent"})
    Page<Employer> findByArchived(boolean archived, Pageable page);

    @Override
    @EntityGraph(attributePaths = {"workplaceTypeEntry", "location.parent"})
    Optional<Employer> findById(UUID id);

    @EntityGraph(attributePaths = {"workplaceTypeEntry", "location.parent"})
    @Query("""
            select e from Employer e left join e.location location left join location.parent country
            where lower(e.name) = lower(:name)
              and (:city = '' or lower(coalesce(case when country.id is not null then location.name else null end, e.city)) = lower(:city))
              and (:country = '' or lower(coalesce(country.name, location.name, e.country)) = lower(:country))
            """)
    Page<Employer> findPossibleDuplicates(@Param("name") String name, @Param("city") String city,
                                          @Param("country") String country, Pageable page);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Employer e where e.id = :id")
    Optional<Employer> findForUpdate(@Param("id") UUID id);
}
