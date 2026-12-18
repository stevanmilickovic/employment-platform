package com.employmentplatform.employer.dto;

import java.util.UUID;

public record EmployerContactResponse(UUID id, String name, String email, String phone) {
}
