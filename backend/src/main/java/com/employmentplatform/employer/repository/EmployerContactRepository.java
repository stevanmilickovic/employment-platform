package com.employmentplatform.employer.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.employmentplatform.employer.domain.EmployerContact;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployerContactRepository extends JpaRepository<EmployerContact, UUID> {

    List<EmployerContact> findByEmployerIdOrderByNameAscIdAsc(UUID employerId);

    Optional<EmployerContact> findByEmployerIdAndId(UUID employerId, UUID id);
}
