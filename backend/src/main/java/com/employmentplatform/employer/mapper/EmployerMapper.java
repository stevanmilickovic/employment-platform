package com.employmentplatform.employer.mapper;

import com.employmentplatform.employer.domain.Employer;
import com.employmentplatform.employer.domain.EmployerContact;
import com.employmentplatform.employer.dto.EmployerContactResponse;
import com.employmentplatform.employer.dto.EmployerResponse;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface EmployerMapper {

    EmployerResponse toResponse(Employer employer);

    EmployerContactResponse toResponse(EmployerContact contact);
}
