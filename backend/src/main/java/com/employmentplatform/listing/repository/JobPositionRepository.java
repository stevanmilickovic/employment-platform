package com.employmentplatform.listing.repository;

import java.util.UUID;

import com.employmentplatform.listing.domain.JobPosition;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JobPositionRepository extends JpaRepository<JobPosition, UUID> {
}
